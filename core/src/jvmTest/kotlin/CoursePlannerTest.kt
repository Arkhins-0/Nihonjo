import com.arkhins.nihonjo.core.course.CoursePace
import com.arkhins.nihonjo.core.course.CoursePlanner
import com.arkhins.nihonjo.core.course.DailyMost
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.LevelWork
import com.arkhins.nihonjo.core.time.TimeUtils
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A level is finished only when everything in it is done, its reading passages included. */
class CoursePlannerTest {

    private val today = LocalDate(2026, 12, 20)
    private val planner = CoursePlanner(object : TimeUtils {
        override fun getCurrentDate() = today
        override fun getCurrentTime() = LocalDateTime(2026, 12, 20, 12, 0)
        override fun now() = Instant.parse("2026-12-20T12:00:00Z")
    })

    private val n5ReadingLeft = LevelWork(JlptLevel.N5, kanji = 0, vocab = 0, grammar = 0, reading = 20)
    private val n4Untouched = LevelWork(JlptLevel.N4, kanji = 169, vocab = 640, grammar = 92, reading = 42)

    @Test
    fun readingLeftKeepsTheLevel() {
        val plan = planner.plan(LocalDate(2027, 7, 4), listOf(n5ReadingLeft, n4Untouched))
        assertEquals(JlptLevel.N5, plan.currentLevel)
        // Nothing new from N4 while N5's passages are unread.
        assertEquals(0, plan.kanjiPerDay)
        assertEquals(0, plan.vocabPerDay)
        assertEquals(0, plan.grammarPerDay)
    }

    @Test
    fun readingLeftKeepsTheLevelAtOwnPace() {
        val plan = planner.planOwnPace(listOf(n5ReadingLeft, n4Untouched), CoursePace.Steady)
        assertEquals(JlptLevel.N5, plan.currentLevel)
        assertEquals(0, plan.kanjiPerDay)
    }

    @Test
    fun allReadNextLevelStarts() {
        val plan = planner.plan(LocalDate(2027, 7, 4), listOf(n5ReadingLeft.copy(reading = 0), n4Untouched))
        assertEquals(JlptLevel.N4, plan.currentLevel)
    }

    @Test
    fun dailyMostHoldsThePaceAndSaysWhenItEnds() {
        val n4 = n4Untouched.copy(reading = 0)
        val free = planner.plan(LocalDate(2027, 2, 1), listOf(n4), reviewDays = 0)
        assertFalse(free.heldByDailyMost)
        // 169 kanji in 43 days needs 4 a day: held to 2, it takes 85 days and ends after the date.
        val held = planner.plan(LocalDate(2027, 2, 1), listOf(n4), reviewDays = 0, most = DailyMost(kanji = 2))
        assertEquals(2, held.kanjiPerDay)
        assertTrue(held.heldByDailyMost)
        assertEquals(LocalDate(2027, 3, 15), held.projectedFinish)
    }

    @Test
    fun ownPaceWithDailyMostCountsTheDays() {
        val n4 = n4Untouched.copy(reading = 0)
        val plan = planner.planOwnPace(listOf(n4), CoursePace.Steady, DailyMost(kanji = 10, words = 40))
        assertEquals(10, plan.kanjiPerDay)
        assertEquals(40, plan.vocabPerDay)
        // Grammar at the steady pace (3 a day, 31 days) takes longest.
        assertEquals(31, plan.daysLeft)
    }
}
