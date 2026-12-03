import com.arkhins.nihonjo.core.course.GrammarQuizItem
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import com.arkhins.nihonjo.core.speech.speakTextOfWord
import kotlin.test.Test
import kotlin.test.assertEquals

class SpeakTextTest {

    @Test
    fun markupIsSaidByItsReadings() {
        val text = speakTextOfMarkup("私[わたし]は学生[がくせい]です。")
        assertEquals("わたしはがくせいです。", text.kana)
        assertEquals("私は学生です。", text.display)
    }

    @Test
    fun digitsWithCountersUseTheirReading() {
        assertEquals("じゅうよっかにあいます。", speakTextOfMarkup("14日[じゅうよっか]に会[あ]います。").kana)
    }

    @Test
    fun aWordIsSaidInKana() {
        val word = speakTextOfWord(kana = "きょう", written = "今日")
        assertEquals("きょう", word.kana)
        assertEquals("今日", word.display)
        assertEquals("ねこ", speakTextOfWord("ねこ").display)
    }

    @Test
    fun aPassageIsSaidSentenceBySentence() {
        val passage = speakTextOfMarkup("今日[きょう]は雨[あめ]です。\n出[で]かけますか？ いいえ")
        assertEquals(listOf("きょうはあめです。", "でかけますか？", "いいえ"), passage.sentences())
    }

    @Test
    fun aQuizSentenceIsCompletedWithItsAnswer() {
        val cloze = GrammarQuizItem(type = "cloze", sentence = "私[わたし]＿＿アンナです。", choices = listOf("を", "は", "に"), answer = 1)
        assertEquals("私[わたし]はアンナです。", cloze.completeSentence())

        val order = GrammarQuizItem(type = "order", prefix = "これは", parts = listOf("私[わたし]", "の", "本[ほん]"), suffix = "です。")
        assertEquals("これは私[わたし]の本[ほん]です。", order.completeSentence())
    }

}
