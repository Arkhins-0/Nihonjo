package com.arkhins.nihonjo.core.course

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.core.app_data.Sentence

/** JLPT levels from the easiest; [number] is the N in "N5". */
enum class JlptLevel(val number: Int) {
    N5(5), N4(4), N3(3), N2(2), N1(1);

    val label: String = "N$number"

    /** Value used for this level by the bundled kanji and vocab data. */
    val dbValue: String = "n$number"

    val fileSuffix: String = "n$number"

    companion object {
        fun of(number: Int): JlptLevel = entries.first { it.number == number }

        /** Every level a learner sitting [target] needs, easiest first. */
        fun upTo(target: JlptLevel): List<JlptLevel> = entries.filter { it.number >= target.number }

        /** The levels of a course that begins at [start] and ends at [target], easiest first. */
        fun between(start: JlptLevel, target: JlptLevel): List<JlptLevel> =
            entries.filter { it.number in target.number..start.number }
    }
}

// region Bundled content (files/course/*.json)

@Serializable
data class GrammarFile(
    val level: String,
    val points: List<GrammarPoint>
)

@Serializable
data class GrammarPoint(
    val id: String,
    val pattern: String,
    val meaning: String,
    val formation: List<String>,
    val explanation: String,
    val notes: String? = null,
    /** Who says it and where: its register and a line on its tone. */
    val usage: GrammarUsage? = null,
    val examples: List<GrammarExample>,
    val quiz: List<GrammarQuizItem>
)

/**
 * How a grammar point sounds: [register] is one of casual, neutral, polite, formal, written or
 * literary, and [line] says who uses it and where ("Mostly in writing and news").
 */
@Serializable
data class GrammarUsage(
    val register: String,
    val line: String
)

@Serializable
data class GrammarExample(
    val ja: String,
    val en: String
)

@Serializable
data class GrammarQuizItem(
    val type: String,
    val sentence: String? = null,
    val choices: List<String> = emptyList(),
    val answer: Int = 0,
    val prefix: String? = null,
    val suffix: String? = null,
    val parts: List<String> = emptyList(),
    val en: String = ""
) {
    /** The JLPT ★ question: build the sentence from its parts. */
    val isOrdering: Boolean get() = type == "order"

    /** The sentence with its answer in place, in furigana markup: what is read aloud after answering. */
    fun completeSentence(): String =
        if (isOrdering) prefix.orEmpty() + parts.joinToString("") + suffix.orEmpty()
        else sentence.orEmpty().replace(Regex("＿+"), choices.getOrNull(answer).orEmpty())
}

@Serializable
data class ReadingFile(
    val level: String,
    val passages: List<ReadingPassage>
)

@Serializable
data class ReadingPassage(
    val id: String,
    val title: String,
    val kind: String = "short",
    val text: String,
    val translation: String,
    val vocab: List<ReadingVocab> = emptyList(),
    val questions: List<ReadingQuestion>
)

@Serializable
data class ReadingVocab(
    val word: String,
    val reading: String,
    val meaning: String
)

@Serializable
data class ReadingQuestion(
    val question: String,
    val choices: List<String>,
    val answer: Int,
    val explanation: String
)

// endregion

// region Saved in preferences

/** What the learner chose when starting the course. */
@Serializable
data class CourseSettings(
    val targetLevel: Int,
    /** ISO date, e.g. 2027-07-04. */
    val examDate: String,
    val kanjiWriting: Boolean,
    val letterDeckIds: Map<Int, Long>,
    val vocabDeckIds: Map<Int, Long>,
    /** Days kept free before the exam for review; null in courses saved before this was a choice. */
    val reviewDays: Int? = null,
    /** The learner couldn't read kana yet, so the course starts with a kana stage. */
    val kanaFirst: Boolean = false,
    /** The hiragana and katakana decks of the kana stage, in that order. */
    val kanaDeckIds: List<Long> = emptyList(),
    /**
     * The level the course begins at, for a learner who has already done the easier ones
     * (N2 only: start 2, target 2). Null means the first level, N5.
     */
    val startLevel: Int? = null,
    /**
     * Set when the learner studies without an exam date, at a pace of their own
     * (a [CoursePace] id). [examDate] is then not used.
     */
    val ownPace: String? = null,
    /**
     * New kanji and kana are learned by writing them (strokes shown first), and flashcards
     * review them. Null in courses saved before this was a choice: those follow the platform
     * ([LearnByWritingDefault], on for phones, off on desktop). Off: flashcards only, each new
     * one taught on a lesson card.
     */
    val learnByWriting: Boolean? = null
) {
    val reviewDaysOrDefault: Int get() = reviewDays ?: DefaultReviewDays

    val writes: Boolean get() = learnByWriting ?: LearnByWritingDefault

    /** The chosen own pace, or null when the course is paced to an exam date. */
    val pace: CoursePace? get() = CoursePace.entries.firstOrNull { it.id == ownPace }

    val start: JlptLevel get() = startLevel?.let { JlptLevel.of(it) } ?: JlptLevel.N5

    /** The levels this course teaches, easiest first. */
    val levels: List<JlptLevel> get() = JlptLevel.between(start, JlptLevel.of(targetLevel))

    /** Levels skipped as already known: their kanji count as met. */
    val skippedLevels: List<JlptLevel> get() = JlptLevel.entries.filter { it.number > start.number }
}

