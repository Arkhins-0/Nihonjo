package com.arkhins.nihonjo.core.exam

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.ReadingPassage
import com.arkhins.nihonjo.core.listening.ListeningPicture

/** The parts of a test, named and ordered like the JLPT. */
@Serializable
enum class ExamSection(val label: String, val japanese: String) {
    Vocabulary("Vocabulary", "文字・語彙"),
    Grammar("Grammar", "文法"),
    Reading("Reading", "読解"),
    Listening("Listening", "聴解");

    companion object {
        /** The parts that are read. Listening needs a voice, so it isn't on every device. */
        val written: List<ExamSection> = listOf(Vocabulary, Grammar, Reading)
    }
}

/** Where a test's questions come from. */
@Serializable
enum class ExamPool(val label: String, val detail: String) {
    Syllabus("JLPT syllabus", "Everything in the level, studied or not"),
    Studied("What I've studied", "Only kanji, words and grammar you've started, and passages you've read")
}

/** What to build a test from. A mock exam is a fixed [ExamConfig.mock]; a custom test sets everything. */
@Serializable
data class ExamConfig(
    val mock: Boolean,
    val levelNumber: Int,
    val sections: List<ExamSection>,
    val questionCount: Int,
    val minutes: Int?,
    val pool: ExamPool,
    /** A full-length paper in the real test's timed parts, with breaks between them. */
    val examDay: Boolean = false,
    /** Redo my mistakes: questions got wrong before, until each is right twice. Untimed. */
    val redo: Boolean = false
) {
    val level: JlptLevel get() = JlptLevel.of(levelNumber)

    val title: String
        get() = when {
            examDay -> "${level.label} exam day"
            redo -> "${level.label} mistakes"
            mock -> "${level.label} mock exam"
            else -> "${level.label} custom test"
        }

    /**
     * The timed parts, in order. Exam day has the real test's parts; any other test is one part
     * with the whole time.
     */
    val periods: List<ExamPeriod>
        get() = if (examDay) {
            ExamDayShape.periods(level).mapNotNull { period ->
                period.copy(sections = period.sections.filter { it in sections }).takeIf { it.sections.isNotEmpty() }
            }
        } else listOf(ExamPeriod(sections, minutes))

    /** How often a recording may be played: once in a mock exam, as in the JLPT; once more in a custom test. */
    val maxPlays: Int get() = if (mock) 1 else 2

    companion object {
        /** [listening] adds the Listening part, which only a device with a Japanese voice can play. */
        fun mock(level: JlptLevel, listening: Boolean = false) = ExamConfig(
            mock = true,
            levelNumber = level.number,
            sections = if (listening) ExamSection.entries else ExamSection.written,
            questionCount = MockShape.total + if (listening) MockShape.listening(level) else 0,
            minutes = MockShape.minutes(level) + if (listening) MockShape.listeningMinutes(level) else 0,
            pool = ExamPool.Syllabus
        )

        /** The full paper with the real test's timings; [listening] as in [mock]. */
        /** A test of the questions got wrong at [level], at most [MistakeBank.TestSize] of them. */
        fun redo(level: JlptLevel) = ExamConfig(
            mock = false,
            levelNumber = level.number,
            sections = ExamSection.entries,
            questionCount = MistakeBank.TestSize,
            minutes = null,
            pool = ExamPool.Syllabus,
            redo = true
        )

        fun examDay(level: JlptLevel, listening: Boolean = false): ExamConfig {
            val sections = if (listening) ExamSection.entries else ExamSection.written
            val periods = ExamDayShape.periods(level).filter { period -> period.sections.any { it in sections } }
            return ExamConfig(
                mock = true,
                levelNumber = level.number,
                sections = sections,
                questionCount = ExamDayShape.vocabulary(level) + ExamDayShape.grammar(level) +
                        ExamDayShape.readingPassages(level) + if (listening) ExamDayShape.listening(level) else 0,
                minutes = periods.sumOf { it.minutes ?: 0 },
                pool = ExamPool.Syllabus,
                examDay = true
            )
        }
    }
}

