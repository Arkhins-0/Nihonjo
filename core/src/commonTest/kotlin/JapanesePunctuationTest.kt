import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.app_data.data.FuriganaStringCompound
import com.arkhins.nihonjo.core.app_data.data.withJapanesePunctuation
import kotlin.test.Test
import kotlin.test.assertEquals

class JapanesePunctuationTest {

    @Test
    fun asciiMarksInJapaneseBecomeJapanese() {
        assertEquals(
            "私の息子二人のうち、一人は教師で、もう一人は医者です。",
            "私の息子二人のうち, 一人は教師で, もう一人は医者です.".withJapanesePunctuation()
        )
        assertEquals("本当？　うん！".replace("　", ""), "本当? うん!".withJapanesePunctuation())
    }

    @Test
    fun numbersAndLatinTextStayAsTheyAre() {
        assertEquals("1,000円です。", "1,000円です.".withJapanesePunctuation())
        assertEquals("1.5倍", "1.5倍".withJapanesePunctuation())
        assertEquals("Mr. 田中", "Mr. 田中".withJapanesePunctuation())
        assertEquals("今日は晴れ。", "今日は晴れ。".withJapanesePunctuation())
    }

    @Test
    fun straightQuotesAroundSpeechBecomeKagikakko() {
        val typed = FuriganaString(listOf(
            FuriganaStringCompound(" \""), FuriganaStringCompound("今日", "きょう"), FuriganaStringCompound("だ"),
            FuriganaStringCompound(". "), FuriganaStringCompound("\"  \""), FuriganaStringCompound("いいです"),
            FuriganaStringCompound("\" ")
        ))
        val fixed = typed.withJapanesePunctuation()
        assertEquals("「今日だ。」「いいです」", fixed.compounds.joinToString("") { it.text })
        assertEquals("きょう", fixed.compounds.first { it.text == "今日" }.annotation)
    }
}
