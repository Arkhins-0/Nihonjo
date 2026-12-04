import com.arkhins.nihonjo.core.user_data.database.StreakData
import com.arkhins.nihonjo.core.user_data.database.currentStreak
import com.arkhins.nihonjo.core.user_data.database.withDays
import com.arkhins.nihonjo.core.user_data.database.withRestDays
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class StreakDaysTest {

    private fun day(d: Int) = LocalDate(2026, 12, d)

    @Test
    fun aListeningDayJoinsTwoRunsOfReviews() {
        // Reviews on the 1st to 3rd and the 5th to 6th; only listening on the 4th.
        val reviews = listOf(StreakData(day(1), day(3), 3), StreakData(day(5), day(6), 2))
        val streaks = reviews.withDays(listOf(day(4)))
        assertEquals(1, streaks.size)
        assertEquals(6, streaks.single().length)
        assertEquals(6, streaks.currentStreak(day(6)))
    }

    @Test
    fun aDayOfOnlyListeningKeepsTheStreakAlive() {
        val reviews = listOf(StreakData(day(1), day(3), 3))
        assertEquals(0, reviews.currentStreak(day(5)))
        assertEquals(5, reviews.withDays(listOf(day(4), day(5))).currentStreak(day(5)))
    }

    @Test
    fun noOtherDaysChangesNothing() {
        val reviews = listOf(StreakData(day(1), day(3), 3))
        assertEquals(reviews, reviews.withDays(emptyList()))
        // a day already reviewed isn't counted twice
        assertEquals(3, reviews.withDays(listOf(day(2))).single().length)
    }
}

class RestDayTest {

    private fun day(d: Int) = LocalDate(2026, 12, d)

    @Test
    fun oneMissedDayAWeekKeepsTheStreak() {
        // Studied the 1st to 3rd, missed the 4th, studied the 5th and 6th.
        val runs = listOf(StreakData(day(1), day(3), 3), StreakData(day(5), day(6), 2)).withRestDays(day(6))
        assertEquals(1, runs.size)
        assertEquals(5, runs.currentStreak(day(6)))
    }

    @Test
    fun aSecondMissedDayInTheSameWeekBreaksIt() {
        val runs = listOf(
            StreakData(day(1), day(3), 3), StreakData(day(5), day(6), 2), StreakData(day(8), day(9), 2)
        ).withRestDays(day(9))
        assertEquals(2, runs.size)
        assertEquals(2, runs.currentStreak(day(9)))
    }

    @Test
    fun yesterdayCanBeTheRestDay() {
        // Last studied the day before yesterday: the streak is still alive today.
        val runs = listOf(StreakData(day(1), day(3), 3)).withRestDays(day(5))
        assertEquals(3, runs.currentStreak(day(5)))
        // Two days missed: gone.
        assertEquals(0, listOf(StreakData(day(1), day(3), 3)).withRestDays(day(6)).currentStreak(day(6)))
    }
}