/** One timed part of a test: its sections and minutes (none for an untimed test). */
@Serializable
data class ExamPeriod(val sections: List<ExamSection>, val minutes: Int?) {
    val label: String
        get() = when (sections) {
            listOf(ExamSection.Grammar, ExamSection.Reading) -> "Grammar and Reading"
            listOf(ExamSection.Vocabulary, ExamSection.Grammar, ExamSection.Reading) -> "Vocabulary, Grammar and Reading"
            else -> sections.joinToString(" and ") { it.label }
        }
}

/**
 * Exam day: the JLPT as it is sat since 2020, in its timed parts and close to its number of
 * questions. Reading counts passages.
 */
object ExamDayShape {

    /** The break between two parts. The next part starts by itself when it ends, as on the day. */
    const val BreakMinutes = 10

    fun periods(level: JlptLevel): List<ExamPeriod> {
        val vocabulary = listOf(ExamSection.Vocabulary)
        val grammarReading = listOf(ExamSection.Grammar, ExamSection.Reading)
        val language = listOf(ExamSection.Vocabulary, ExamSection.Grammar, ExamSection.Reading)
        val listening = listOf(ExamSection.Listening)
        return when (level) {
            JlptLevel.N5 -> listOf(ExamPeriod(vocabulary, 20), ExamPeriod(grammarReading, 40), ExamPeriod(listening, 30))
            JlptLevel.N4 -> listOf(ExamPeriod(vocabulary, 25), ExamPeriod(grammarReading, 55), ExamPeriod(listening, 35))
            JlptLevel.N3 -> listOf(ExamPeriod(vocabulary, 30), ExamPeriod(grammarReading, 70), ExamPeriod(listening, 40))
            JlptLevel.N2 -> listOf(ExamPeriod(language, 105), ExamPeriod(listening, 50))
            JlptLevel.N1 -> listOf(ExamPeriod(language, 110), ExamPeriod(listening, 55))
        }
    }

    fun vocabulary(level: JlptLevel): Int = when (level) {
        JlptLevel.N5 -> 21
        JlptLevel.N4 -> 28
        JlptLevel.N3 -> 35
        JlptLevel.N2 -> 30
        JlptLevel.N1 -> 25
    }

    /**
     * The vocabulary paper's parts as the real test has them since 2020: kanji reading, writing,
     * words in context, paraphrase and usage. N2's word formation (語形成) counts as context here,
     * and N1 has no writing part.
     */
    fun vocabularyParts(level: JlptLevel): List<Pair<QuestionKind, Int>> = when (level) {
        JlptLevel.N5 -> listOf(QuestionKind.WordReading to 7, QuestionKind.WordWriting to 5, QuestionKind.WordContext to 6, QuestionKind.Paraphrase to 3)
        JlptLevel.N4 -> listOf(QuestionKind.WordReading to 7, QuestionKind.WordWriting to 5, QuestionKind.WordContext to 8, QuestionKind.Paraphrase to 4, QuestionKind.WordUsage to 4)
        JlptLevel.N3 -> listOf(QuestionKind.WordReading to 8, QuestionKind.WordWriting to 6, QuestionKind.WordContext to 11, QuestionKind.Paraphrase to 5, QuestionKind.WordUsage to 5)
        JlptLevel.N2 -> listOf(QuestionKind.WordReading to 5, QuestionKind.WordWriting to 5, QuestionKind.WordContext to 10, QuestionKind.Paraphrase to 5, QuestionKind.WordUsage to 5)
        JlptLevel.N1 -> listOf(QuestionKind.WordReading to 6, QuestionKind.WordContext to 7, QuestionKind.Paraphrase to 6, QuestionKind.WordUsage to 6)
    }

    /** The grammar paper's text-grammar part (文章の文法): the blanks of one text. */
    fun textGrammarBlanks(level: JlptLevel): Int = when (level) {
        JlptLevel.N5, JlptLevel.N4 -> 4
        else -> 5
    }

    /** The grammar paper's sentence-building part (文の組み立て). */
    fun starQuestions(level: JlptLevel): Int = when (level) {
        JlptLevel.N5, JlptLevel.N4 -> 4
        else -> 5
    }

