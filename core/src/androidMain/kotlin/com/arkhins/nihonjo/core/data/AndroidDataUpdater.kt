package com.arkhins.nihonjo.core.data

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import com.arkhins.nihonjo.BuildConfig
import com.arkhins.nihonjo.core.app_data.AppDataSchemaVersion
import com.arkhins.nihonjo.core.app_data.DictionaryUpdateState
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.logger.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Checks the `data-vN` releases at every start (see DataUpdates.kt). When one has a newer version of a
 * category, [state] asks for it; [download] fetches each changed zip, checks its SHA-256, unpacks its
 * SQLite file, checks that too, and puts it in place:
 *
 *  - dictionary: staged for the next start, like the dict-vN updates were (the provider switches to it);
 *  - course: every file goes to the course store, read instead of the built-in files;
 *  - pictures: data/pictures.sql, read by [DownloadedPictures];
 *  - audio: kept in data/audio for when the voice files change.
 *
 * The versions in use are kept in shared preferences. Nothing in use is touched until the restart.
 */
class AndroidDataUpdater(
    private val context: Context,
    private val courseContent: CourseContentRepository
) : DataUpdater {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val prefs = context.getSharedPreferences("data_update", Context.MODE_PRIVATE)
    private val directory = File(context.filesDir, "data")

    private val _state = MutableStateFlow<DataUpdateState>(DataUpdateState.Idle)
    override val state: StateFlow<DataUpdateState> = _state

    /** The newest release found by [check], and the categories it has newer. */
    private var found: Pair<FoundRelease, List<String>>? = null

    override suspend fun check() = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (_state.value !is DataUpdateState.Idle) return@withContext
            try {
                val release = latestRelease() ?: return@withContext
                val data = json.decodeFromString<DataRelease>(downloadText(release.dataUrl))
                if (data.version <= prefs.getInt(KeySkippedRelease, 0) && sessionSkipped) return@withContext

                val newer = data.categories.filter { (name, category) ->
                    name in DataCategories.all && category.version > installedVersion(name)
                }
                if (newer.isEmpty()) return@withContext
                val tooNew = newer.values.any {
                    it.minAppVersionCode > BuildConfig.versionCode
                } || newer.any { (name, category) -> category.schema > DataCategories.schemas.getValue(name) }
                if (tooNew) {
                    _state.value = DataUpdateState.NeedsNewerApp(data.version)
                    return@withContext
                }
                // A category in an older layout than this app reads is never used again.
                val usable = newer.filter { (name, category) -> category.schema == DataCategories.schemas.getValue(name) }
                if (usable.isEmpty()) return@withContext
                found = FoundRelease(data, release.assets) to usable.keys.toList()
                _state.value = DataUpdateState.Required(
                    release = data.version,
                    bytes = usable.values.sumOf { it.size },
                    categories = usable.keys.toList(),
                    notes = data.notes
                )
            } catch (e: Exception) {
                // Offline, or GitHub didn't answer: go on with the data the app has.
                Logger.d("data check failed: ${e.message}")
            }
        }
    }

    override suspend fun download() = mutex.withLock {
        withContext(Dispatchers.IO) {
            val (release, categories) = found ?: return@withContext
            val data = release.data
            val total = categories.sumOf { data.categories.getValue(it).size }.coerceAtLeast(1)
            var done = 0L
            val fixes = mutableListOf<DataFix>()
            try {
                directory.mkdirs()
                // Smallest first: the lessons and the dictionary are in before the pictures.
                categories.sortedBy { data.categories.getValue(it).size }.forEach { name ->
                    val category = data.categories.getValue(name)
                    _state.value = DataUpdateState.Downloading(data.version, done.toFloat() / total, name)
                    val manifest = fetchAndInstall(name, category, release) { bytes ->
                        _state.value = DataUpdateState.Downloading(data.version, (done + bytes).toFloat() / total, name)
                    }
                    done += category.size
                    if (manifest.removed.isNotEmpty() || manifest.renames.isNotEmpty()) {
                        fixes += DataFix(manifest.removed, manifest.renames)
                    }
                }
                if (fixes.isNotEmpty()) savePendingFixes(loadPendingFixes() + fixes)
                prefs.edit().putInt(KeyRelease, data.version).commit()
                found = null
                _state.value = DataUpdateState.Ready(data.version)
            } catch (e: Exception) {
                Logger.d("data download failed: ${e.message}")
                File(directory, "download.part").delete()
                _state.value = DataUpdateState.Failed(data.version, "Couldn't download the new study data. Check your connection and try again.")
            }
        }
    }

    override fun continueOffline() {
        sessionSkipped = true
        prefs.edit().putInt(KeySkippedRelease, (found?.first?.data?.version ?: 0)).apply()
        _state.value = DataUpdateState.Idle
    }

    override fun restart() {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        val component = launch.component ?: return
        context.startActivity(Intent.makeRestartActivityTask(component))
        Runtime.getRuntime().exit(0)
    }

    override suspend fun takePendingFixes(): List<DataFix> = withContext(Dispatchers.IO) {
        loadPendingFixes().also { if (it.isNotEmpty()) File(directory, FixesFile).delete() }
    }

    /** The version of [category] in use: a download, or the one built into the app. */
    private fun installedVersion(category: String): Int {
        val bundled = DataCategories.bundled.getValue(category)
        val downloaded = when (category) {
            // The dictionary keeps its own record (it also switches only at a start).
            DataCategories.Dictionary -> {
                val dictionary = DictionaryUpdateState(context)
                maxOf(dictionary.usableActiveVersion ?: 0, dictionary.usablePendingVersion ?: 0)
            }
            else -> prefs.getInt(KeyCategory + category, 0)
        }
        return maxOf(bundled, downloaded)
    }

    private suspend fun fetchAndInstall(
        name: String,
        category: DataReleaseCategory,
        release: FoundRelease,
        onProgress: (Long) -> Unit
    ): DataCategoryManifest {
        require(FileNamePattern.matches(category.file)) { "bad file name ${category.file}" }
        require(category.size in 1..MaxDownloadBytes) { "bad size ${category.size}" }
        require(Sha256Pattern.matches(category.sha256)) { "bad sha256" }

        val zip = File(directory, "download.part")
        zip.delete()
        val url = release.assets[category.file].takeIf { category.tag.isEmpty() || category.tag == release.tag }
            ?: "https://github.com/$Repository/releases/download/${category.tag.ifEmpty { release.tag }}/${category.file}"
        val sha = downloadFile(url, zip, category.size, onProgress)
        require(sha.equals(category.sha256, ignoreCase = true)) { "$name: sha256 does not match" }

        // The zip holds <category>.sql and manifest.json; anything else is ignored.
        val sql = File(directory, "$name.sql.part")
        sql.delete()
        var manifestText: String? = null
        var sqlSha: String? = null
        ZipInputStream(zip.inputStream().buffered()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                when (entry.name) {
                    "manifest.json" -> manifestText = input.readBytes().decodeToString()
                    "$name.sql" -> sqlSha = sql.outputStream().buffered().use { copyHashing(input, it, MaxSqlBytes) }
                }
            }
        }
        zip.delete()
        val manifest = json.decodeFromString<DataCategoryManifest>(requireNotNull(manifestText) { "$name: no manifest" })
        require(manifest.category == name && manifest.version == category.version) { "$name: manifest doesn't match" }
        require(sqlSha.equals(manifest.sqlSha256, ignoreCase = true)) { "$name: database sha256 does not match" }
        require(manifest.sqlSize <= 0 || sql.length() == manifest.sqlSize) { "$name: database size does not match" }

        try {
            when (name) {
                DataCategories.Dictionary -> installDictionary(sql, manifest)
                DataCategories.Course -> installCourse(sql, manifest)
                DataCategories.Pictures -> installTable(sql, manifest, File(directory, PicturesFile), "kanji_picture")
                DataCategories.Audio -> installAudio(sql, manifest)
            }
        } finally {
            sql.delete()
        }
        return manifest
    }

    /** Staged like a dict-vN download: the provider switches to it at the next start. */
    private fun installDictionary(sql: File, manifest: DataCategoryManifest) {
        verify(sql, manifest.version, DictionaryTables)
        val state = DictionaryUpdateState(context)
        state.directory.mkdirs()
        val pending = state.pendingFile
        state.clearPending()
        pending.delete()
        require(sql.renameTo(pending)) { "could not stage the dictionary" }
        state.setPending(manifest.version, AppDataSchemaVersion, manifest.notes)
    }

    private suspend fun installCourse(sql: File, manifest: DataCategoryManifest) {
        verify(sql, manifest.version, listOf("course_file"))
        val files = mutableMapOf<String, String>()
        open(sql).use { db ->
            db.rawQuery("SELECT name, text FROM course_file", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val path = cursor.getString(0)
                    // Only plain course and kanji files, never a path out of the store.
                    if (CoursePathPattern.matches(path)) files[path] = cursor.getString(1)
                }
            }
        }
        require(files.isNotEmpty()) { "course data is empty" }
        files.values.forEach { json.parseToJsonElement(it) }
        courseContent.installCourseData(manifest.version, files)
        prefs.edit().putInt(KeyCategory + DataCategories.Course, manifest.version).commit()
    }

    private fun installTable(sql: File, manifest: DataCategoryManifest, target: File, table: String) {
        verify(sql, manifest.version, listOf(table))
        target.delete()
        require(sql.renameTo(target)) { "could not keep ${target.name}" }
        prefs.edit().putInt(KeyCategory + manifest.category, manifest.version).commit()
    }

    private fun installAudio(sql: File, manifest: DataCategoryManifest) {
        verify(sql, manifest.version, listOf("audio_file"))
        val folder = File(directory, "audio").apply { mkdirs() }
        open(sql).use { db ->
            db.rawQuery("SELECT name, data FROM audio_file", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val fileName = cursor.getString(0)
                    if (AudioNamePattern.matches(fileName)) File(folder, fileName).writeBytes(cursor.getBlob(1))
                }
            }
        }
        prefs.edit().putInt(KeyCategory + DataCategories.Audio, manifest.version).commit()
    }

    private fun open(file: File): SQLiteDatabase = SQLiteDatabase.openDatabase(
        file.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
    )

    /** SQLite must open it, find it whole, at [version], with [tables] filled. */
    private fun verify(file: File, version: Int, tables: List<String>) {
        open(file).use { db ->
            require(db.version == version) { "${file.name} is v${db.version}, not v$version" }
            db.rawQuery("PRAGMA quick_check", null).use { cursor ->
                require(cursor.moveToFirst() && cursor.getString(0) == "ok") { "${file.name} is damaged" }
            }
            tables.forEach { table ->
                db.rawQuery("SELECT COUNT(*) FROM $table", null).use { cursor ->
                    require(cursor.moveToFirst() && cursor.getLong(0) > 0) { "$table is empty" }
                }
            }
        }
    }

    private fun loadPendingFixes(): List<DataFix> = runCatching {
        File(directory, FixesFile).takeIf { it.isFile }?.readText()?.let { json.decodeFromString<List<DataFix>>(it) }
    }.getOrNull() ?: emptyList()

    private fun savePendingFixes(fixes: List<DataFix>) {
        directory.mkdirs()
        File(directory, FixesFile).writeText(json.encodeToString(fixes))
    }

    private class FoundRelease(val data: DataRelease, val assets: Map<String, String>) {
        val tag: String get() = "data-v${data.version}"
    }

    private class ReleaseLink(val dataUrl: String, val assets: Map<String, String>)

    /** The `data-vN` release with the highest N that has a data.json, or null when there is none. */
    private fun latestRelease(): ReleaseLink? {
        val releases = json.parseToJsonElement(downloadText("https://api.github.com/repos/$Repository/releases?per_page=50"))
        return releases.jsonArray.mapNotNull { element ->
            val release = element.jsonObject
            val tag = release["tag_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val number = DataTag.matchEntire(tag)?.groupValues?.get(1)?.toIntOrNull() ?: return@mapNotNull null
            val assets = release["assets"]?.jsonArray?.mapNotNull { asset ->
                val fields = asset.jsonObject
                val name = fields["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val url = fields["browser_download_url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                name to url
            }?.toMap() ?: emptyMap()
            val data = assets["data.json"] ?: return@mapNotNull null
            number to ReleaseLink(data, assets)
        }.maxByOrNull { it.first }?.second
    }

    private fun connect(url: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = true
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream, */*")
        connection.setRequestProperty("User-Agent", "Nihonjo")
        val code = connection.responseCode
        if (code !in 200..299) {
            connection.disconnect()
            error("$url answered $code")
        }
        return connection
    }

    private fun downloadText(url: String): String {
        val connection = connect(url)
        return try {
            connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadFile(url: String, target: File, expectedSize: Long, onProgress: (Long) -> Unit): String {
        val connection = connect(url)
        return try {
            val sha = connection.inputStream.use { input ->
                target.outputStream().buffered().use { output -> copyHashing(input, output, expectedSize, onProgress) }
            }
            require(target.length() == expectedSize) { "size does not match" }
            sha
        } finally {
            connection.disconnect()
        }
    }

    private fun copyHashing(input: InputStream, output: OutputStream, maxBytes: Long, onProgress: (Long) -> Unit = {}): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(1 shl 16)
        var total = 0L
        var reported = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            require(total <= maxBytes) { "file too large" }
            digest.update(buffer, 0, read)
            output.write(buffer, 0, read)
            if (total - reported >= 256 * 1024) {
                reported = total
                onProgress(total)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val Repository = "Arkhins-0/Nihonjo"
        val DataTag = Regex("^data-v(\\d+)$")
        val FileNamePattern = Regex("^[a-z]+\\.zip$")
        val Sha256Pattern = Regex("^[0-9a-fA-F]{64}$")
        val CoursePathPattern = Regex("^(course|kanji)/[a-z0-9_]+\\.json$")
        val AudioNamePattern = Regex("^[A-Za-z0-9._-]+\\.(opus|wav|mp3)$")
        const val MaxDownloadBytes = 300L * 1024 * 1024
        const val MaxSqlBytes = 600L * 1024 * 1024
        const val KeyRelease = "release"
        const val KeySkippedRelease = "skipped_release"
        const val KeyCategory = "category_"
        const val FixesFile = "fixes.json"
        const val PicturesFile = "pictures.sql"

        /** Must hold rows in any dictionary. */
        val DictionaryTables = listOf(
            "vocab_entry", "vocab_kanji_element", "vocab_kana_element", "vocab_sense",
            "vocab_sense_gloss", "sentence", "kanji_data", "kanji_meaning", "kanji_reading",
            "character_stroke", "vocab_deck_card", "kanji_classification"
        )

        /** Asked again at every start; "Not now" only lasts until the app is closed. */
        var sessionSkipped = false
    }
}
