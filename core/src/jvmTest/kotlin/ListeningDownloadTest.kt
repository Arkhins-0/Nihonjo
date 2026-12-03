import com.sun.net.httpserver.HttpServer
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.listening.ListeningRecordings
import com.arkhins.nihonjo.core.listening.PackState
import com.arkhins.nihonjo.core.listening.RecordingPack
import com.arkhins.nihonjo.core.listening.RecordingPacksFile
import com.arkhins.nihonjo.core.listening.RecordingsFolder
import java.io.File
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Downloading a listening pack from a server on this machine: whole, broken off, and wrong. */
class ListeningDownloadTest {

    private val clips = listOf(
        "l5-reply-001" to ByteArray(90_000) { (it % 251).toByte() },
        "l5-point-001" to ByteArray(60_000) { (it % 13).toByte() }
    )
    private val pack = packBytes()
    private val file = "listening-n5.njp"

    private lateinit var server: HttpServer
    private lateinit var folder: File

    /** The Range header of every request, or "" where there was none. */
    private val ranges = mutableListOf<String>()

    /** The server stops after this many bytes of a response, as a lost connection does. */
    private var cutAfter: Int? = null

    private fun packBytes(): ByteArray {
        var start = 0
        while (true) {
            var at = start
            val list = clips.joinToString(",", """{"level":"N5","clips":[""", "]}") { (id, data) ->
                """{"id":"$id","offset":$at,"length":${data.size}}""".also { at += data.size }
            }.toByteArray()
            if (8 + list.size == start) {
                return "NJLP".toByteArray() + ByteBuffer.allocate(4).putInt(list.size).array() + list +
                        clips.fold(ByteArray(0)) { all, (_, data) -> all + data }
            }
            start = 8 + list.size
        }
    }

    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @BeforeTest
    fun start() {
        folder = Files.createTempDirectory("nihonjo-packs").toFile()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val range = exchange.requestHeaders.getFirst("Range").orEmpty()
            synchronized(ranges) { ranges += range }
            val from = Regex("bytes=(\\d+)-").find(range)?.groupValues?.get(1)?.toInt() ?: 0
            val body = pack.copyOfRange(from, pack.size)
            if (from > 0) exchange.responseHeaders.add("Content-Range", "bytes $from-${pack.size - 1}/${pack.size}")
            exchange.sendResponseHeaders(if (from > 0) 206 else 200, body.size.toLong())
            val sent = cutAfter?.coerceAtMost(body.size) ?: body.size
            runCatching {
                exchange.responseBody.write(body, 0, sent)
                exchange.responseBody.flush()
            }
            exchange.close()
        }
        server.start()
    }

    @AfterTest
    fun stop() {
        server.stop(0)
        folder.deleteRecursively()
    }

    private fun recordings(sha: String = sha256(pack)) = ListeningRecordings(
        folder = RecordingsFolder(folder.path),
        engineFactory = CIO,
        scope = CoroutineScope(Dispatchers.Default),
        listed = {
            RecordingPacksFile(
                base = "http://127.0.0.1:${server.address.port}/",
                packs = listOf(RecordingPack(level = "N5", file = file, bytes = pack.size.toLong(), sha256 = sha))
            )
        }
    )

    /** Starts the download and waits until it has ended one way or the other. */
    private suspend fun ListeningRecordings.fetch(): PackState {
        download(JlptLevel.N5)
        return withTimeout(30_000) { packs.first { it[JlptLevel.N5] !is PackState.Downloading }.getValue(JlptLevel.N5) }
    }

    private fun stored(path: String, offset: Long, length: Long): ByteArray = RandomAccessFile(path, "r").use {
        it.seek(offset)
        ByteArray(length.toInt()).also(it::readFully)
    }

    @Test
    fun aPackIsDownloadedCheckedAndItsRecordingsFound() = runBlocking {
        val recordings = recordings()
        recordings.load()
        assertEquals(PackState.Offered(pack.size.toLong()), recordings.packs.value[JlptLevel.N5])
        assertNull(recordings.find("l5-point-001"))

        assertEquals(PackState.Installed(pack.size.toLong()), recordings.fetch())
        assertContentEquals(pack, File(folder, file).readBytes())
        clips.forEach { (id, data) ->
            val clip = assertNotNull(recordings.find(id))
            assertContentEquals(data, stored(clip.path, clip.offset, clip.length))
        }
        assertNull(recordings.find("l5-reply-999"))

        // The next start of the app finds it without asking the server again.
        val later = recordings()
        later.load()
        assertTrue(later.installed(JlptLevel.N5))
        assertNotNull(later.find("l5-reply-001"))
        assertEquals(listOf(""), ranges)
    }

    @Test
    fun aBrokenDownloadGoesOnFromWhereItStopped() = runBlocking {
        val recordings = recordings()
        recordings.load()
        cutAfter = 50_000
        assertEquals(PackState.Offered(pack.size.toLong(), failed = true), recordings.fetch())
        val arrived = File(folder, "$file.part").length()
        assertTrue(arrived in 1 until pack.size, "kept $arrived bytes")
        assertFalse(File(folder, file).exists())

        cutAfter = null
        assertEquals(PackState.Installed(pack.size.toLong()), recordings.fetch())
        assertEquals(listOf("", "bytes=$arrived-"), ranges)
        assertContentEquals(pack, File(folder, file).readBytes())
        assertFalse(File(folder, "$file.part").exists())
    }

    @Test
    fun aFileThatDoesNotMatchTheAppsListIsThrownAway() = runBlocking {
        val recordings = recordings(sha = sha256(pack + 1))
        recordings.load()
        assertEquals(PackState.Offered(pack.size.toLong(), failed = true), recordings.fetch())
        assertTrue(folder.listFiles().orEmpty().isEmpty())
        assertNull(recordings.find("l5-reply-001"))
    }

    @Test
    fun removingAPackTakesItsRecordingsAway() = runBlocking {
        val recordings = recordings()
        recordings.load()
        recordings.fetch()
        recordings.remove(JlptLevel.N5)
        withTimeout(10_000) { recordings.packs.first { it[JlptLevel.N5] is PackState.Offered } }
        assertNull(recordings.find("l5-reply-001"))
        assertFalse(File(folder, file).exists())
    }

}
