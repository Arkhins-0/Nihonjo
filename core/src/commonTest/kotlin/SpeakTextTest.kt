import com.arkhins.nihonjo.core.course.GrammarQuizItem
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import com.arkhins.nihonjo.core.speech.speakTextOfWord
import kotlin.test.Test
import kotlin.test.assertEquals

class SpeakTextTest {

    @Test
    fun markupIsSaidByItsReadings() {
        val text = speakTextOfMarkup("私[わたし]は学生[がくせい]です。")
        assertEquals("わたしわがくせいです。", text.kana)
        assertEquals("私は学生です。", text.display)
    }

    @Test
    fun particlesAreGivenAsTheySound() {
        fun said(markup: String) = speakTextOfMarkup(markup).kana
        assertEquals("わたしわたなかです。", said("わたしは田中[たなか]です。"))
        assertEquals("これわほんです。", said("これは本[ほん]です。"))
        assertEquals("テレビわたかいです。", said("テレビは高[たか]いです。"))
        assertEquals("がっこうでわ、にほんごをはなします。", said("学校[がっこう]では、日本語[にほんご]を話[はな]します。"))
        assertEquals("がっこうえいきます。", said("学校[がっこう]へ行[い]きます。"))
        assertEquals("にほんえのたび", said("日本[にほん]への旅[たび]"))
        assertEquals("はい、ごはんをたべます。", said("はい、ご飯[はん]を食[た]べます。"))
        assertEquals("こんにちは。", said("こんにちは。"))
        assertEquals("はなしました。", said("話[はな]しました。"))
    }

    @Test
    fun digitsWithCountersUseTheirReading() {
        assertEquals("じゅうよっかにあいます。", speakTextOfMarkup("14日[じゅうよっか]に会[あ]います。").kana)
    }

    @Test
    fun aWordIsSaidInKana() {
        val word = speakTextOfWord(kana = "きょう", written = "今日")
        // Said in katakana so the voice reads it sound by sound; shown as written.
        assertEquals("キョウ", word.kana)
        assertEquals("今日", word.display)
        assertEquals("ムイカ", speakTextOfWord("むいか", "六日").kana)
        assertEquals("ねこ", speakTextOfWord("ねこ").display)
    }

    @Test
    fun aPassageIsSaidSentenceBySentence() {
        val passage = speakTextOfMarkup("今日[きょう]は雨[あめ]です。\n出[で]かけますか？ いいえ")
        assertEquals(listOf("きょうわあめです。", "でかけますか？", "いいえ"), passage.sentences())
    }

    @Test
    fun aQuizSentenceIsCompletedWithItsAnswer() {
        val cloze = GrammarQuizItem(type = "cloze", sentence = "私[わたし]＿＿アンナです。", choices = listOf("を", "は", "に"), answer = 1)
        assertEquals("私[わたし]はアンナです。", cloze.completeSentence())

        val order = GrammarQuizItem(type = "order", prefix = "これは", parts = listOf("私[わたし]", "の", "本[ほん]"), suffix = "です。")
        assertEquals("これは私[わたし]の本[ほん]です。", order.completeSentence())
    }

}