    fun grammar(level: JlptLevel): Int = when (level) {
        JlptLevel.N5 -> 17
        JlptLevel.N4 -> 21
        JlptLevel.N3 -> 23
        JlptLevel.N2 -> 22
        JlptLevel.N1 -> 20
    }

    fun readingPassages(level: JlptLevel): Int = when (level) {
        JlptLevel.N5 -> 4
        JlptLevel.N4 -> 5
        JlptLevel.N3 -> 8
        JlptLevel.N2, JlptLevel.N1 -> 11
    }

    fun listening(level: JlptLevel): Int = when (level) {
        JlptLevel.N5 -> 24
        JlptLevel.N4, JlptLevel.N3 -> 28
        JlptLevel.N2 -> 32
        JlptLevel.N1 -> 30
    }
}

/** How a mock exam is put together: a shorter version of the real test's proportions. */
object MockShape {
    const val vocabulary = 18
    const val grammar = 12
    const val readingPassages = 3
    const val total = vocabulary + grammar + 6

    /**
     * Listening questions, where the device can speak: the real paper's question types in its
     * order, at about a third of its length.
     */
    fun listening(level: JlptLevel): Int = when (level) {
        JlptLevel.N5, JlptLevel.N4 -> 10
        JlptLevel.N3 -> 9
        JlptLevel.N2, JlptLevel.N1 -> 11
    }

    /** The time the Listening part adds: its recordings, played once, and a moment to answer each. */
    fun listeningMinutes(level: JlptLevel): Int = when (level) {
        JlptLevel.N5 -> 8
        JlptLevel.N4 -> 9
        JlptLevel.N3 -> 11
        JlptLevel.N2, JlptLevel.N1 -> 14
    }

    fun minutes(level: JlptLevel): Int = when (level) {
        JlptLevel.N5 -> 25
        JlptLevel.N4 -> 30
        JlptLevel.N3 -> 35
        JlptLevel.N2 -> 40
        JlptLevel.N1 -> 45
    }
}

/** What a question tests, for its instruction line and the review. */
@Serializable
enum class QuestionKind(val instruction: String) {
    WordReading("How is the word read?"),
    WordWriting("Which kanji is used for this word?"),
    WordMeaning("What does the word mean?"),
    MeaningToWord("Which word has this meaning?"),
    WordContext("Which word fits the blank?"),
    Paraphrase("Which is closest in meaning to the 【marked】 part?"),
    WordUsage("Which sentence uses the word correctly?"),
    KanjiReading("Which is a reading of this kanji?"),
    KanjiMeaning("What does this kanji mean?"),
    GrammarCloze("Choose what fits the blank"),
    GrammarOrder("Put the parts in order"),
    GrammarStar("Which part goes in the ★ place?"),
    TextGrammar("Which fits the numbered blank in the text?"),
    ReadingQuestion("Answer from the passage"),
    ListenWord("Which word did you hear?"),
    ListenMeaning("What does the word you heard mean?"),
    ListenSentence("What does the sentence you heard mean?"),
    ListenDictation("Type the word you heard, in kana"),
    ListenPassage("Answer from what you heard"),
    ListenNumber("What did you hear?"),
    ListenLongShort("Which word did you hear in the sentence?"),
    ListenCasual("What is the full form of what you heard?"),
    ListenTask("Listen for what the person will do"),
    ListenPoint("Listen for the answer to the question you hear"),
    ListenGist("Listen to the talk, then to the question and the choices"),
    ListenUtterance("Hear the scene, then pick what the person says"),
    ListenReply("Listen to the line, then pick the right reply"),
    ListenIntegrated("Listen to everyone, then pick what fits")
}

