import com.arkhins.nihonjo.core.course.CourseWordView
import com.arkhins.nihonjo.core.srs.SrsCard
import com.arkhins.nihonjo.core.srs.SrsCardKey
import com.arkhins.nihonjo.core.srs.SrsPracticeType
import com.arkhins.nihonjo.core.srs.fsrs.FsrsCard
import com.arkhins.nihonjo.core.srs.fsrs.FsrsCardParams
import com.arkhins.nihonjo.core.srs.fsrs.FsrsCardStatus
import com.arkhins.nihonjo.core.srs.withoutHeld
import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

/**
 * A course word with a kanji not learned yet waits: its quiz leaves it out, so it is counted as a
 * review nowhere (the Study page showed 221 words to review over a session of 19).
 */
class HeldWordsTest {

    private val view = CourseWordView(
        courseDeckIds = setOf(1L),
        known = setOf('午', '後', '月', '日'),
        kanaTaught = emptySet(),
        kanjiRetaught = emptySet()
    )

    private val card = SrsCard(
        FsrsCard(
            status = FsrsCardStatus.Review,
            params = FsrsCardParams.Existing(difficulty = 5.0, stability = 10.0, reviewTime = Instant.fromEpochSeconds(0)),
            interval = 1.days,
            lapses = 0,
            repeats = 1
        )
    )

    private fun key(item: String, type: SrsPracticeType) = SrsCardKey(item, type.value)

    @Test
    fun aCourseWordWaitsWhileOneOfItsKanjiIsNotLearned() {
        assertTrue(view.isKanaForNow(deckId = 1, kanji = "月曜日"))
        assertFalse(view.isKanaForNow(deckId = 1, kanji = "午後"))
    }

    @Test
    fun kanaWordsAndWordsOfOtherDecksNeverWait() {
        assertFalse(view.isKanaForNow(deckId = 1, kanji = null))
        assertFalse(view.isKanaForNow(deckId = 1, kanji = "ありがとう"))
        assertFalse(view.isKanaForNow(deckId = 2, kanji = "月曜日"))
    }

    @Test
    fun aWaitingWordIsDueOnNoDay() {
        val cards = mapOf(
            key("7", SrsPracticeType.VocabFlashcard) to card,
            key("7", SrsPracticeType.VocabReadingPicker) to card,
            key("8", SrsPracticeType.VocabFlashcard) to card
        )
        assertEquals(setOf(key("8", SrsPracticeType.VocabFlashcard)), cards.withoutHeld(setOf(7L)).keys)
    }

    @Test
    fun kanjiCardsStayWhateverTheirKey() {
        val cards = mapOf(
            key("7", SrsPracticeType.LetterReading) to card,
            key("月", SrsPracticeType.LetterWriting) to card
        )
        assertEquals(cards.keys, cards.withoutHeld(setOf(7L)).keys)
    }

    @Test
    fun withNothingWaitingEveryCardStays() {
        val cards = mapOf(key("7", SrsPracticeType.VocabFlashcard) to card)
        assertEquals(cards, cards.withoutHeld(emptySet()))
    }

}
