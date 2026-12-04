package com.arkhins.nihonjo.core.course

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import com.arkhins.nihonjo.core.srs.SrsCard
import com.arkhins.nihonjo.core.srs.SrsCardKey
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.srs.SrsPracticeType
import com.arkhins.nihonjo.core.srs.SrsScheduler
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryItem
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlin.math.max
import kotlin.time.Duration

/** Tells the course screens that something changed outside the kanji and vocab decks. */
class CourseChanges {

    private val _flow = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val flow: SharedFlow<Unit> = _flow

    fun notifyChanged() {
        _flow.tryEmit(Unit)
    }

}

/**
 * Grammar points are reviewed with the same FSRS scheduler as cards,
 * under [SrsPracticeType.Grammar]; the item key is the grammar point id.
 */
class GrammarReviewManager(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val srsCardRepository: SrsCardRepository,
    private val srsScheduler: SrsScheduler,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val timeUtils: TimeUtils,
    private val changes: CourseChanges
) {

    /** Every grammar point started so far, by point id. */
    suspend fun cards(): Map<String, SrsCard> = srsCardRepository.getAll()
        .filterKeys { it.practiceType == SrsPracticeType.Grammar.value }
        .mapKeys { it.key.itemKey }

    suspend fun learnedIds(): Set<String> = cards().keys

    /** Due on or before [today], both counted in study days (see [studyDate]). */
    fun isDue(card: SrsCard, today: LocalDate, resetTime: LocalTime): Boolean {
        val expected = card.expectedReview ?: return true
        return expected.studyDate(resetTime) <= today
    }

    /** New points started today, which count against the day's quota. */
    suspend fun newStartedToday(): Int {
        val progress = appPreferences.courseProgress.get()
        return if (progress.grammarNewDate == currentStudyDate(appPreferences, timeUtils).toString()) progress.grammarNewCount else 0
    }

    /** Record an answer: right moves the point on, wrong brings it back soon. */
    suspend fun record(
        pointId: String,
        correct: Boolean,
        mistakes: Int,
        duration: Duration
    ) = withContext(Dispatchers.IO) {
        val key = SrsCardKey(pointId, SrsPracticeType.Grammar.value)
        val now: Instant = timeUtils.now()
        val existing = srsCardRepository.get(key)
        val answers = srsScheduler.answers(existing ?: srsScheduler.newCard(), now)
        val answer = if (correct) answers.good else answers.again
        srsCardRepository.update(key, answer.card)
        reviewHistoryRepository.addReview(
            ReviewHistoryItem(
                key = pointId,
                practiceType = SrsPracticeType.Grammar.value,
                timestamp = now,
                duration = duration,
                grade = answer.grade,
                mistakes = mistakes,
                deckId = GRAMMAR_DECK_ID
            )
        )
        if (existing == null) {
            val today = currentStudyDate(appPreferences, timeUtils).toString()
            val progress = appPreferences.courseProgress.get()
            val count = if (progress.grammarNewDate == today) progress.grammarNewCount + 1 else 1
            appPreferences.courseProgress.set(progress.copy(grammarNewDate = today, grammarNewCount = count))
        }
        changes.notifyChanged()
    }

    companion object {
        /** Review history needs a deck; grammar has none. */
        const val GRAMMAR_DECK_ID = -20L
    }

}

/** Best score per reading passage, and which passage to read next. */
class ReadingProgressManager(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val content: CourseContentRepository,
    private val timeUtils: TimeUtils,
    private val changes: CourseChanges
) {

    suspend fun readToday(): Boolean =
        appPreferences.courseProgress.get().lastReadingDate == currentStudyDate(appPreferences, timeUtils).toString()

    /** Passages finished today; "Study more" allows one more per extra day. */
    suspend fun readsToday(): Int {
        val progress = appPreferences.courseProgress.get()
        return when {
            progress.lastReadingDate != currentStudyDate(appPreferences, timeUtils).toString() -> 0
            // Saved before passages were counted: today's one passage.
            progress.readingCountToday == 0 -> 1
            else -> progress.readingCountToday
        }
    }


    /** Passage id to the number of questions answered right on the best try. */
    suspend fun scores(): Map<String, Int> = appPreferences.courseProgress.get().readingScores

    suspend fun saveScore(passageId: String, correct: Int) {
        appPreferences.markStudiedToday()
        val progress = appPreferences.courseProgress.get()
        val best = max(progress.readingScores[passageId] ?: 0, correct)
        val today = currentStudyDate(appPreferences, timeUtils).toString()
        // A passage read again the same day doesn't count twice.
        val isNewToday = progress.lastReadingDate != today || passageId !in progress.readingScores
        val countToday = when {
            progress.lastReadingDate != today -> 1
            isNewToday -> progress.readingCountToday.coerceAtLeast(1) + 1
            else -> progress.readingCountToday.coerceAtLeast(1)
        }
        appPreferences.courseProgress.set(
            progress.copy(
                readingScores = progress.readingScores + (passageId to best),
                lastReadingDate = today,
                readingCountToday = countToday
            )
        )
        changes.notifyChanged()
    }

    /** The easiest unread passage at or below the level being studied now. */
    suspend fun next(levels: List<LevelProgress>, current: JlptLevel): Pair<JlptLevel, ReadingPassage>? {
        val read = scores()
        return levels.map { it.level }
            .filter { it.number >= current.number }
            .firstNotNullOfOrNull { level ->
                content.reading(level).firstOrNull { it.id !in read }?.let { level to it }
            }
    }

}