/** A daily amount of new material for a learner with no exam date. */
enum class CoursePace(val id: String, val label: String, val kanji: Int, val words: Int, val grammar: Int, val time: String) {
    Light("light", "Light", 3, 10, 2, "about 15 minutes a day"),
    Steady("steady", "Steady", 5, 20, 3, "about 30 minutes a day"),
    Fast("fast", "Fast", 10, 40, 5, "an hour or more a day")
}

/** Review time before the exam when none was chosen, and the choices offered at setup. */
const val DefaultReviewDays = 30
val ReviewDaysChoices = listOf(0, 14, 30, 60)

/** New kana a day in the kana stage: both syllabaries in a bit over a week. */
const val KanaPerDay = 20

@Serializable
data class CourseProgress(
    /** Passage id to the number of questions answered right on the best try. */
    val readingScores: Map<String, Int> = emptyMap(),
    /** SRS date (ISO) [grammarNewCount] belongs to: new grammar started that day. */
    val grammarNewDate: String? = null,
    val grammarNewCount: Int = 0,
    /** SRS date (ISO) of the last reading passage finished. */
    val lastReadingDate: String? = null,
    /** Passages finished on [lastReadingDate]. */
    val readingCountToday: Int = 0,
    /** SRS date (ISO) [extraBatches] belongs to: extra days' worth asked for with "Study more". */
    val extraDate: String? = null,
    val extraBatches: Int = 0,
    /** SRS date (ISO) the unit's sentences were last read. */
    val sentencesDate: String? = null,
    /** SRS date (ISO) the day's dialogue was last opened. */
    val dialogueDate: String? = null
)

/** What one press of "Study more" adds today: one more day's worth of the current level. */
data class ExtraBatch(
    val kanji: Int,
    val words: Int,
    val grammar: Int,
    /** Reviews these cards bring in their first week, from the review schedule itself. */
    val reviewsThisWeek: Int
)

// endregion

// region Worked out for the screens

/** What is still to be started in one level. */
data class LevelWork(
    val level: JlptLevel,
    val kanji: Int,
    val vocab: Int,
    val grammar: Int
) {
    val isEmpty: Boolean get() = kanji <= 0 && vocab <= 0 && grammar <= 0
}

/**
 * How much is left and the daily pace that finishes it before the exam.
 * Levels are taken one at a time: new material comes only from
 * [currentLevel], and the per-day numbers finish that level in
 * [levelDaysLeft] days. Reviews cover every level already started.
 */
data class CoursePlan(
    val daysLeft: Int,
    val studyDaysLeft: Int,
    val kanjiRemaining: Int,
    val vocabRemaining: Int,
    val grammarRemaining: Int,
    val currentLevel: JlptLevel,
    val levelDaysLeft: Int,
    val kanjiPerDay: Int,
    val vocabPerDay: Int,
    val grammarPerDay: Int,
    /** Every level is started; only reviews remain. */
    val allStarted: Boolean,
    /** Exam day has come (or passed): no new material until a new exam date is set. */
    val examReached: Boolean = false,
    /** The date new material is planned to be finished by; the days after it are for review. */
    val finishDate: LocalDate? = null,
    /** The finish date has passed with material left, so new material now runs up to the exam. */
    val behindSchedule: Boolean = false,
    /** No exam date: the learner set the pace, and [daysLeft] is the days left to finish at it. */
    val ownPace: Boolean = false
) {
    /** Days kept free before the exam for review. */
    val reviewDays: Int get() = daysLeft - studyDaysLeft
}

