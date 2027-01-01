package com.arkhins.nihonjo.core.listening

import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.exam.ExamPool
import com.arkhins.nihonjo.core.exam.ExamQuestion
import com.arkhins.nihonjo.core.exam.ListeningAudio
import com.arkhins.nihonjo.core.exam.QuestionKind
import com.arkhins.nihonjo.core.speech.SpeakText
import com.arkhins.nihonjo.core.speech.listeningLevelRate
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import com.arkhins.nihonjo.core.speech.speakTextOfWord

/**
 * The listening drills. The first five are built from the word lists and the course; the next
 * three train the sounds of spoken Japanese and don't depend on what has been studied; the
 * rest ask the question types of the real 聴解 paper from the bundled listening items, with
 * [Pictures] asking only its picture questions.
 */
@Serializable
enum class ListeningDrill(
    val title: String,
    val glyph: String,
    val detail: String,
    /** The easiest level the drill opens at: casual speech waits for N4, where plain forms are taught. */
    val fromLevel: JlptLevel = JlptLevel.N5,
    val usesPool: Boolean = true,
    /** The 聴解 question type the drill asks. */
    val type: ListeningType? = null,
    /** Asked from the JLPT-style listening items. */
    val jlpt: Boolean = type != null
) {
    WhichWord("Which word?", "語", "Hear a word and pick it from four that sound alike"),
    WordMeaning("What does it mean?", "意", "Hear a word and pick its meaning"),
    SentenceMeaning("Sentence meaning", "文", "Hear a sentence and pick what it means"),
    Dictation("Dictation", "書", "Hear a word and type how it is read"),
    Passage("Passage", "話", "Hear a short passage, then answer its questions"),
    Numbers("Numbers and times", "数", "Prices, times, dates and counts", usesPool = false),
    LongShort("Long or short?", "長", "おばさん or おばあさん: hear the difference in a sentence", usesPool = false),
    CasualSpeech("Casual speech", "略", "食べちゃった is 食べてしまった: pick the full form", fromLevel = JlptLevel.N4, usesPool = false),
    JlptMix("JLPT mix", "聴", "Every question type of this level's paper, in the paper's order", usesPool = false, jlpt = true),
    // The N5 to N3 picture questions; where a level has none, the drill isn't listed.
    Pictures(
        "Pictures", "絵", "Pick the picture of what happens, or see a scene and pick what to say",
        usesPool = false, jlpt = true
    ),
    Task(
        "Task", "課", "課題理解: hear a conversation and pick what the person does next",
        usesPool = false, type = ListeningType.Task
    ),
    Point(
        "Key point", "点", "ポイント理解: hear the question first, then listen for that one detail",
        usesPool = false, type = ListeningType.Point
    ),
    Gist(
        "Gist", "概", "概要理解: a talk with nothing to read; the question comes after it",
        fromLevel = JlptLevel.N3, usesPool = false, type = ListeningType.Gist
    ),
    // On the N5 to N3 papers only: where a level has no such items, the drill isn't listed.
    Utterance(
        "Utterance", "発", "発話表現: hear the scene, then pick what the person says",
        usesPool = false, type = ListeningType.Utterance
    ),
    Reply(
        "Quick reply", "応", "即時応答: hear one line and pick the right reply out of three",
        usesPool = false, type = ListeningType.Reply
    ),
    Integrated(
        "Integrated", "統", "統合理解: a long talk with three speakers, or two linked talks",
        fromLevel = JlptLevel.N2, usesPool = false, type = ListeningType.Integrated
    );

    fun opensAt(level: JlptLevel): Boolean = level.number <= fromLevel.number
}

/** One listening session to build. */
@Serializable
data class ListeningConfig(
    val drill: ListeningDrill,
    val levelNumber: Int,
    val questionCount: Int,
    val pool: ExamPool,
    /** A [ListeningSkill] key: the session asks only JLPT-style items that train it. */
    val skill: String? = null,
    /** One listening item only: the day's dialogue on the Study tab, or an item picked from the level's list. */
    val itemId: String? = null,
    /** True when [itemId] is the day's dialogue opened from the course, so finishing it moves the course on. */
    val dayDialogue: Boolean = false
) {
    val level: JlptLevel get() = JlptLevel.of(levelNumber)

    /** The drill's name, or the skill's when the session trains one. */
    val name: String get() = ListeningSkill.of(skill)?.title ?: drill.title
    val title: String get() = "${level.label} · $name"
}

