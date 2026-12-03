package com.arkhins.nihonjo.core.listening

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.logger.Logger

// Recorded voices for the JLPT-style listening items. The recordings are too large to bundle,
// so each level has one pack file that is downloaded once and kept on the device. A pack is
// every item's MP3 one after another, behind a list of where each one lies.

/** The packs this version of the app plays (files/course/listening_packs.json), one per level. */
@Serializable
data class RecordingPacksFile(
    /** Where the pack files are downloaded from: each [RecordingPack.file] is added to it. */
    val base: String = "",
    val packs: List<RecordingPack> = emptyList(),
    /** The credit line each voice asks for. */
    val credits: List<String> = emptyList()
)

/** One level's pack. The app takes only the file with this size and [sha256]. */
@Serializable
data class RecordingPack(
    val level: String,
    val file: String,
    val bytes: Long,
    val sha256: String
)

/** The list at the head of a pack file. */
@Serializable
data class PackIndex(
    val level: String = "",
    val clips: List<PackClip> = emptyList()
)

/** The recording of the listening item [id]: [length] bytes of MP3, [offset] bytes into the file. */
@Serializable
data class PackClip(val id: String, val offset: Long, val length: Long)

/** A recording to play: a stretch of a pack file. */
data class ClipLocation(val path: String, val offset: Long, val length: Long)

/** The folder the packs are kept in: the app's own, and left out of backups. */
class RecordingsFolder(val path: String)

/** Plays a recording out of a pack file. One per platform. */
interface ClipPlayer {

    /** Plays [clip], replacing anything playing. [onDone] is called once, when it ends or is cut off. */
    fun play(clip: ClipLocation, rate: Float, onDone: () -> Unit)

    fun stop()
}

sealed interface PackState {

    /** Not on this device. [failed] after a download that broke off or didn't check out. */
    data class Offered(val bytes: Long, val failed: Boolean = false) : PackState

    data class Downloading(val received: Long, val bytes: Long) : PackState {
        val percent: Int get() = if (bytes <= 0) 0 else (received * 100 / bytes).toInt().coerceIn(0, 100)
    }

    data class Installed(val bytes: Long) : PackState
}

/** The first bytes of every pack file, before the length of its list and the list itself. */
internal val PackMagic = byteArrayOf('N'.code.toByte(), 'J'.code.toByte(), 'L'.code.toByte(), 'P'.code.toByte())

private const val MaxIndexBytes = 4 * 1024 * 1024
private const val BufferBytes = 64 * 1024

private val PackJson = Json { ignoreUnknownKeys = true }

/** Reads the list at the head of the pack file at [path]. Throws when it isn't a pack. */
internal fun readPackIndex(path: Path): PackIndex {
    val source = SystemFileSystem.source(path).buffered()
    try {
        require(source.readByteArray(PackMagic.size).contentEquals(PackMagic)) { "not a listening pack" }
        val length = source.readInt()
        require(length in 1..MaxIndexBytes) { "bad pack list" }
        return PackJson.decodeFromString(source.readByteArray(length).decodeToString())
    } finally {
        source.close()
    }
}

/** The SHA-256 of the file at [path], as lowercase hex. */
internal fun fileSha256(path: Path): String {
    val sha = Sha256()
    val buffer = ByteArray(BufferBytes)
    val source = SystemFileSystem.source(path).buffered()
    try {
        while (true) {
            val read = source.readAtMostTo(buffer, 0, buffer.size)
            if (read < 0) break
            sha.update(buffer, 0, read)
        }
    } finally {
        source.close()
    }
    return sha.hex()
}

/** The list of packs bundled with the app; empty when it can't be read. */
@OptIn(ExperimentalResourceApi::class)
suspend fun bundledRecordingPacks(): RecordingPacksFile = runCatching {
    PackJson.decodeFromString<RecordingPacksFile>(Res.readBytes("files/course/listening_packs.json").decodeToString())
}.onFailure { Logger.d("listening packs not listed: ${it.message}") }.getOrNull() ?: RecordingPacksFile()

/**
 * The recorded packs: which levels have one, which are on this device, and where each item's
 * recording lies. Downloads go on while the app is open, and an interrupted one is picked up
 * where it stopped.
 */
