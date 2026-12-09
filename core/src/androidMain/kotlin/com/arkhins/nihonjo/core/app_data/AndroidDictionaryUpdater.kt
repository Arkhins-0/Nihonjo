package com.arkhins.nihonjo.core.app_data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.arkhins.nihonjo.BuildConfig
import com.arkhins.nihonjo.core.logger.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
import java.util.zip.GZIPInputStream

/**
 * Checks the GitHub `dict-vN` releases and stages a newer dictionary for the next start
 * (see DictionaryUpdates.kt). The database in use is never touched here.
 */
class AndroidDictionaryUpdater(
    private val context: Context
) : DictionaryUpdater {

    private val state = DictionaryUpdateState(context)
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    override suspend fun allowsMobileData(): Boolean = withContext(Dispatchers.IO) { !state.wifiOnly }

    override suspend fun setAllowMobileData(allowed: Boolean) = withContext(Dispatchers.IO) {
        state.setWifiOnly(!allowed)
    }

    override suspend fun history(): List<DictionaryUpdateRecord> = withContext(Dispatchers.IO) { state.history }

    override suspend fun takeAppliedUpdate(): DictionaryUpdateResult.Applied? = withContext(Dispatchers.IO) {
        state.takeApplied()?.let { (version, notes) -> DictionaryUpdateResult.Applied(version, notes) }
    }

    override suspend fun check(force: Boolean): DictionaryUpdateResult = mutex.withLock {
        withContext(Dispatchers.IO) { checkNow(force) }
    }

    private fun checkNow(force: Boolean): DictionaryUpdateResult {
        val now = System.currentTimeMillis()
        if (!force && now - state.lastCheckMillis < CheckIntervalMillis) return DictionaryUpdateResult.Skipped
        if (state.wifiOnly && !isOnUnmeteredNetwork()) return DictionaryUpdateResult.Skipped

        val download = File(state.directory, "download.part")
        val unpacked = File(state.directory, "pending.part")
        return try {
            val release = latestRelease()
            if (release == null) {
                state.saveLastCheck(now)
                return DictionaryUpdateResult.UpToDate
            }
            val manifest = json.decodeFromString<DictionaryManifest>(downloadText(release.manifestUrl))
            state.saveLastCheck(now)

            if (manifest.schema != AppDataSchemaVersion) {
                // A newer layout needs the app update that reads it; an older one is never used again.
                return if (manifest.schema > AppDataSchemaVersion) DictionaryUpdateResult.NeedsNewerApp
                else DictionaryUpdateResult.UpToDate
            }
            if (manifest.minAppVersionCode > BuildConfig.versionCode) return DictionaryUpdateResult.NeedsNewerApp

            val inUse = maxOf(
                AppDataDatabaseVersion,
                (state.usableActiveVersion ?: 0).toLong(),
                (state.usablePendingVersion ?: 0).toLong()
            )
            if (manifest.version <= inUse) return DictionaryUpdateResult.UpToDate

            require(FileNamePattern.matches(manifest.file)) { "bad file name ${manifest.file}" }
            require(manifest.size in 1..MaxDownloadBytes) { "bad size ${manifest.size}" }
            require(Sha256Pattern.matches(manifest.sha256)) { "bad sha256" }

            state.directory.mkdirs()
            download.delete()
            unpacked.delete()

            val url = release.assets[manifest.file]
                ?: "https://github.com/$Repository/releases/download/${release.tag}/${manifest.file}"
            val downloadedSha = downloadFile(url, download, manifest.size)
            require(downloadedSha.equals(manifest.sha256, ignoreCase = true)) { "sha256 does not match" }

            val unpackedSha = GZIPInputStream(download.inputStream().buffered()).use { input ->
                unpacked.outputStream().buffered().use { output -> copyHashing(input, output, MaxDatabaseBytes) }
            }
            download.delete()
            if (manifest.databaseSha256.isNotBlank()) {
                require(unpackedSha.equals(manifest.databaseSha256, ignoreCase = true)) { "database sha256 does not match" }
            }
            if (manifest.databaseSize > 0) {
                require(unpacked.length() == manifest.databaseSize) { "database size does not match" }
            }

            verifyDatabase(unpacked, manifest.version)

            // Staged: the provider switches to it at the next start.
            val pending = state.pendingFile
            state.clearPending()
            pending.delete()
            require(unpacked.renameTo(pending)) { "could not stage the dictionary" }
            state.setPending(manifest.version, manifest.schema, manifest.notes)
            Logger.d("dictionary v${manifest.version} staged")
            DictionaryUpdateResult.Downloaded(manifest.version, manifest.notes)
        } catch (e: Exception) {
            Logger.d("dictionary check failed: ${e.message}")
            download.delete()
            unpacked.delete()
            DictionaryUpdateResult.Failed
        }
    }

    private fun isOnUnmeteredNetwork(): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private class Release(val tag: String, val manifestUrl: String, val assets: Map<String, String>)

    /** The `dict-vN` release with the highest N that has a manifest, or null when there is none. */
    private fun latestRelease(): Release? {
        val releases = json.parseToJsonElement(
            downloadText("https://api.github.com/repos/$Repository/releases?per_page=50")
        )
        return releases.jsonArray.mapNotNull { element ->
            val release = element.jsonObject
            val tag = release["tag_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val number = DictionaryTag.matchEntire(tag)?.groupValues?.get(1)?.toIntOrNull() ?: return@mapNotNull null
            val assets = release["assets"]?.jsonArray?.mapNotNull { asset ->
                val fields = asset.jsonObject
                val name = fields["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val url = fields["browser_download_url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                name to url
            }?.toMap() ?: emptyMap()
            val manifest = assets["manifest.json"] ?: return@mapNotNull null
            number to Release(tag, manifest, assets)
        }.maxByOrNull { it.first }?.second
    }

    private fun open(url: String): HttpURLConnection {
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
        val connection = open(url)
        return try {
            connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            connection.disconnect()
        }
    }

    /** Writes [url] to [target]; fails past [expectedSize] or short of it. Returns the sha256. */
    private fun downloadFile(url: String, target: File, expectedSize: Long): String {
        val connection = open(url)
        return try {
            val sha = connection.inputStream.use { input ->
                target.outputStream().buffered().use { output -> copyHashing(input, output, expectedSize) }
            }
            require(target.length() == expectedSize) { "size does not match" }
            sha
        } finally {
            connection.disconnect()
        }
    }

    private fun copyHashing(input: InputStream, output: OutputStream, maxBytes: Long): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(1 shl 16)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            require(total <= maxBytes) { "file too large" }
            digest.update(buffer, 0, read)
            output.write(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** SQLite must open it, find it whole, at [version], with the main tables filled. */
    private fun verifyDatabase(file: File, version: Int) {
        val db = SQLiteDatabase.openDatabase(
            file.path,
            null,
            SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        )
        try {
            require(db.version == version) { "database is v${db.version}, not v$version" }
            db.rawQuery("PRAGMA quick_check", null).use { cursor ->
                require(cursor.moveToFirst() && cursor.getString(0) == "ok") { "database is damaged" }
            }
            FilledTables.forEach { table ->
                db.rawQuery("SELECT COUNT(*) FROM $table", null).use { cursor ->
                    require(cursor.moveToFirst() && cursor.getLong(0) > 0) { "$table is empty" }
                }
            }
            SearchTables.forEach { table ->
                db.rawQuery("SELECT 1 FROM $table LIMIT 1", null).use { }
            }
        } finally {
            db.close()
        }
    }

    private companion object {
        const val Repository = "Arkhins-0/Nihonjo"
        val DictionaryTag = Regex("^dict-v(\\d+)$")
        val FileNamePattern = Regex("^[A-Za-z0-9._-]+\\.gz$")
        val Sha256Pattern = Regex("^[0-9a-fA-F]{64}$")
        const val CheckIntervalMillis = 24L * 60 * 60 * 1000
        const val MaxDownloadBytes = 200L * 1024 * 1024
        const val MaxDatabaseBytes = 400L * 1024 * 1024

        /** Must hold rows in any dictionary. */
        val FilledTables = listOf(
            "vocab_entry", "vocab_kanji_element", "vocab_kana_element", "vocab_sense",
            "vocab_sense_gloss", "sentence", "kanji_data", "kanji_meaning", "kanji_reading",
            "character_stroke", "vocab_deck_card"
        )

        /** Must exist (schema 2); the kana one may be empty. */
        val SearchTables = listOf(
            "sentence_character", "vocab_kanji_element_character", "vocab_kana_element_character"
        )
    }

}