/** The question type as the results page names it, with the real paper's name where it has one. */
val QuestionKind.paperName: String
    get() = when (this) {
        QuestionKind.WordReading -> "Kanji reading  漢字読み"
        QuestionKind.WordWriting -> "Writing in kanji  表記"
        QuestionKind.WordMeaning -> "Word meaning"
        QuestionKind.MeaningToWord -> "Meaning to word"
        QuestionKind.WordContext -> "Words in context  文脈規定"
        QuestionKind.Paraphrase -> "Paraphrase  言い換え類義"
        QuestionKind.WordUsage -> "Usage  用法"
        QuestionKind.KanjiReading -> "Single kanji: reading"
        QuestionKind.KanjiMeaning -> "Single kanji: meaning"
        QuestionKind.GrammarCloze -> "Grammar form  文法形式の判断"
        QuestionKind.GrammarOrder, QuestionKind.GrammarStar -> "Sentence building  文の組み立て"
        QuestionKind.TextGrammar -> "Text grammar  文章の文法"
        QuestionKind.ReadingQuestion -> "Reading  読解"
        QuestionKind.ListenWord -> "Hearing a word"
        QuestionKind.ListenMeaning -> "Hearing a word's meaning"
        QuestionKind.ListenSentence -> "Hearing a sentence"
        QuestionKind.ListenDictation -> "Dictation"
        QuestionKind.ListenPassage -> "Hearing a passage"
        QuestionKind.ListenNumber -> "Numbers and times"
        QuestionKind.ListenLongShort -> "Long and short sounds"
        QuestionKind.ListenCasual -> "Casual speech"
        QuestionKind.ListenTask -> "Task  課題理解"
        QuestionKind.ListenPoint -> "Key point  ポイント理解"
        QuestionKind.ListenGist -> "Gist  概要理解"
        QuestionKind.ListenUtterance -> "Utterance  発話表現"
        QuestionKind.ListenReply -> "Quick reply  即時応答"
        QuestionKind.ListenIntegrated -> "Integrated  統合理解"
    }

/** The real score report's grade for a question type: A for 67% or more right, C for under 34%. */
fun typeGrade(correct: Int, total: Int): String {
    val percent = if (total == 0) 0 else correct * 100 / total
    return when {
        percent >= 67 -> "A"
        percent >= 34 -> "B"
        else -> "C"
    }
}

/**
 * What a listening question plays instead of showing. [lines] are said one after another, in
 * kana so the voice can't misread a kanji; [script] is the same as written (furigana markup),
 * shown only after the answer, with its [translation]. A conversation names the speaker of
 * each line in [voices], and has a one-line [summary] for lists of answers.
 */
@Serializable
data class ListeningAudio(
    val lines: List<String>,
    val script: String,
    val translation: String? = null,
    val voices: List<String> = emptyList(),
    val summary: String? = null
)

/** The item a question is about, so a wrong answer can be sent back to review. */
@Serializable
sealed interface ExamSource {
    @Serializable
    data class Kanji(val character: String) : ExamSource

    @Serializable
    data class Word(val id: Long) : ExamSource

    @Serializable
    data class Grammar(val pointId: String) : ExamSource

    @Serializable
    data object None : ExamSource
}

/**
 * One question. Choice questions have [choices] and [answer]; ordering questions have
 * [parts] (in the right order) with an optional [prefix] and [suffix] around them.
 * Japanese text may hold furigana markup. A listening question has [audio]; a dictation
 * has the kana to type in [typed] instead of choices. A question about a word keeps its
 * [reading], so the answer review can say it. A JLPT-style listening question may have its
 * choices heard and not shown ([choicesSpoken]), and has a reason for every choice ([reasons]).
 * A picture question has a [scene] with an arrow at the speaker, or a picture per choice
 * ([choicePictures]), drawn by the app.
 */
