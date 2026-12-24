import com.arkhins.nihonjo.core.course.CatchUpMinimum
import com.arkhins.nihonjo.core.course.catchUpAt
import com.arkhins.nihonjo.core.course.dailyMinutes
import com.arkhins.nihonjo.core.course.kanjiThatOpenReading
import com.arkhins.nihonjo.core.course.kanjiToGoBeforeReading
import kotlin.test.Test
import kotlin.test.assertEquals

class StudyLoadTest {

    private val text = "私[わたし]は毎朝[まいあさ]六時[ろくじ]に起[お]きます。朝[あさ]ご飯[はん]を食[た]べます。"
    // The level's kanji: 起 is a harder level's here, so it never holds the passage back.
    private val taught = "私毎朝六時飯食".toSet()

    @Test
    fun aPassageOpensWhen95PercentOfItsKanjiAreMet() {
        // 私 毎 朝 六 時 朝 飯 食: 8 counted, so all 8 are needed (95% of 8 rounds up to 8).
        assertEquals(0, kanjiToGoBeforeReading(text, "私毎朝六時飯食".toSet(), taught))
        // 朝 is written twice, so meeting it opens the most.
        assertEquals(1, kanjiToGoBeforeReading(text, "私毎六時飯食".toSet(), taught))
        assertEquals(3, kanjiToGoBeforeReading(text, "私毎六時".toSet(), taught))
    }

    @Test
    fun theKanjiThatOpenAPassageAreNamedMostWrittenFirst() {
        // These are what the course teaches first while no passage can be read.
        assertEquals(listOf('朝'), kanjiThatOpenReading(text, "私毎六時飯食".toSet(), taught))
        assertEquals(listOf('朝', '飯', '食'), kanjiThatOpenReading(text, "私毎六時".toSet(), taught))
        assertEquals(emptyList(), kanjiThatOpenReading(text, taught, taught))
    }

    @Test
    fun kanjiOfHarderLevelsAndKanaTextDontHoldReadingBack() {
        assertEquals(0, kanjiToGoBeforeReading("わたしは がくせいです。", emptySet(), taught))
        assertEquals(0, kanjiToGoBeforeReading("起[お]きます。", emptySet(), taught))
    }

    @Test
    fun theDayLoadGrowsWithNewCards() {
        assertEquals(CatchUpMinimum, catchUpAt(4))
        assertEquals(540, catchUpAt(36))
        // 36 new a day: 18 minutes to learn them, 48 for the 360 reviews they bring.
        assertEquals(66, dailyMinutes(36))
        assertEquals(0, dailyMinutes(0))
    }
}
