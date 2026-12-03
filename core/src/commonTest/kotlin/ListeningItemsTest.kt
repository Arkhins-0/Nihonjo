import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.listening.ListeningAsk
import com.arkhins.nihonjo.core.listening.ListeningItem
import com.arkhins.nihonjo.core.listening.ListeningLine
import com.arkhins.nihonjo.core.listening.ListeningWhy
import com.arkhins.nihonjo.core.listening.toQuestions
import com.arkhins.nihonjo.core.listening.toSpeakText
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ListeningItemsTest {

    private val point = ListeningItem(
        id = "l5-point-001", type = "point", skill = "later-wins",
        situation = "二人[ふたり]は何時[なんじ]に会[あ]いますか。", situationEn = "What time will they meet?",
        lines = listOf(
            ListeningLine("F", "あした、3時[さんじ]に駅[えき]でどう？", "How about 3 at the station tomorrow?"),
            ListeningLine("M", "4時[よじ]でもいい？", "Is 4 all right?")
        ),
        asks = listOf(
            ListeningAsk(
                question = "二人[ふたり]は何時[なんじ]に会[あ]いますか。", en = "What time will they meet?",
                choices = listOf("3時[さんじ]", "4時[よじ]", "5時[ごじ]", "6時[ろくじ]"),
                choicesEn = listOf("3", "4", "5", "6"), answer = 1,
                why = listOf(ListeningWhy("turned-down", "a"), ListeningWhy(en = "b"), ListeningWhy("not-said", "c"), ListeningWhy("not-said", "d"))
            )
        )
    )

    private val reply = ListeningItem(
        id = "l5-reply-001", type = "reply", skill = "set-reply",
        lines = listOf(ListeningLine("M", "お先[さき]に失礼[しつれい]します。", "I'll be leaving first.")),
        asks = listOf(
            ListeningAsk(
                choices = listOf("お疲[つか]れ様[さま]でした。", "いってきます。", "5[ご]です。"),
                choicesEn = listOf("a", "b", "c"), answer = 0,
                why = listOf(ListeningWhy(en = "a"), ListeningWhy("other-question", "b"), ListeningWhy("other-question", "c"))
            )
        )
    )

    @Test
    fun aKeyPointIsHeardInKanaWithItsSpeakers() {
        val question = point.toQuestions().single()
        val audio = question.audio!!
        assertEquals(listOf("N", "F", "M", "N"), audio.voices)
        assertEquals("あした、さんじにえきでどう？", audio.lines[1])
        assertEquals("", question.prompt)
        assertFalse(question.choicesSpoken)
        assertEquals(1, question.answer)
        assertEquals(4, question.reasons.size)
        assertEquals(audio.script.split("\n").size, audio.translation!!.split("\n").size)
        assertTrue(audio.script.contains("女：あした"))
    }

    @Test
    fun aReplysChoicesAreHeardInTheOtherVoice() {
        val question = reply.toQuestions().single()
        val audio = question.audio!!
        assertTrue(question.choicesSpoken)
        assertEquals(listOf("M", "F", "F", "F"), audio.voices)
        assertEquals("いち。おつかれさまでした。", audio.lines[1])
        // a number said by itself is read by its reading, and shown without it
        assertEquals("さん。ごです。", audio.lines[3])
        assertEquals("5です。", stripFuriganaMarkup(reply.asks.single().choices[2]))
    }

    @Test
    fun speakersTakeTurnsWithAPause() {
        val utterances = point.toQuestions().single().audio!!.toSpeakText().utterances()
        // narrator, woman, man, narrator
        assertEquals(listOf(false, true, true, true), utterances.map { it.afterPause })
        assertTrue(utterances[1].pitch > 1f && utterances[2].pitch < 1f)
        assertEquals(1f, utterances.first().pitch)
    }

    @Test
    fun aNumberBeforeItsCounterStillTakesOneReading() {
        assertEquals("せんえんです。", speakTextOfMarkup("1,000円[せんえん]です。").kana)
        assertEquals("1．しゅし", speakTextOfMarkup("1．趣旨[しゅし]").kana)
    }

}