@Serializable
data class ExamQuestion(
    val id: String,
    val section: ExamSection,
    val kind: QuestionKind,
    val prompt: String,
    val promptIsJapanese: Boolean = true,
    val choices: List<String> = emptyList(),
    val choicesAreJapanese: Boolean = true,
    val answer: Int = 0,
    val parts: List<String> = emptyList(),
    val prefix: String? = null,
    val suffix: String? = null,
    val passage: ReadingPassage? = null,
    val explanation: String? = null,
    val source: ExamSource = ExamSource.None,
    val audio: ListeningAudio? = null,
    val typed: String? = null,
    val reading: String? = null,
    val choicesSpoken: Boolean = false,
    val choicesEn: List<String> = emptyList(),
    val reasons: List<String> = emptyList(),
    val skill: String? = null,
    val scene: ListeningPicture? = null,
    val choicePictures: List<ListeningPicture> = emptyList(),
    /** The listening item ([com.arkhins.nihonjo.core.listening.ListeningItem.id]) this question was made from, if any. */
    val itemId: String? = null
) {
    val isOrdering: Boolean get() = kind == QuestionKind.GrammarOrder

    /** A choice is stored as a one-item list, an ordering as the part indices in the order picked. */
    fun isCorrect(response: List<Int>?): Boolean = when {
        response == null -> false
        isOrdering -> response == parts.indices.toList()
        else -> response == listOf(answer)
    }
}

/** A built test, ready to take. */
@Serializable
data class Exam(
    val config: ExamConfig,
    val questions: List<ExamQuestion>
) {
    /** What the plays of [question]'s recording are counted under: questions on one recording share them. */
    fun audioKey(question: ExamQuestion): String? {
        val audio = question.audio ?: return null
        return questions.firstOrNull { it.audio == audio }?.id
    }

    /** The timed parts that have questions: a part left empty (say Listening without a voice) is skipped. */
    val periods: List<ExamPeriod>
        get() = config.periods.filter { period -> questions.any { it.section in period.sections } }

    /** Where part [index]'s questions are; they sit together, in the order of the parts. */
    fun periodRange(index: Int): IntRange {
        val sections = periods.getOrNull(index)?.sections ?: return IntRange.EMPTY
        val inPart = questions.indices.filter { questions[it].section in sections }
        return if (inPart.isEmpty()) IntRange.EMPTY else inPart.first()..inPart.last()
    }
}

/**
 * A test being taken, saved after every answer so it survives Android closing the app.
 * [startedAt] is wall-clock time, so a timed test keeps counting while the app is away,
 * as a real exam would.
 */
/** The questions of a test in progress, written once when it starts. Device-only. */
@Serializable
data class SavedExam(
    val exam: Exam,
    val startedAt: Long
)

/**
 * The answers, flags and position of a test in progress; [startedAt] ties them to their [SavedExam].
 * [played] counts how often each recording has been played, so leaving and coming back can't give a fresh play.
 */
@Serializable
data class SavedAnswers(
    val startedAt: Long,
    val answers: Map<String, List<Int>>,
    val flagged: Set<String>,
    val current: Int,
    val played: Map<String, Int> = emptyMap(),
    /** Exam day: the part being sat, when it started, and the end of the break before it, if on one. */
    val period: Int = 0,
    val periodStartedAt: Long = 0,
    val breakUntil: Long? = null,
    /** Milliseconds spent on each question, by question id. */
    val spent: Map<String, Long> = emptyMap()
)

data class InProgressExam(
    val exam: Exam,
    val answers: Map<String, List<Int>>,
    val flagged: Set<String>,
    val current: Int,
    val startedAt: Long,
    val played: Map<String, Int> = emptyMap(),
    val period: Int = 0,
    val periodStartedAt: Long = startedAt,
    val breakUntil: Long? = null,
    val spent: Map<String, Long> = emptyMap()
) {
    val answeredCount: Int get() = exam.questions.count { answers[it.id]?.isNotEmpty() == true }
}

// region Results and history

/**
 * The questions got wrong, kept to be asked again ("Redo my mistakes"). A question leaves once it
 * has been answered right [RightToClear] times in a row; a wrong answer starts the count again.
 * Device-only and backed up; not synced, as each question carries its passage or recording.
 */
@Serializable
data class MistakeBank(val entries: List<MistakeEntry> = emptyList()) {

    fun count(level: Int): Int = entries.count { it.level == level }

    companion object {
        const val RightToClear = 2
        const val TestSize = 20
        const val MaxEntries = 300
    }
}

@Serializable
data class MistakeEntry(
    /** What makes two questions the same one, whatever test they came from. */
    val key: String,
    val level: Int,
    val question: ExamQuestion,
    val right: Int = 0,
    val addedAt: Long = 0
)

