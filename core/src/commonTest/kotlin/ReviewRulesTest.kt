import com.arkhins.nihonjo.core.app_data.data.FuriganaStringCompound
import com.arkhins.nihonjo.core.course.CourseSettings
import com.arkhins.nihonjo.core.course.allKanjiMet
import com.arkhins.nihonjo.core.course.parseFuriganaMarkup
import com.arkhins.nihonjo.core.course.unmetKanjiAsKana
import com.arkhins.nihonjo.core.srs.ReviewSpread
import com.arkhins.nihonjo.core.srs.SrsCardKey
import com.arkhins.nihonjo.core.srs.SrsPracticeType
import com.arkhins.nihonjo.core.srs.isReviewed
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReviewRulesTest {

    private fun settings(writes: Boolean) = CourseSettings(
        targetLevel = 5,
        examDate = "2027-07-04",
        kanjiWriting = writes,
        letterDeckIds = emptyMap(),
        vocabDeckIds = emptyMap(),
        learnByWriting = writes
    )

    @Test
    fun aWordShowsItsKanjiOnlyOnceAllAreLearned() {
        assertFalse("月曜日".allKanjiMet(setOf('月', '日')))
        assertTrue("月曜日".allKanjiMet(setOf('月', '曜', '日')))
        assertFalse("ごご".allKanjiMet(emptySet()))
    }

    @Test
    fun aWordWithAKanjiNotLearnedIsWrittenInKana() {
        val text = parseFuriganaMarkup("月曜日[げつようび]に 日本[にほん]へ行[い]きます。").unmetKanjiAsKana(setOf('月', '日', '本', '行'))
        assertEquals("げつようびに 日本へ行きます。", text.compounds.joinToString("") { it.text })
        // Learned words keep their reading, to show over them when asked.
        assertTrue(FuriganaStringCompound("日本", "にほん") in text.compounds)
        // No course: left as written.
        val plain = parseFuriganaMarkup("月曜日[げつようび]").unmetKanjiAsKana(null)
        assertEquals("月曜日", plain.compounds.joinToString("") { it.text })
    }

    @Test
    fun onlyCardsStillAskedCountAsReviews() {
        val course = settings(writes = false)
        val quizzed = setOf("42")
        assertFalse(SrsCardKey("p1", SrsPracticeType.Grammar.value).isReviewed(course, quizzed))
        assertFalse(SrsCardKey("p1", SrsPracticeType.Grammar.value).isReviewed(null, quizzed))
        // A word's flashcard stays behind once its quiz took over; until then it brings the first quiz.
        assertFalse(SrsCardKey("42", SrsPracticeType.VocabFlashcard.value).isReviewed(course, quizzed))
        assertTrue(SrsCardKey("7", SrsPracticeType.VocabFlashcard.value).isReviewed(course, quizzed))
        assertTrue(SrsCardKey("42", SrsPracticeType.VocabReadingPicker.value).isReviewed(course, quizzed))
        // Writing only while the course teaches it.
        assertFalse(SrsCardKey("日", SrsPracticeType.LetterWriting.value).isReviewed(course, quizzed))
        assertTrue(SrsCardKey("日", SrsPracticeType.LetterWriting.value).isReviewed(settings(writes = true), quizzed))
        assertTrue(SrsCardKey("日", SrsPracticeType.LetterReading.value).isReviewed(course, quizzed))
    }

    @Test
    fun reviewsMoveOnlyALittleAndOnlyWhenFarOff() {
        assertEquals(0, ReviewSpread.window(1))
        assertEquals(0, ReviewSpread.window(2))
        assertEquals(1, ReviewSpread.window(5))
        assertEquals(2, ReviewSpread.window(10))
        assertEquals(3, ReviewSpread.window(30))
        assertEquals(ReviewSpread.MaxShift, ReviewSpread.window(400))
    }

    @Test
    fun aReviewGoesToTheQuietestDayNearby() {
        // Day 5 is busy, day 4 and 6 are quieter: the quietest wins.
        val load = mapOf(4 to 10, 5 to 30, 6 to 3)
        assertEquals(6, ReviewSpread.pick(5, seed = 0) { load.getValue(it) })
        assertEquals(6, ReviewSpread.pick(5, seed = 1) { load.getValue(it) })
        // Even days: the card keeps its own date.
        assertEquals(5, ReviewSpread.pick(5, seed = 0) { 8 })
        // A tie either side goes the way the card's seed says.
        val sides = mapOf(4 to 1, 5 to 9, 6 to 1)
        assertEquals(6, ReviewSpread.pick(5, seed = 0) { sides.getValue(it) })
        assertEquals(4, ReviewSpread.pick(5, seed = 1) { sides.getValue(it) })
        // Close reviews never move.
        assertEquals(1, ReviewSpread.pick(1, seed = 0) { if (it == 1) 100 else 0 })
    }

    @Test
    fun aBigStudyDayIsSpreadOut() {
        // 60 cards all due in 10 days, placed one by one: no day ends up with nearly all of them.
        val load = mutableMapOf<Int, Int>()
        repeat(60) { card ->
            val day = ReviewSpread.pick(10, seed = card) { load[it] ?: 0 }
            load[day] = (load[day] ?: 0) + 1
        }
        assertEquals(60, load.values.sum())
        assertTrue(load.keys.all { it in 8..12 })
        assertTrue(load.values.max() <= 12)
    }

}
