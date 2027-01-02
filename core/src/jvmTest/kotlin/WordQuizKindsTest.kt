import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.app_data.data.FuriganaStringCompound
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.withGap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Fill the chat: the word is cut out of its sentence cleanly, or the sentence isn't used. */
class WordQuizKindsTest {

    private fun sentence(vararg parts: Pair<String, String?>) =
        FuriganaString(parts.map { FuriganaStringCompound(it.first, it.second) })

    private fun FuriganaString.plain() = compounds.joinToString("") { it.text }

    @Test
    fun theWordIsReplacedByTheGapAndTheRestKeepsItsReadings() {
        val line = sentence("毎日" to "まいにち", "、" to null, "学校" to "がっこう", "に" to null, "行" to "い", "きます。" to null)
        val gapped = line.withGap("学校")!!
        assertEquals("毎日、＿＿に行きます。", gapped.plain())
        assertEquals("まいにち", gapped.compounds.first().annotation)
        assertNull(gapped.compounds.first { it.text == "＿＿" }.annotation)
    }

    @Test
    fun aWordWithKanaAfterItsKanjiIsCutOutWhole() {
        val line = sentence("パンを" to null, "食" to "た", "べます。" to null)
        assertEquals("パンを＿＿ます。", line.withGap("食べ")!!.plain())
    }

    @Test
    fun aSentenceWithoutTheWordOrCutThroughAReadingIsNotUsed() {
        val line = sentence("今日" to "きょう", "は" to null, "休" to "やす", "みです。" to null)
        assertNull(line.withGap("学校"))
        // 日 alone would cut through 今日, which is read as one piece.
        assertNull(line.withGap("日は"))
        assertNull(line.withGap(""))
    }
}
