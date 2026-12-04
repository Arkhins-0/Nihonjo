import com.arkhins.nihonjo.core.japanese.Romaji
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RomajiTest {

    @Test
    fun plainWords() {
        assertEquals("たべる", Romaji.toHiragana("taberu"))
        assertEquals("わたし", Romaji.toHiragana("watashi"))
        assertEquals("せんせい", Romaji.toHiragana("sensei"))
        assertEquals("を", Romaji.toHiragana("wo"))
    }

    @Test
    fun keyboardSpellings() {
        assertEquals("しんぶん", Romaji.toHiragana("sinbun"))
        assertEquals("つくえ", Romaji.toHiragana("tukue"))
        assertEquals("ふじ", Romaji.toHiragana("huzi"))
        assertEquals("ち", Romaji.toHiragana("ti"))
    }

    @Test
    fun contractedSounds() {
        assertEquals("じしょ", Romaji.toHiragana("jisho"))
        assertEquals("じしょ", Romaji.toHiragana("zisyo"))
        assertEquals("じゃ", Romaji.toHiragana("ja"))
        assertEquals("じゃ", Romaji.toHiragana("jya"))
        assertEquals("じゃ", Romaji.toHiragana("zya"))
        assertEquals("べんきょう", Romaji.toHiragana("benkyou"))
    }

    @Test
    fun syllabicN() {
        assertEquals("しんぶん", Romaji.toHiragana("shinbun"))
        assertEquals("こんにちわ", Romaji.toHiragana("konnichiwa"))
        assertEquals("かんい", Romaji.toHiragana("kan'i"))
        assertEquals("かに", Romaji.toHiragana("kani"))
        assertEquals("みんな", Romaji.toHiragana("minna"))
    }

    @Test
    fun doubledConsonants() {
        assertEquals("きって", Romaji.toHiragana("kitte"))
        assertEquals("ちょっと", Romaji.toHiragana("chotto"))
        assertEquals("まっちゃ", Romaji.toHiragana("matcha"))
    }

    @Test
    fun longVowelsAsTyped() {
        assertEquals("とうきょう", Romaji.toHiragana("toukyou"))
        assertEquals("こおひい", Romaji.toHiragana("koohii"))
        assertEquals("こーひー", Romaji.toHiragana("ko-hi-"))
    }

    @Test
    fun englishIsNotRomaji() {
        assertNull(Romaji.toHiragana("eat"))
        assertNull(Romaji.toHiragana("train"))
        assertNull(Romaji.toHiragana("to eat"))
    }

    @Test
    fun katakanaForm() {
        assertEquals("タベル", Romaji.toKatakana("たべる"))
        assertEquals("コーヒー", Romaji.toKatakana("こーひー"))
    }

    @Test
    fun latinInput() {
        assertTrue(Romaji.isLatin("to eat"))
        assertTrue(Romaji.isLatin("Taberu"))
        assertFalse(Romaji.isLatin("食べる"))
        assertFalse(Romaji.isLatin(" "))
    }

    @Test
    fun loanwordsGetTheLongVowelMark() {
        assertEquals("コーヒー", Romaji.toKatakana(Romaji.toHiragana("koohii")!!))
        assertEquals("コンピューター", Romaji.toKatakana(Romaji.toHiragana("konpyuutaa")!!))
        assertEquals("ノート", Romaji.toKatakana(Romaji.toHiragana("nooto")!!))
    }

    @Test
    fun hepburnMBeforeBPM() {
        assertEquals("しんぶん", Romaji.toHiragana("shimbun"))
        assertEquals("てんぷら", Romaji.toHiragana("tempura"))
        assertEquals("せんぱい", Romaji.toHiragana("sempai"))
    }

    @Test
    fun curlyApostropheIsAnApostrophe() {
        assertEquals("かんい", Romaji.toHiragana("kan’i"))
        assertEquals(true, Romaji.isLatin("don’t"))
    }
}
