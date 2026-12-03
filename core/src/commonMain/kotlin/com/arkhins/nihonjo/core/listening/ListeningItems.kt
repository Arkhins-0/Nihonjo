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
    val asks: List<ListeningAsk> = emptyList()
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
    val choicesHeard: Boolean
) {
    Task("task", QuestionKind.ListenTask, choicesHeard = false),
    Point("point", QuestionKind.ListenPoint, choicesHeard = false),
    Gist("gist", QuestionKind.ListenGist, choicesHeard = true),
    Reply("reply", QuestionKind.ListenReply, choicesHeard = true),
    Integrated("integrated", QuestionKind.ListenIntegrated, choicesHeard = true);

    companion object {
        fun of(key: String): ListeningType? = entries.find { it.key == key }

        /**
         * How many of each type a mock exam asks, by level: the real paper's proportions at about
         * a third of its length. N5 and N4 papers also have picture questions, which this leaves out.
         */
        fun mockShape(level: JlptLevel): List<Pair<ListeningType, Int>> = when (level) {
            JlptLevel.N5, JlptLevel.N4 -> listOf(Point to 4, Reply to 4)
            JlptLevel.N3 -> listOf(Task to 2, Point to 2, Gist to 1, Reply to 4)
            JlptLevel.N2, JlptLevel.N1 -> listOf(Task to 2, Point to 2, Gist to 2, Reply to 4, Integrated to 1)
        }
    }
}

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
    if (lines.isEmpty() || asks.isEmpty()) return emptyList()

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
        // A reply is given by the other person; other choices are read by the narrator.
        val voice = when {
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
        summary = situation.ifBlank { lines.first().text }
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