/** The same question in any test has the same key: its kind, text, choices and passage. */
val ExamQuestion.mistakeKey: String
    get() = listOf(
        kind.name, prompt, choices.joinToString("|"), parts.joinToString("|"),
        passage?.id.orEmpty(), audio?.script.orEmpty(), typed.orEmpty()
    ).joinToString("§")

/**
 * One part's score. The part is stored by name, not as the enum, so history written by a newer
 * version with a part this version doesn't know (say Listening) still loads: the unknown part keeps
 * its name and simply isn't one of [ExamSection]. The JSON key stays "section", so older history
 * reads unchanged.
 */
@Serializable
data class SectionScore(
    @SerialName("section") val sectionName: String,
    val correct: Int,
    val total: Int
) {
    constructor(section: ExamSection, correct: Int, total: Int) : this(section.name, correct, total)

    val section: ExamSection? get() = ExamSection.entries.firstOrNull { it.name == sectionName }
    val label: String get() = section?.label ?: sectionName
    val japanese: String get() = section?.japanese.orEmpty()
    val percent: Int get() = if (total == 0) 0 else correct * 100 / total
}

/** One finished test, kept on the Exam page and in backups. */
@Serializable
data class ExamAttempt(
    val finishedAt: Long,
    val title: String,
    val levelNumber: Int,
    val mock: Boolean,
    val correct: Int,
    val total: Int,
    val passed: Boolean,
    val sections: List<SectionScore>,
    val seconds: Long
) {
    val percent: Int get() = if (total == 0) 0 else correct * 100 / total
}

@Serializable
data class ExamHistory(
    val attempts: List<ExamAttempt> = emptyList()
) {
    fun plus(attempt: ExamAttempt): ExamHistory =
        ExamHistory((listOf(attempt) + attempts).take(MaxAttempts))

    companion object {
        const val MaxAttempts = 50
    }
}

/**
 * Estimated pass marks. The JLPT needs a total score per level and at least 19 of 60
 * (about a third) in every scored part; this uses the same idea on percentages. It is an
 * estimate from a shorter test, not the real scale.
 */
object PassMark {
    const val sectionMinimum = 32

    fun total(level: JlptLevel, mock: Boolean): Int = if (!mock) 60 else when (level) {
        JlptLevel.N5 -> 45
        JlptLevel.N4 -> 50
        JlptLevel.N3 -> 53
        JlptLevel.N2 -> 50
        JlptLevel.N1 -> 56
    }

    /**
     * The parts the real test scores, each needing the minimum: N5 and N4 score vocabulary,
     * grammar and reading as one part; N3 to N1 score vocabulary and grammar as one, and reading
     * by itself. Listening is always its own part.
     */
    fun scoredParts(level: JlptLevel): List<Set<ExamSection>> = when (level) {
        JlptLevel.N5, JlptLevel.N4 -> listOf(
            setOf(ExamSection.Vocabulary, ExamSection.Grammar, ExamSection.Reading),
            setOf(ExamSection.Listening)
        )

        else -> listOf(
            setOf(ExamSection.Vocabulary, ExamSection.Grammar),
            setOf(ExamSection.Reading),
            setOf(ExamSection.Listening)
        )
    }

    /** The sections of every scored part that came out under the minimum. */
    fun underMinimum(level: JlptLevel, sections: List<SectionScore>): Set<ExamSection> =
        scoredParts(level).filter { part ->
            val scores = sections.filter { score -> score.section?.let { it in part } == true }
            val total = scores.sumOf { it.total }
            total > 0 && scores.sumOf { it.correct } * 100 / total < sectionMinimum
        }.flatten().toSet()

    fun passed(level: JlptLevel, mock: Boolean, sections: List<SectionScore>): Boolean {
        val correct = sections.sumOf { it.correct }
        val total = sections.sumOf { it.total }
        if (total == 0) return false
        val overall = correct * 100 / total
        return overall >= total(level, mock) && underMinimum(level, sections).isEmpty()
    }
}

// endregion
