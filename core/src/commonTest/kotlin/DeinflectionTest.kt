import com.arkhins.nihonjo.core.reader.Deinflection
import kotlin.test.Test
import kotlin.test.assertTrue

class DeinflectionTest {

    private fun assertFrom(conjugated: String, dictionary: String) {
        val candidates = Deinflection.candidates(conjugated)
        assertTrue(dictionary in candidates, "$conjugated should come from $dictionary, got $candidates")
    }

    @Test
    fun verbsGoBackToTheirDictionaryForm() {
        assertFrom("食べました", "食べる")
        assertFrom("食べて", "食べる")
        assertFrom("書いて", "書く")
        assertFrom("書きません", "書く")
        assertFrom("飲んだ", "飲む")
        assertFrom("行った", "行く")
        assertFrom("話さない", "話す")
        assertFrom("待っている", "待つ")
        assertFrom("書かせられた", "書く")
    }

    @Test
    fun irregularVerbsAndAdjectives() {
        assertFrom("します", "する")
        assertFrom("来ない", "来る")
        assertFrom("きました", "くる")
        assertFrom("高かった", "高い")
        assertFrom("寒くない", "寒い")
    }

    @Test
    fun theWordItselfComesFirst() {
        assertTrue(Deinflection.candidates("日本").first() == "日本")
    }
}