data class LevelProgress(
    val level: JlptLevel,
    val kanjiLearned: Int,
    val kanjiTotal: Int,
    val vocabLearned: Int,
    val vocabTotal: Int,
    val grammarLearned: Int,
    val grammarTotal: Int,
    val readingDone: Int,
    val readingTotal: Int,
    /**
     * Kanji and words started in any kind of practice (recognition, writing, quiz).
     * Lists show these; [kanjiLearned] and [vocabLearned] count only the cards the
     * course itself hands out and drive the plan.
     */
    val kanjiStarted: Int = kanjiLearned,
    val vocabStarted: Int = vocabLearned
)

/** Today's cards of one kind: kanji as (letter, deckId), vocab as (cardId, deckId). */
data class TodayCards<T>(
    val new: List<Pair<T, Long>>,
    val due: List<Pair<T, Long>>
) {
    val all: List<Pair<T, Long>> get() = new + due
}

data class CourseDashboard(
    val settings: CourseSettings,
    val target: JlptLevel,
    val examDate: LocalDate,
    val plan: CoursePlan,
    /** The level new material comes from; the ones after it are locked until it is done. */
    val currentLevel: JlptLevel,
    /** Kanji flashcards. When the course writes, these are reviews only; new kanji come in [kanjiWriting]. */
    val kanjiRecognition: TodayCards<String>,
    /** Kanji writing: new kanji and writing reviews. Null when the course doesn't write. */
    val kanjiWriting: TodayCards<String>?,
    val vocab: TodayCards<Long>,
    val grammarNewLeft: Int,
    val grammarDue: Int,
    val nextReading: Pair<JlptLevel, ReadingPassage>?,
    /** A passage was finished today, so reading counts as done for the day. */
    val readingDoneToday: Boolean,
    val levels: List<LevelProgress>,
    /** Today's cards from the decks you made yourself; null when you have none. */
    val ownKanji: TodayCards<String>? = null,
    val ownVocab: TodayCards<Long>? = null,
    /** Extra days' worth studied today with "Study more". */
    val extraBatchesToday: Int = 0,
    /** What another "Study more" would add; null when the course has no new material left. */
    val nextExtraBatch: ExtraBatch? = null,
    /** Today's kana, when the course teaches kana; null otherwise. Written when the course writes. */
    val kana: TodayCards<String>? = null,
    /** Kana flashcard reviews, when the course writes and teaches kana. */
    val kanaReview: TodayCards<String>? = null,
    /** Kana are still being learned: kanji, words, grammar and reading wait until every kana is started. */
    val kanaStage: Boolean = false,
    /** Reading waits until this many more kanji of its passage are met; null when it is open. */
    val readingKanjiToGo: Int? = null,
    /** Reviews have piled up, so no new cards today; null on a normal day. */
    val catchUp: CatchUp? = null,
    /** Days in a row with reviews, counting today or up to yesterday. */
    val streak: Int = 0,
    /** The longest run of study days so far, rest days kept as in [streak]. */
    val longestStreak: Int = 0,
    /** Today's unit: its new kanji, until they are studied. */
    val unitKanji: List<String> = emptyList(),
    /** Today's new words that the kanji open: written with kanji, every one of them met. */
    val unlockedWords: List<String> = emptyList(),
    /** Today's sentences, built from kanji already met; empty once read or when there are none. */
    val unitSentences: List<Sentence> = emptyList(),
    val sentencesDoneToday: Boolean = false,
    /** Today's conversation, from the level being learned; null in the kana stage. */
    val dialogue: DayDialogue? = null
)

/** The day's dialogue: one two-person conversation from the level's listening items. */
data class DayDialogue(
    val itemId: String,
    val level: JlptLevel,
    /** What it is about, in English. */
    val about: String,
    val doneToday: Boolean
)

/** Course decks that hold back new cards until the levels before them are done. Reviews stay open. */
data class LockedCourseDecks(
    val letterDeckIds: Set<Long>,
    val vocabDeckIds: Set<Long>
) {
    companion object {
        val None = LockedCourseDecks(emptySet(), emptySet())
    }
}

data class GrammarSessionItem(
    val level: JlptLevel,
    val point: GrammarPoint,
    val isNew: Boolean
)

// endregion

/** A catch-up day: [reviews] are waiting; new cards come back once fewer than [resumesBelow] are. */
data class CatchUp(val reviews: Int, val resumesBelow: Int)
