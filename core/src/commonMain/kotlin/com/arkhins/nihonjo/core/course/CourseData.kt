package com.arkhins.nihonjo.core.course

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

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
    val examples: List<GrammarExample>,
    val quiz: List<GrammarQuizItem>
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
    val vocabDeckIds: Map<Int, Long>
)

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
    val extraBatches: Int = 0
)

/** What one press of "Study more" adds today: one more day's worth of the current level. */
data class ExtraBatch(
    val kanji: Int,
    val words: Int,
    val grammar: Int,
    /** New cards come back about twice in their first week. */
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
    val examReached: Boolean = false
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
    val kanjiRecognition: TodayCards<String>,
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
    val nextExtraBatch: ExtraBatch? = null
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
