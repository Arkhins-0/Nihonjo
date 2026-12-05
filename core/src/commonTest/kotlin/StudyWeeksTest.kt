import com.arkhins.nihonjo.core.course.StudyWeeks
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

class StudyWeeksTest {

    private val zone = TimeZone.UTC
    private val reset = LocalTime(4, 0)
    private fun at(day: Int, hour: Int) = LocalDateTime(2026, 12, day, hour, 0).toInstant(zone)

    // 2026-12-07 is a Monday.
    private val today = LocalDate(2026, 12, 9)

    @Test
    fun reviewsFallIntoMondayWeeks() {
        val weeks = StudyWeeks.of(
            listOf(at(7, 10), at(9, 12), at(6, 22), at(1, 9)),
            today, reset, zone, count = 3
        )
        assertEquals(LocalDate(2026, 11, 23), weeks.weeks.first().start)
        assertEquals(listOf(0, 2, 2), weeks.weeks.map { it.reviews })
    }

    @Test
    fun aReviewBeforeTheResetTimeCountsForTheDayBefore() {
        // 2am on Monday the 7th is still Sunday's study day, so last week.
        val weeks = StudyWeeks.of(listOf(at(7, 2)), today, reset, zone, count = 2)
        assertEquals(listOf(1, 0), weeks.weeks.map { it.reviews })
    }

    @Test
    fun aPersonalBestBeatsEveryEarlierWeek() {
        val beaten = StudyWeeks.of(listOf(at(1, 9), at(8, 9), at(8, 10)), today, reset, zone, count = 3)
        assertTrue(beaten.isPersonalBest)
        assertEquals(1, beaten.previousBest?.reviews)

        val tied = StudyWeeks.of(listOf(at(1, 9), at(8, 9)), today, reset, zone, count = 3)
        assertFalse(tied.isPersonalBest)

        val first = StudyWeeks.of(listOf(at(8, 9)), today, reset, zone, count = 3)
        assertNull(first.previousBest)
        assertFalse(first.isPersonalBest)
    }
}
