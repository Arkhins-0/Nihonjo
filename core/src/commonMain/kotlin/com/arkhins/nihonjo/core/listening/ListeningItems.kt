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
    val voice: String = "",
    /** An utterance item's picture: the scene, with an arrow at the person who speaks. */
    val scene: ListeningPicture? = null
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
    val show: Boolean = false,
    /** A task asked with pictures: one picture per choice, in the order of [choices]. */
    val pictures: List<ListeningPicture> = emptyList()
)

/** Why a choice is right, or the [trap] that makes a wrong one tempting. */
@Serializable
data class ListeningWhy(
    val trap: String? = null,
    val en: String = ""
)

/**
 * The question types of the 聴解 paper, in the paper's order. A task or an utterance item may come
 * with pictures ([ListeningAsk.pictures], [ListeningItem.scene]), as on the N5 to N3 papers.
 */
enum class ListeningType(
    val key: String,
    val kind: QuestionKind,
    /** Whether the choices are heard and not printed, as in the real test. */
    val choicesHeard: Boolean
) {
    Task("task", QuestionKind.ListenTask, choicesHeard = false),
    Point("point", QuestionKind.ListenPoint, choicesHeard = false),
    Gist("gist", QuestionKind.ListenGist, choicesHeard = true),
    Utterance("utterance", QuestionKind.ListenUtterance, choicesHeard = true),
    Reply("reply", QuestionKind.ListenReply, choicesHeard = true),
    Integrated("integrated", QuestionKind.ListenIntegrated, choicesHeard = true);

    private val guide: ListeningGuideFile.Type? get() = ListeningGuide.file.types.find { it.key == key }

    /** The type's name, in English and as the paper prints it (files/course/listening_guide.json). */
    val title: String get() = guide?.title ?: key

    /** How one question of this type goes in the test, step by step. */
    val steps: List<String> get() = guide?.steps.orEmpty()

    /** What to do while listening. */
    val tip: String get() = guide?.tip.orEmpty()

    companion object {
        fun of(key: String): ListeningType? = entries.find { it.key == key }
        fun of(kind: QuestionKind): ListeningType? = entries.find { it.kind == kind }

        /**
         * How many of each type a mock exam asks, by level: the real paper's proportions at about
         * a third of its length. At N5 and N4 the tasks, and at N5 to N3 the utterances, are asked
         * with pictures where the level has them ([prefersPictures]).
         */
        fun mockShape(level: JlptLevel): List<Pair<ListeningType, Int>> = when (level) {
            JlptLevel.N5 -> listOf(Task to 3, Point to 2, Utterance to 2, Reply to 3)
            JlptLevel.N4 -> listOf(Task to 3, Point to 2, Utterance to 2, Reply to 3)
            JlptLevel.N3 -> listOf(Task to 2, Point to 2, Gist to 1, Utterance to 2, Reply to 2)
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

        /**
         * Whether a test picks this type's picture items first, as the real paper prints pictures
         * there: tasks at N5 and N4, utterances (a scene with an arrow) at N5 to N3.
         */
        fun prefersPictures(type: ListeningType, level: JlptLevel): Boolean = when (type) {
            Task -> level == JlptLevel.N5 || level == JlptLevel.N4
            Utterance -> level == JlptLevel.N5 || level == JlptLevel.N4 || level == JlptLevel.N3
            else -> false
        }
    }
}

/** What an item trains: the one thing its answer turns on. */
enum class ListeningSkill(val key: String) {
    FirstAction("first-action"),
    Conditions("conditions"),
    ListenToEnd("listen-to-end"),
    LaterWins("later-wins"),
    Paraphrase("paraphrase"),
    OneOfMany("one-of-many"),
    PositiveNegative("positive-negative"),
    Topic("topic"),
    Intent("intent"),
    Structure("structure"),
    WhoActs("who-acts"),
    HappenedOrNot("happened-or-not"),
    Keigo("keigo"),
    SetReply("set-reply"),
    Indirect("indirect"),
    Intonation("intonation"),
    TwoSpeakers("two-speakers"),
    TwoTalks("two-talks"),
    Numbers("numbers"),
    CasualSpeech("casual-speech"),
    LongShort("long-short");

    private val guide: ListeningGuideFile.Skill? get() = ListeningGuide.file.skills.find { it.key == key }

    /** A kanji for the skill (files/course/listening_guide.json). */
    val glyph: String get() = guide?.glyph ?: "聞"

    /** The skill's name. */
    val title: String get() = guide?.title ?: key

    /** What the skill is about, in one line. */
    val detail: String get() = guide?.detail.orEmpty()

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
            skill = skill,
            itemId = id,
            scene = scene,
            // Pictures only where every choice has one.
            choicePictures = ask.pictures.takeIf { it.size == ask.choices.size }.orEmpty()
        )
    }
}

/** files/course/listening_guide.json: how each question type goes, and the listening skills. */
@kotlinx.serialization.Serializable
data class ListeningGuideFile(
    val types: List<Type> = emptyList(),
    val skills: List<Skill> = emptyList()
) {
    @kotlinx.serialization.Serializable
    data class Type(val key: String, val title: String, val steps: List<String> = emptyList(), val tip: String = "")

    @kotlinx.serialization.Serializable
    data class Skill(val key: String, val glyph: String, val title: String, val detail: String = "")
}

/** The listening guide in use: set by CourseContentRepository whenever it reads the listening files. */
object ListeningGuide {
    var file: ListeningGuideFile = ListeningGuideFile()
}
