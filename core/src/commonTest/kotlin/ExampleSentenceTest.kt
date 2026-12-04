import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.app_data.data.FuriganaStringCompound
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.usesWord
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExampleSentenceTest {

    private fun sentence(vararg parts: Pair<String, String?>) =
        FuriganaString(parts.map { (text, reading) -> FuriganaStringCompound(text, reading) })

    @Test
    fun aWordInsideALongerWordIsNotThatWord() {
        // 大人だけこの映画が見られる: the 人 is part of 大人 (おとな), not the word 人 (ひと).
        val adults = sentence("大人" to "おとな", "だけこの" to null, "映画" to "えいが", "が" to null, "見" to "み", "られる。" to null)
        assertFalse(adults.usesWord("人", "ひと"))
        assertTrue(adults.usesWord("大人", "おとな"))
    }

    @Test
    fun aWordIsFoundWithItsReadingAndOkurigana() {
        val eats = sentence("あの" to null, "人" to "ひと", "は" to null, "パンを" to null, "食" to "た", "べる。" to null)
        assertTrue(eats.usesWord("人", "ひと"))
        assertTrue(eats.usesWord("食べる", "たべる"))
        // the same kanji read another way is another word
        assertFalse(eats.usesWord("人", "じん"))
    }
}