class ListeningRecordings(
    private val folder: RecordingsFolder,
    private val engineFactory: HttpClientEngineFactory<*>,
    private val scope: CoroutineScope,
    private val listed: suspend () -> RecordingPacksFile = ::bundledRecordingPacks
) {

    // A pack takes longer than the engines' default limit for one request.
    private val client by lazy {
        HttpClient(engineFactory) {
            install(HttpTimeout) {
                requestTimeoutMillis = Long.MAX_VALUE
                socketTimeoutMillis = 30_000
            }
        }
    }

    private val mutex = Mutex()
    private var manifest: RecordingPacksFile? = null
    private val clips = mutableMapOf<String, ClipLocation>()
    private val jobs = mutableMapOf<JlptLevel, Job>()

    private val _packs = MutableStateFlow<Map<JlptLevel, PackState>>(emptyMap())

    /** The levels that have a pack, and where each stands. A level without one isn't in the map. */
    val packs: StateFlow<Map<JlptLevel, PackState>> = _packs

    private val _credits = MutableStateFlow<List<String>>(emptyList())

    /** The voices' credit lines; empty while no pack is published. */
    val credits: StateFlow<List<String>> = _credits

    fun installed(level: JlptLevel): Boolean = _packs.value[level] is PackState.Installed

    /** Reads the list of packs and finds those already on this device. Does it once. */
    suspend fun load() = mutex.withLock {
        if (manifest != null) return@withLock
        val file = listed()
        manifest = file
        _credits.value = file.credits
        _packs.value = withContext(Dispatchers.IO) {
            file.packs.mapNotNull { pack ->
                val level = levelOf(pack) ?: return@mapNotNull null
                level to if (index(pack)) PackState.Installed(pack.bytes) else PackState.Offered(pack.bytes)
            }.toMap()
        }
    }

    /** Where the recording of a listening item lies, or null when its pack isn't on this device. */
    suspend fun find(clip: String): ClipLocation? {
        load()
        return mutex.withLock { clips[clip] }
    }

    fun download(level: JlptLevel) {
        val pack = pack(level) ?: return
        if (jobs[level]?.isActive == true || installed(level)) return
        set(level, PackState.Downloading(0, pack.bytes))
        jobs[level] = scope.launch {
            val done = try {
                withContext(Dispatchers.IO) { fetch(level, pack) }
            } catch (cancelled: CancellationException) {
                set(level, PackState.Offered(pack.bytes))
                throw cancelled
            } catch (error: Throwable) {
                Logger.d("listening pack ${pack.file} not downloaded: ${error.message}")
                false
            }
            set(level, if (done) PackState.Installed(pack.bytes) else PackState.Offered(pack.bytes, failed = true))
        }
    }

    /** Stops a download. What has arrived is kept, so the next try goes on from there. */
    fun cancel(level: JlptLevel) {
        jobs.remove(level)?.cancel()
    }

    /** Takes the level's pack off this device. */
    fun remove(level: JlptLevel) {
        val pack = pack(level) ?: return
        cancel(level)
        scope.launch {
            val file = Path(folder.path, pack.file)
            mutex.withLock {
                clips.filterValues { it.path == file.toString() }.keys.forEach(clips::remove)
                withContext(Dispatchers.IO) {
                    SystemFileSystem.delete(file, mustExist = false)
                    SystemFileSystem.delete(Path(folder.path, pack.file + PartSuffix), mustExist = false)
                }
            }
            set(level, PackState.Offered(pack.bytes))
        }
    }

    private fun pack(level: JlptLevel): RecordingPack? = manifest?.packs?.find { levelOf(it) == level }

    private fun levelOf(pack: RecordingPack): JlptLevel? = JlptLevel.entries.find { it.label.equals(pack.level, ignoreCase = true) }

    private fun set(level: JlptLevel, state: PackState) = _packs.update { it + (level to state) }

    /** Notes where the pack's recordings lie. False when the file isn't there or isn't whole. */
    private fun index(pack: RecordingPack): Boolean {
        val path = Path(folder.path, pack.file)
        if (SystemFileSystem.metadataOrNull(path)?.size != pack.bytes) return false
        val index = runCatching { readPackIndex(path) }.getOrNull() ?: return false
        index.clips.forEach { clips[it.id] = ClipLocation(path.toString(), it.offset, it.length) }
        return true
    }

    /** Downloads what is missing of the pack, checks it against the app's list and puts it in place. */
    private suspend fun fetch(level: JlptLevel, pack: RecordingPack): Boolean {
        val base = manifest?.base?.takeIf { it.isNotBlank() } ?: return false
        val directory = Path(folder.path)
        SystemFileSystem.createDirectories(directory)
        val part = Path(directory, pack.file + PartSuffix)
        var have = SystemFileSystem.metadataOrNull(part)?.size ?: 0L
        if (have > pack.bytes) {
            SystemFileSystem.delete(part, mustExist = false)
            have = 0
        }
        if (have < pack.bytes) {
            client.prepareGet(base + pack.file) {
                if (have > 0) header(HttpHeaders.Range, "bytes=$have-")
            }.execute { response ->
                // A server that doesn't go on from the middle sends the whole file again.
                val resumed = response.status == HttpStatusCode.PartialContent
                if (!resumed && response.status != HttpStatusCode.OK) error("HTTP ${response.status.value}")
                if (!resumed) have = 0
                val channel = response.bodyAsChannel()
                val buffer = ByteArray(BufferBytes)
                val sink = SystemFileSystem.sink(part, append = resumed).buffered()
                try {
                    while (true) {
                        val read = channel.readAvailable(buffer, 0, buffer.size)
                        if (read < 0) break
                        sink.write(buffer, 0, read)
                        have += read
                        set(level, PackState.Downloading(have, pack.bytes))
                    }
                } finally {
                    sink.close()
                }
            }
        }
        // Broken off: what has arrived stays, and the next try asks for the rest.
        if (have < pack.bytes) return false
        if (have > pack.bytes || fileSha256(part) != pack.sha256.lowercase()) {
            SystemFileSystem.delete(part, mustExist = false)
            return false
        }
        val file = Path(directory, pack.file)
        SystemFileSystem.delete(file, mustExist = false)
        SystemFileSystem.atomicMove(part, file)
        return mutex.withLock { index(pack) }
    }

    private companion object {
        const val PartSuffix = ".part"
    }
}
