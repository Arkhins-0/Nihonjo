import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.listening.ListeningAsk
import com.arkhins.nihonjo.core.listening.ListeningItem
import com.arkhins.nihonjo.core.listening.ListeningLine
import com.arkhins.nihonjo.core.listening.ListeningSkill
import com.arkhins.nihonjo.core.listening.ListeningType
import com.arkhins.nihonjo.core.listening.ListeningWhy
import com.arkhins.nihonjo.core.listening.askable
import com.arkhins.nihonjo.core.listening.examples
import com.arkhins.nihonjo.core.listening.skillCounts
import com.arkhins.nihonjo.core.listening.toQuestions
import com.arkhins.nihonjo.core.listening.toSpeakText
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ListeningItemsTest {

    @Test
    fun theFirstItemOfATypeIsItsExampleAndIsNotAsked() {
        fun item(id: String, type: String, skill: String) = ListeningItem(
            id = id, type = type, skill = skill,
            lines = listOf(ListeningLine(speaker = "F", text = "ただいま。", en = "I'm home.")),
            asks = listOf(ListeningAsk(choices = listOf("おかえり。", "いってらっしゃい。", "どうぞ。"), answer = 0))
        )
        val items = listOf(
            item("r1", "reply", "set-reply"), item("r2", "reply", "set-reply"), item("r3", "reply", "keigo"),
            item("p1", "point", "later-wins"), item("p2", "point", "numbers")
        )
        assertEquals(listOf("r2", "r3", "p2"), items.askable().map { it.id })
        assertEquals(setOf(ListeningType.Reply, ListeningType.Point), items.examples().keys)
        assertEquals(
            listOf(ListeningSkill.Keigo to 1, ListeningSkill.SetReply to 1, ListeningSkill.Numbers to 1),
            items.skillCounts()
        )
    }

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
    fun aKeyPointIsHeardAsWrittenWithItsSpeakers() {
        val question = point.toQuestions().single()
        val audio = question.audio!!
        assertEquals(listOf("N", "F", "M", "N"), audio.voices)
        assertEquals("あした、サンジに駅でどう？", audio.lines[1])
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
        assertEquals("いち。お疲れ様でした。", audio.lines[1])
        // a number said by itself is read by its reading, and shown without it
        assertEquals("さん。ゴです。", audio.lines[3])
        assertEquals("5です。", stripFuriganaMarkup(reply.asks.single().choices[2]))
    }

    @Test
    fun anUtteranceIsTheSceneThenThreeLinesInThePersonsVoice() {
        val item = ListeningItem(
            id = "u", type = "utterance", skill = "who-acts",
            situation = "友[とも]だちにペンを借[か]りたいです。何[なん]と言[い]いますか。",
            situationEn = "You want to borrow a friend's pen. What do you say?",
            voice = "M",
            asks = listOf(
                ListeningAsk(
                    choices = listOf("ペンを貸[か]しましょうか。", "ペンを貸[か]してくれませんか。", "ペンをどうぞ。"),
                    choicesEn = listOf("a", "b", "c"), answer = 1,
                    why = listOf(ListeningWhy("someone-else", "a"), ListeningWhy(en = "b"), ListeningWhy("someone-else", "c"))
                )
            )
        )
        val question = item.toQuestions().single()
        val audio = question.audio!!
        assertTrue(question.choicesSpoken)
        assertEquals(listOf("N", "M", "M", "M"), audio.voices)
        assertEquals("に。ペンを貸してくれませんか。", audio.lines[2])
        assertEquals(ListeningType.Utterance.kind, question.kind)
    }

    @Test
    fun speakersTakeTurnsWithAPause() {
        val utterances = point.toQuestions().single().audio!!.toSpeakText().utterances()
        // narrator, woman, man, narrator
        assertEquals(listOf(false, true, true, true), utterances.map { it.afterPause })
        assertTrue(utterances[1].pitch > 1f && utterances[2].pitch < 1f)
        assertEquals(1f, utterances.first().pitch)
        // Each line names its speaker, so a phone with several voices can give each their own.
        assertEquals(listOf("N", "F", "M", "N"), utterances.map { it.speaker })
    }

    @Test
    fun aNumberBeforeItsCounterStillTakesOneReading() {
        assertEquals("せんえんです。", speakTextOfMarkup("1,000円[せんえん]です。").reading)
        assertEquals("1．しゅし", speakTextOfMarkup("1．趣旨[しゅし]").reading)
    }

}
