import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import com.arkhins.nihonjo.core.listening.PackMagic
import com.arkhins.nihonjo.core.listening.Sha256
import com.arkhins.nihonjo.core.listening.fileSha256
import com.arkhins.nihonjo.core.listening.readPackIndex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

class ListeningRecordingsTest {

    private fun sha256(bytes: ByteArray): String = Sha256().apply { update(bytes) }.hex()

    @Test
    fun sha256MatchesKnownHashes() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", sha256(ByteArray(0)))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", sha256("abc".encodeToByteArray()))
        // 56 bytes: the padding spills into a second block.
        assertEquals(
            "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            sha256("abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq".encodeToByteArray())
        )
    }

    @Test
    fun sha256IsTheSameHoweverTheBytesAreFed() {
        val million = ByteArray(1_000_000) { 'a'.code.toByte() }
        val expected = "cdc76e5c9914fb9281a1c7e284d73e67f1809a48a497200e046d39ccc7112cd0"
        assertEquals(expected, sha256(million))
        val pieces = Sha256()
        var at = 0
        var size = 1
        while (at < million.size) {
            val take = minOf(size, million.size - at)
            pieces.update(million, at, take)
            at += take
            size = size * 3 % 1000 + 1
        }
        assertEquals(expected, pieces.hex())
    }

    private fun packFile(name: String, head: ByteArray, list: String, audio: ByteArray): Path {
        val path = Path(SystemTemporaryDirectory, name)
        val sink = SystemFileSystem.sink(path).buffered()
        sink.write(head)
        val bytes = list.encodeToByteArray()
        sink.writeInt(bytes.size)
        sink.write(bytes)
        sink.write(audio)
        sink.close()
        return path
    }

    @Test
    fun aPackFileGivesBackItsListAndItsHash() {
        val list = """{"level":"N5","clips":[{"id":"n5-reply-001","offset":120,"length":3},{"id":"n5-point-001","offset":123,"length":2}],"later":"ignored"}"""
        val audio = byteArrayOf(1, 2, 3, 4, 5)
        val path = packFile("nihonjo-pack-test.njp", PackMagic, list, audio)
        try {
            val index = readPackIndex(path)
            assertEquals("N5", index.level)
            assertEquals(listOf("n5-reply-001", "n5-point-001"), index.clips.map { it.id })
            assertEquals(123L, index.clips[1].offset)
            assertEquals(2L, index.clips[1].length)
            val whole = PackMagic + byteArrayOf(0, 0, 0, list.encodeToByteArray().size.toByte()) + list.encodeToByteArray() + audio
            assertEquals(sha256(whole), fileSha256(path))
        } finally {
            SystemFileSystem.delete(path, mustExist = false)
        }
    }

    @Test
    fun aFileThatIsNotAPackIsRefused() {
        val path = packFile("nihonjo-not-a-pack.njp", "ID3!".encodeToByteArray(), "{}", ByteArray(0))
        try {
            assertFails { readPackIndex(path) }
        } finally {
            SystemFileSystem.delete(path, mustExist = false)
        }
    }

}
