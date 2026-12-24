import com.arkhins.nihonjo.core.course.nearReadings
import com.arkhins.nihonjo.core.course.readingStem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SentenceQuestionTest {

    @Test
    fun wrongReadingsAreTheTestsSlips() {
        val near = nearReadings("こうこう")
        // A long vowel dropped, a sound voiced.
        assertTrue("ここう" in near)
        assertTrue("ごうこう" in near)
        assertFalse("こうこう" in near)
        // A small っ dropped, and ゃゅょ written full size.
        assertTrue("がこう" in nearReadings("がっこう"))
        assertTrue("きよう" in nearReadings("きょう"))
        // None starts with っ or ん.
        assertTrue(nearReadings("かみ").none { it.startsWith("っ") || it.startsWith("ん") })
    }

    @Test
    fun dictionaryReadingsBecomeWhatIsWrittenOverTheKanji() {
        assertEquals("かえ", readingStem("かえ.る"))
        assertEquals("ふる", readingStem("-ふる.す"))
        assertEquals("こ", readingStem("コ"))
        assertEquals("しん", readingStem("シン"))
    }
}
