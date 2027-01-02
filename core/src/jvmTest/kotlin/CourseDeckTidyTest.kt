import com.arkhins.nihonjo.core.course.DeckWord
import com.arkhins.nihonjo.core.course.supersededCards
import kotlin.test.Test
import kotlin.test.assertEquals

/** A course deck drops a card the corrected list no longer has, only where the right one is there too. */
class CourseDeckTidyTest {

    private val button = 1123880L
    private val peony = 1182880L

    @Test
    fun theWrongTwinOfAListedWordIsTakenOut() {
        val deck = listOf(
            DeckWord(46, null, "ボタン", peony),
            DeckWord(583, null, "ボタン", button),
            DeckWord(47, null, "ホテル", 1122650)
        )
        assertEquals(listOf(46L), supersededCards(deck, listed = setOf(button, 1122650)))
    }

    @Test
    fun aCardWithNoListedTwinStays() {
        // The learner's own addition, a word with no dictionary entry, and a wrong card with no right twin.
        val deck = listOf(
            DeckWord(1, "牡丹", "ぼたん", peony),
            DeckWord(2, null, "ボタン", null),
            DeckWord(3, null, "ホテル", 1122650)
        )
        assertEquals(emptyList(), supersededCards(deck, listed = setOf(1122650)))
    }

    @Test
    fun nothingIsTakenOutWhenTheListCouldNotBeRead() {
        val deck = listOf(DeckWord(46, null, "ボタン", peony), DeckWord(583, null, "ボタン", button))
        assertEquals(emptyList(), supersededCards(deck, listed = emptySet()))
    }
}
