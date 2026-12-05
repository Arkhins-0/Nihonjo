package com.arkhins.nihonjo.core.listening

import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.exam.ExamQuestion
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.core.exam.ListeningAudio
import com.arkhins.nihonjo.core.exam.QuestionKind
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup

// The JLPT-style listening items bundled with the app (files/course/listening_n5.json …):
// conversations and talks written like the real 聴解 paper, with a reason for every choice.

@Serializable
data class ListeningItemsFile(
    val level: String = "",
    val items: List<ListeningItem> = emptyList()
)

/**
 * One recording: a [situation] read by the narrator (empty for a quick reply), the [lines] of
 * its speakers, and one question, or two for the talks that end the N2 and N1 papers.
 */
@Serializable
data class ListeningItem(
    val id: String,
    val type: String,
    val skill: String = "",
    val situation: String = "",
    val situationEn: String = "",
    val lines: List<ListeningLine> = emptyList(),
    val asks: List<ListeningAsk> = emptyList(),
    /** Who says the heard choices of an utterance item (M or F): the person the scene is about. */
    val voice: String = ""
)

/** [speaker] is M, F, M2 or F2. */
@Serializable
data class ListeningLine(
    val speaker: String,
    val text: String,
    val en: String = ""
)

/** A question on a recording. [show] marks choices that are printed even where the type's are heard. */
@Serializable
data class ListeningAsk(
    val question: String = "",
    val en: String = "",
    val choices: List<String> = emptyList(),
    val choicesEn: List<String> = emptyList(),
    val answer: Int = 0,
    val why: List<ListeningWhy> = emptyList(),
    val show: Boolean = false
)

/** Why a choice is right, or the [trap] that makes a wrong one tempting. */
@Serializable
data class ListeningWhy(
    val trap: String? = null,
    val en: String = ""
)

/** The question types of the 聴解 paper that need no picture, in the paper's order. */
enum class ListeningType(
    val key: String,
    val kind: QuestionKind,
    /** Whether the choices are heard and not printed, as in the real test. */
    val choicesHeard: Boolean,
    /** The type's name, in English and as the paper prints it. */
    val title: String,
    /** How one question of this type goes in the test, step by step. */
    val steps: List<String>,
    /** What to do while listening. */
    val tip: String
) {
    Task(
        "task", QuestionKind.ListenTask, choicesHeard = false,
        title = "Task  課題理解",
        steps = listOf(
            "You hear the situation and the question.",
            "The choices are printed: read them before the talk starts.",
            "The conversation plays once.",
            "The question is said again. Pick what the person does."
        ),
        tip = "Every choice is mentioned in the talk. Cross off what is turned down, already done or left for later."
    ),
    Point(
        "point", QuestionKind.ListenPoint, choicesHeard = false,
        title = "Key point  ポイント理解",
        steps = listOf(
            "You hear the situation and the question.",
            "You get a moment to read the printed choices.",
            "The conversation plays once.",
            "The question is said again. Pick the one detail it asks for."
        ),
        tip = "Hold on to the question word: why, when, what. The talk mentions the other choices too."
    ),
    Gist(
        "gist", QuestionKind.ListenGist, choicesHeard = true,
        title = "Gist  概要理解",
        steps = listOf(
            "You hear only the scene. There is no question yet, and nothing is printed.",
            "The talk plays once.",
            "Then you hear the question and four choices, once each."
        ),
        tip = "Listen for the whole point, not for details. でも, 実は and つまり mark where the speaker's own view comes."
    ),
    Utterance(
        "utterance", QuestionKind.ListenUtterance, choicesHeard = true,
        title = "Utterance  発話表現",
        steps = listOf(
            "You hear the scene: where you are and what you want. On the test a picture shows it, with an arrow at one person.",
            "You hear 何と言いますか, then three things that person could say, once each. Nothing is printed.",
            "Pick what the person with the arrow says."
        ),
        tip = "Who speaks, and to whom? Asking a favour (〜てください) and offering one (〜ましょうか) are easy to mix up."
    ),
    Reply(
        "reply", QuestionKind.ListenReply, choicesHeard = true,
        title = "Quick reply  即時応答",
        steps = listOf(
            "You hear one short line.",
            "You hear three replies, once each. Nothing is printed.",
            "Pick the reply that fits, and move on."
        ),
        tip = "Judge each reply as you hear it: yes, no or maybe. There is no time to go back."
    ),
    Integrated(
        "integrated", QuestionKind.ListenIntegrated, choicesHeard = true,
        title = "Integrated  統合理解",
        steps = listOf(
            "You hear a long talk: three people deciding something, or a talk and then two people discussing it.",
            "For the first kind nothing is printed. For the second, the choices are.",
            "Then you hear the question, or two questions."
        ),
        tip = "Note each option and what each person says about it. Taking notes is allowed in the real test."
    );

    companion object {
        fun of(key: String): ListeningType? = entries.find { it.key == key }
        fun of(kind: QuestionKind): ListeningType? = entries.find { it.kind == kind }

        /**
         * How many of each type a mock exam asks, by level: the real paper's proportions at about
         * a third of its length. The picture questions of N5 to N3 (task, utterance) are asked with
         * written choices or a described scene.
         */
        fun mockShape(level: JlptLevel): List<Pair<ListeningType, Int>> = when (level) {
            JlptLevel.N5 -> listOf(Task to 2, Point to 2, Utterance to 2, Reply to 2)
            JlptLevel.N4 -> listOf(Task to 3, Point to 2, Utterance to 2, Reply to 3)
            JlptLevel.N3 -> listOf(Task to 2, Point to 2, Gist to 1, Utterance to 1, Reply to 3)
            JlptLevel.N2, JlptLevel.N1 -> listOf(Task to 2, Point to 2, Gist to 2, Reply to 4, Integrated to 1)
        }

        /** The real paper's items per type, for exam day. */
        fun fullShape(level: JlptLevel): List<Pair<ListeningType, Int>> = when (level) {
            JlptLevel.N5 -> listOf(Task to 7, Point to 6, Utterance to 5, Reply to 6)
            JlptLevel.N4 -> listOf(Task to 8, Point to 7, Utterance to 5, Reply to 8)
            JlptLevel.N3 -> listOf(Task to 6, Point to 6, Gist to 3, Utterance to 4, Reply to 9)
            JlptLevel.N2 -> listOf(Task to 5, Point to 6, Gist to 5, Reply to 12, Integrated to 3)
            JlptLevel.N1 -> listOf(Task to 5, Point to 6, Gist to 5, Reply to 11, Integrated to 3)
        }
    }
}

