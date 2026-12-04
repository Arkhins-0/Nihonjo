import kotlinx.datetime.Instant
import com.arkhins.nihonjo.core.srs.DefaultSrsScheduler
import com.arkhins.nihonjo.core.srs.fsrs.DefaultFsrsScheduler
import com.arkhins.nihonjo.core.srs.fsrs.Fsrs5
import com.arkhins.nihonjo.core.srs.reviewsInFirstDays
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SrsFirstWeekTest {

    private val scheduler = DefaultSrsScheduler(DefaultFsrsScheduler(Fsrs5()))
    private val start = Instant.parse("2026-12-03T09:00:00Z")

    @Test
    fun aNewCardComesBackOnceOrTwiceInItsFirstWeek() {
        val reviews = scheduler.reviewsInFirstDays(start)
        assertTrue(reviews in 1..2, "reviews in the first week: $reviews")
    }

    @Test
    fun theFirstDayOnlyHasLearningSteps() {
        assertEquals(0, scheduler.reviewsInFirstDays(start, days = 1))
    }

    @Test
    fun aLongerWindowNeverHasFewerReviews() {
        assertTrue(scheduler.reviewsInFirstDays(start, days = 30) >= scheduler.reviewsInFirstDays(start, days = 7))
    }

}
