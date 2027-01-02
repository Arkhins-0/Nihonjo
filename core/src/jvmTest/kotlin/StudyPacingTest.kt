import com.arkhins.nihonjo.core.course.missingKanji
import com.arkhins.nihonjo.core.course.wordsOpenedBy
import com.arkhins.nihonjo.core.srs.paceFirstQuizzes
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The first word quizzes are spread over days, and the kanji that free the most waiting words are found. */
class StudyPacingTest {

    private val today = LocalDate(2027, 1, 2)
    private fun day(n: Int) = today.plus(n, DateTimeUnit.DAY)

    @Test
    fun firstQuizzesAreCappedAndTheOldestComeFirst() {
        // 100 words whose flashcards are already due, and 10 due tomorrow.
        val due = (1L..100L).associateWith { day(-3) } + (101L..110L).associateWith { day(1) }
        val days = paceFirstQuizzes(due, today, leftToday = 40, perDay = 40)
        assertEquals(40, days.values.count { it == today })
        assertEquals((1L..40L).toSet(), days.filterValues { it == today }.keys)
        assertEquals(40, days.values.count { it == day(1) })
        // Tomorrow's own words wait behind the older ones.
        assertEquals(day(2), days[100L])
        assertEquals(day(2), days[101L])
        assertEquals(110, days.size)
    }

    @Test
    fun aDayAlreadyUsedUpStartsTomorrow() {
        val days = paceFirstQuizzes(mapOf(1L to today, 2L to today), today, leftToday = 0, perDay = 1)
        assertEquals(day(1), days[1L])
        assertEquals(day(2), days[2L])
    }

    @Test
    fun noQuizComesBeforeItsFlashcardIsDue() {
        val days = paceFirstQuizzes(mapOf(1L to day(5)), today, leftToday = 40)
        assertEquals(day(5), days[1L])
    }

    @Test
    fun aKanjiOpensTheWordsThatWaitOnlyForIt() {
        val known = setOf('日', '本')
        assertEquals(listOf('語'), missingKanji("日本語", known))
        assertEquals(emptyList(), missingKanji("日本", known))
        // 日本語 and 英語... 英語 waits for two kanji, so 語 alone does not open it.
        val opened = wordsOpenedBy(listOf("日本語", "本語", "英語", "日本"), known)
        assertEquals(2, opened['語'])
        assertNull(opened['英'])
    }
}