/** What an item trains: the one thing its answer turns on. */
enum class ListeningSkill(val key: String, val glyph: String, val title: String, val detail: String) {
    FirstAction("first-action", "先", "What comes first", "Several things get done. Pick the one that is done first."),
    Conditions("conditions", "条", "It depends", "The person's conditions decide: the day, the price, who is coming."),
    ListenToEnd("listen-to-end", "後", "Listen to the end", "The plan changes in the last lines. Don't answer early."),
    LaterWins("later-wins", "変", "The later one wins", "A first idea is turned down or changed. What is said last counts."),
    Paraphrase("paraphrase", "換", "Said in other words", "The right choice uses different words from the ones you hear."),
    OneOfMany("one-of-many", "選", "One of many", "Several reasons or things are mentioned. Only one answers the question."),
    PositiveNegative("positive-negative", "良", "Good or bad?", "Good and bad points are mixed. Pick the one the question asks about."),
    Topic("topic", "題", "What it is about", "Name the subject of the whole talk, not one detail of it."),
    Intent("intent", "意", "What the speaker wants to say", "The one message the speaker most wants to get across."),
    Structure("structure", "構", "How the talk turns", "A common view, then ところが or でも: the speaker's own view comes after the turn."),
    WhoActs("who-acts", "誰", "Who does it", "あげる, くれる, もらう and 〜てもらう: who does it, and for whom."),
    HappenedOrNot("happened-or-not", "済", "Did it happen?", "〜ところだった, 〜ばよかった, 〜はずだった: it did not happen."),
    Keigo("keigo", "敬", "Polite speech", "Respectful and humble forms: who is spoken about, and how to answer."),
    SetReply("set-reply", "決", "Set replies", "Lines with a fixed answer: お先に失礼します, お疲れ様でした."),
    Indirect("indirect", "遠", "Indirect answers", "A reply that never says yes or no, but means it."),
    Intonation("intonation", "調", "Tone of voice", "The same words as a question, a doubt or praise: the voice decides."),
    TwoSpeakers("two-speakers", "論", "Several opinions", "Three people weigh the choices. Keep track of who wants what."),
    TwoTalks("two-talks", "二", "A talk, then a conversation", "Note the options in the talk, then hear which one each person picks."),
    Numbers("numbers", "数", "Numbers and times", "Prices, times and dates, sometimes to be worked out."),
    CasualSpeech("casual-speech", "略", "Casual speech", "Shortened spoken forms: 〜ちゃう, 〜とく, 〜なきゃ."),
    LongShort("long-short", "長", "Long and short sounds", "A long vowel, a small っ or an ん changes the word.");