/** The 聴解 question types whose worked example has been shown, by [ListeningType.key]. */
@Serializable
data class ListeningSeen(val types: Set<String> = emptySet())

/** What the Listening page was last set to, so it opens the same way next time. */
@Serializable
data class ListeningSetup(
    val levelNumber: Int = JlptLevel.N5.number,
    val questionCount: Int = 10,
    val pool: ExamPool = ExamPool.Studied
)

/**
 * What the voice is given for a question: its lines in order, one utterance each. With a [level],
 * the device's voice reads it at that level's test speed.
 */
fun ListeningAudio.toSpeakText(level: JlptLevel? = null) = SpeakText(
    kana = lines.joinToString("\n"),
    display = script,
    voices = voices,
    levelRate = level?.let { listeningLevelRate(it.number) } ?: 1f
)

/**
 * What the answer review can say aloud for a question: its recording, the word it asks about,
 * or the finished sentence. Null when there is nothing to say or no reading to say it with.
 */
fun ExamQuestion.spoken(level: JlptLevel? = null): SpeakText? = when {
    audio != null -> audio.toSpeakText(level)
    reading != null -> speakTextOfWord(kana = reading)
    kind == QuestionKind.GrammarOrder || kind == QuestionKind.GrammarStar ->
        speakTextOfMarkup(prefix.orEmpty() + parts.joinToString("") + suffix.orEmpty())
    kind == QuestionKind.GrammarCloze -> speakTextOfMarkup(prompt.replace(Regex("＿+"), choices.getOrNull(answer).orEmpty()))
    // Words in context: the sentence with the right word in its blank. Paraphrase: the sentence as written.
    kind == QuestionKind.WordContext -> speakTextOfMarkup(prompt.replace(Regex("（\\s*　*\\s*）"), choices.getOrNull(answer).orEmpty()))
    kind == QuestionKind.Paraphrase -> speakTextOfMarkup(prompt.replace("【", "").replace("】", ""))
    kind == QuestionKind.WordUsage -> choices.getOrNull(answer)?.let { speakTextOfMarkup(it) }
    else -> null
}?.takeIf { !it.isBlank }

/** An answer to a listening question: a choice picked, or kana typed for a dictation. */
data class ListeningResponse(
    val choice: Int? = null,
    val typed: String? = null,
    val correct: Boolean
)

fun ExamQuestion.respond(choice: Int) = ListeningResponse(choice = choice, correct = choice == answer)

/** Typed kana is right when it sounds the same: hiragana or katakana, spaces ignored. */
fun ExamQuestion.respond(typed: String) = ListeningResponse(
    typed = typed,
    correct = typed.isNotBlank() && typed.toPlainHiragana() == this.typed.orEmpty().toPlainHiragana()
)

private fun String.toPlainHiragana(): String = buildString {
    for (character in this@toPlainHiragana) {
        when {
            character.isWhitespace() -> Unit
            character in 'ァ'..'ヶ' -> append(character - 0x60)
            else -> append(character)
        }
    }
}

// region Bundled sound drills (files/course/listening_sounds.json)

@Serializable
data class ListeningSounds(
    val pairs: List<SoundSet> = emptyList(),
    val casual: List<CasualItem> = emptyList()
)

/**
 * Words that differ by a long vowel, a small っ or an ん, with a sentence either fits:
 * [frame] has ＿＿ where the word goes, and [en] where its meaning goes.
 */
@Serializable
data class SoundSet(
    val id: String,
    val level: Int,
    val kind: String = "long",
    val frame: String,
    val en: String,
    val words: List<SoundWord>
)

@Serializable
data class SoundWord(val text: String, val en: String)

/** A sentence with a spoken contraction, its [full] form, and three other forms it isn't. */
@Serializable
data class CasualItem(
    val id: String,
    val level: Int,
    val rule: String,
    val sentence: String,
    val en: String,
    val full: String,
    val wrong: List<String>
)

const val SoundBlank = "＿＿"

// endregion
