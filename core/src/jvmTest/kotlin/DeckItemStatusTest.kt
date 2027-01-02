import com.arkhins.nihonjo.core.srs.SrsItemStatus
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.deckItemStatus
import kotlin.test.Test
import kotlin.test.assertEquals

/** A deck shows one status for a card, the same on its Learn tab, its Review tab and in its list. */
class DeckItemStatusTest {

    private val new = SrsItemStatus.New
    private val done = SrsItemStatus.Done
    private val review = SrsItemStatus.Review

    @Test
    fun neverLearnedIsNew() {
        assertEquals(new, deckItemStatus(learn = new, review = new, firstReviewWaits = false))
    }

    @Test
    fun learnedWithNoReviewOpenIsDone() {
        assertEquals(done, deckItemStatus(learn = done, review = new, firstReviewWaits = false))
    }

    @Test
    fun learnedWithItsFirstReviewWaitingIsToReview() {
        assertEquals(review, deckItemStatus(learn = done, review = new, firstReviewWaits = true))
    }

    @Test
    fun aReviewCardDecidesOnceItExists() {
        assertEquals(review, deckItemStatus(learn = done, review = review, firstReviewWaits = false))
        assertEquals(done, deckItemStatus(learn = review, review = done, firstReviewWaits = true))
    }
}