    companion object {
        fun of(key: String?): ListeningSkill? = entries.find { it.key == key }
    }
}

/** The items that are asked: the first written for each type is kept back as that type's worked example. */
fun List<ListeningItem>.askable(): List<ListeningItem> {
    val examples = distinctBy { it.type }.map { it.id }.toSet()
    return filterNot { it.id in examples }
}

/** One worked example for each question type the level has: the first item written for it. */
fun List<ListeningItem>.examples(): Map<ListeningType, List<ExamQuestion>> =
    distinctBy { it.type }.mapNotNull { item ->
        val type = ListeningType.of(item.type) ?: return@mapNotNull null
        val questions = item.toQuestions().mapIndexed { index, question -> question.copy(id = "example$index") }
        if (questions.isEmpty()) null else type to questions
    }.toMap()

/** The skills the askable items train and how many items each has, in the order of [ListeningSkill]. */
fun List<ListeningItem>.skillCounts(): List<Pair<ListeningSkill, Int>> =
    askable().groupingBy { it.skill }.eachCount()
        .mapNotNull { (key, count) -> ListeningSkill.of(key)?.let { it to count } }
        .sortedBy { it.first.ordinal }

private const val Narrator = "N"
private val ChoiceNumbers = listOf("いち", "に", "さん", "よん")

private fun speakerLabel(voice: String): String = when (voice) {
    "M" -> "男："
    "F" -> "女："
    "M2" -> "男2："
    "F2" -> "女2："
    else -> ""
}

private fun speakerLabelEn(voice: String): String = when (voice) {
    "M" -> "Man: "
    "F" -> "Woman: "
    "M2" -> "Man 2: "
    "F2" -> "Woman 2: "
    else -> ""
}

/** Kana for the voice: a line break inside a line would be taken for the next speaker. */
private fun said(markup: String): String = speakTextOfMarkup(markup).kana.replace("\n", " ")

/**
 * The item as questions to ask. Everything heard in the test is in the recording, in the test's
 * order: the situation, the conversation, the question, and the choices where they are spoken.
 * Nothing but written choices is shown before the answer. An item with two questions gives two
 * questions on one recording.
 */
fun ListeningItem.toQuestions(): List<ExamQuestion> {
    val type = ListeningType.of(type) ?: return emptyList()
    // An utterance item has no conversation: the scene, then what the person could say.
    if ((lines.isEmpty() && type != ListeningType.Utterance) || asks.isEmpty()) return emptyList()

    // voice, Japanese, English
    val spoken = mutableListOf<Triple<String, String, String>>()
    if (situation.isNotBlank()) spoken += Triple(Narrator, situation, situationEn)
    lines.forEach { spoken += Triple(it.speaker, it.text, it.en) }
    // Said after the talk: again for a task or a key point, for the first time for a gist.
    asks.forEach { ask -> if (ask.question.isNotBlank()) spoken += Triple(Narrator, ask.question, ask.en) }

    val voices = spoken.map { it.first }.toMutableList()
    val kana = spoken.map { said(it.second) }.toMutableList()

    val heard = type.choicesHeard && asks.size == 1 && !asks.first().show
    if (heard) {
        // A reply is given by the other person, an utterance by the person in the scene; other
        // choices are read by the narrator.
        val voice = when {
            type == ListeningType.Utterance -> voice.ifBlank { "F" }
            type != ListeningType.Reply -> Narrator
            lines.first().speaker.startsWith("M") -> "F"
            else -> "M"
        }
        asks.first().choices.forEachIndexed { index, choice ->
            voices += voice
            kana += "${ChoiceNumbers.getOrElse(index) { "" }}。${said(choice)}"
        }
    }

    val audio = ListeningAudio(
        lines = kana,
        script = spoken.joinToString("\n") { (voice, japanese, _) -> speakerLabel(voice) + japanese },
        translation = spoken.joinToString("\n") { (voice, _, english) -> speakerLabelEn(voice) + english },
        voices = voices,
        summary = situation.ifBlank { lines.firstOrNull()?.text.orEmpty() }
    )

    return asks.mapIndexed { index, ask ->
        ExamQuestion(
            id = "",
            section = ExamSection.Listening,
            kind = type.kind,
            // Two questions on one recording say which one this is; otherwise nothing is shown.
            prompt = if (asks.size > 1) "質問[しつもん]${index + 1}" else "",
            choices = ask.choices,
            answer = ask.answer,
            audio = audio,
            choicesSpoken = heard,
            choicesEn = ask.choicesEn,
            reasons = ask.why.map { it.en },
            skill = skill
        )
    }
}
