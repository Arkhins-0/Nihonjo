import com.arkhins.nihonjo.core.app_data.data.CharacterRadical
import com.arkhins.nihonjo.core.app_data.data.KanjiPart
import com.arkhins.nihonjo.core.app_data.data.kanjiParts
import kotlin.test.Test
import kotlin.test.assertEquals

/** "Made of" names the kanji's own parts with the strokes each takes, as the stroke data stores them. */
class KanjiPartsTest {

    private fun rows(kanji: String, vararg parts: Triple<String, Int, Int>) =
        parts.map { (radical, start, count) -> CharacterRadical(kanji, radical, start, count) }

    @Test
    fun aSplitPartIsJoinedAndAPartInsideAnotherIsLeftOut() {
        val four = rows("四", Triple("囗", 0, 2), Triple("丿", 2, 1), Triple("儿", 2, 2), Triple("囗", 4, 1))
        assertEquals(listOf("囗" to 3, "儿" to 2), four.kanjiParts("四").map { it.radical to it.strokes })
        // The box is strokes 1, 2 and 5, so its strokes light up apart.
        assertEquals(KanjiPart("囗", setOf(0, 1, 4)), four.kanjiParts("四").first())
    }

    @Test
    fun theSamePartInsideTwoOthersIsNotAddedUp() {
        val word = rows(
            "語",
            Triple("言", 0, 7), Triple("口", 4, 3), Triple("二", 7, 1), Triple("五", 7, 4),
            Triple("吾", 7, 7), Triple("二", 10, 1), Triple("口", 11, 3)
        )
        assertEquals(listOf("言" to 7, "吾" to 7), word.kanjiParts("語").map { it.radical to it.strokes })
    }
}
