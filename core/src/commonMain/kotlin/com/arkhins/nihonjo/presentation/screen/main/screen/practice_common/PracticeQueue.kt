package com.arkhins.nihonjo.presentation.screen.main.screen.practice_common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import com.arkhins.nihonjo.core.course.studyDate
import com.arkhins.nihonjo.core.srs.fsrs.FsrsCardParams
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import com.arkhins.nihonjo.core.analytics.AnalyticsManager
import com.arkhins.nihonjo.core.debounceFirst
import com.arkhins.nihonjo.core.srs.SrsAnswers
import com.arkhins.nihonjo.core.srs.SrsCard
import com.arkhins.nihonjo.core.srs.SrsCardKey
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.srs.SrsScheduler
import com.arkhins.nihonjo.core.srs.ReviewSpreader
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryItem
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import kotlin.math.min
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days


interface PracticeQueue<State, Descriptor> {

    val state: StateFlow<State>

    /**
     * [refresher]: learning cards again that were already learned. Each one is taught first, and
     * nothing is saved, so their review schedule stays as it was.
     */
    suspend fun initialize(items: List<Descriptor>, refresher: Boolean = false)
    suspend fun submitAnswer(answer: PracticeAnswer)

    /** "Got it" on a lesson card: the card comes back as a question a few cards later. */
    suspend fun completeLesson()
    fun immediateFinish()

}

interface PracticeQueueItem<T : PracticeQueueItem<T>> {

    val srsCardKey: SrsCardKey
    val srsCard: SrsCard
    val deckId: Long
    val repeats: Int
    val totalMistakes: Int
    val data: Deferred<Any>

    fun copyForRepeat(answer: PracticeAnswer): T

    /** The same item with [card] as its SRS card. */
    fun copyWithCard(card: SrsCard): T

}

data class PracticeQueueProgress(
    val pending: Int,
    val repeats: Int,
    val completed: Int
)

interface PracticeSummaryItem {
    val totalReviews: Deferred<Int>
    val nextInterval: Duration
}

abstract class BasePracticeQueue<State, Descriptor, QueueItem, SummaryItem>(
    private val practiceScope: CoroutineScope,
    protected val timeUtils: TimeUtils,
    protected val srsScheduler: SrsScheduler,
    protected val srsCardRepository: SrsCardRepository,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    analyticsManager: AnalyticsManager
) : PracticeQueue<State, Descriptor>, KoinComponent
        where QueueItem : PracticeQueueItem<QueueItem>,
              SummaryItem : PracticeSummaryItem {

    protected open lateinit var queue: MutableList<QueueItem>
    protected val summaryItems = mutableMapOf<SrsCardKey, SummaryItem>()

    protected lateinit var practiceStartInstant: Instant
    private lateinit var currentReviewStartInstant: Instant

    /** A [PracticeAnswer], or [LessonDone] for "Got it" on a lesson card. */
    private val submittedAnswersChannel = Channel<Any>()

    /**
     * New cards that are taught before they are asked: each is first shown as a lesson with
     * everything visible, and leaves this set on "Got it". Nothing is saved for a lesson;
     * only the answer to the question that follows schedules the card.
     */
    private val lessonsPending = mutableSetOf<SrsCardKey>()

    private val appPreferences: PreferencesContract.AppPreferences by inject()

    /** Moves each review a little to a quieter day near it, so busy days don't pile up (one per session). */
    private val reviewSpreader: ReviewSpreader by inject()

    /**
     * The daily reset that ends the study day this session began on. A session that runs past
     * it (begun at 3:55, finished at 4:10) still counts wholly for the day it began: answers
     * after the reset are saved just before it, so they don't use up the new day's cards.
     */
    private var sessionDayEnd: Instant? = null
    private var answersMovedBack = 0

    /** Learning cards again: every card is taught first and no answer is saved. See [initialize]. */
    protected var refresher = false
        private set

    private val _state: MutableStateFlow<State> = MutableStateFlow(value = this.getLoadingState())
    override val state: StateFlow<State> = _state

    private val reviewReporter = PracticeReviewReporter(analyticsManager)

    init {
        submittedAnswersChannel.consumeAsFlow()
            .debounceFirst()
            .onEach { if (it is PracticeAnswer) handleAnswer(it) else handleLessonDone() }
            .launchIn(practiceScope)
    }

    /** Whether a new card of this kind opens as a lesson. Off unless a practice turns it on. */
    protected open suspend fun teachesFirst(item: QueueItem): Boolean = false

    /**
     * Whether a card already started opens as a lesson once more before it is asked, as a course
     * word learned in kana is taught again with its kanji. Off unless a practice turns it on.
     */
    protected open suspend fun teachesAgain(item: QueueItem): Boolean = false

    /** "Got it" was pressed on the lesson of [item]. */
    protected open suspend fun onLessonDone(item: QueueItem) {}

    protected abstract suspend fun Descriptor.toQueueItem(): QueueItem
    protected abstract fun createSummaryItem(
        queueItem: QueueItem,
        totalReviews: Deferred<Int>
    ): SummaryItem

    protected abstract fun getLoadingState(): State
    protected abstract suspend fun getReviewState(
        item: QueueItem,
        answers: PracticeAnswers,
        isLesson: Boolean
    ): State
    protected abstract fun getSummaryState(): State

    override suspend fun initialize(items: List<Descriptor>, refresher: Boolean) {
        this.refresher = refresher
        practiceStartInstant = timeUtils.now()
        sessionDayEnd = runCatching {
            val reset = appPreferences.dailyResetTime.get()
            val timeZone = TimeZone.currentSystemDefault()
            val day = practiceStartInstant.studyDate(reset, timeZone)
            LocalDateTime(day.plus(1, DateTimeUnit.DAY), reset).toInstant(timeZone)
        }.getOrNull()
        queue = items.map { it.toQueueItem() }.toMutableList()
        queue.filter { (it.srsCard.lastReview == null && teachesFirst(it)) || teachesAgain(it) }
            .forEach { lessonsPending.add(it.srsCardKey) }
        updateState()
    }

    override suspend fun submitAnswer(answer: PracticeAnswer) {
        submittedAnswersChannel.send(answer)
    }

    override suspend fun completeLesson() {
        submittedAnswersChannel.send(LessonDone)
    }

    override fun immediateFinish() {
        val isLoading = summaryItems.any { it.value.totalReviews.isCompleted.not() }
        if (isLoading) {
            _state.value = getLoadingState()
            practiceScope.launch {
                summaryItems.forEach { it.value.totalReviews.await() }
                _state.value = getSummaryState()
            }
        } else _state.value = getSummaryState()
    }

    protected fun getProgress(): PracticeQueueProgress {
        return PracticeQueueProgress(
            pending = queue.count { it.repeats == 0 },
            repeats = queue.count { it.repeats > 0 },
            completed = summaryItems.filter { it.value.nextInterval >= 1.days }.size
        )
    }

    private fun getAnswers(answers: SrsAnswers): PracticeAnswers {
        return PracticeAnswers(
            again = PracticeAnswer(answers.again),
            hard = PracticeAnswer(answers.hard),
            good = PracticeAnswer(answers.good),
            easy = PracticeAnswer(answers.easy)
        )
    }

    private suspend fun handleLessonDone() {
        val item = queue.firstOrNull() ?: return
        if (!lessonsPending.remove(item.srsCardKey)) return
        onLessonDone(item)
        // Met in the lesson, its first question skips the one-minute step: Again 5m, Hard 10m,
        // Good in days, as a kanji already written does.
        val taught = if (item.srsCard.lastReview == null) item.copyWithCard(srsScheduler.startedCard()) else item
        // A few cards later, so the answer has to be recalled rather than read off the lesson.
        queue.removeAt(0)
        queue.add(min(LESSON_TO_QUESTION_DISTANCE, queue.size), taught)
        updateState()
    }

    private suspend fun handleAnswer(answer: PracticeAnswer) {
        // A lesson can't be graded: only "Got it" moves on from it.
        if (queue.firstOrNull()?.srsCardKey in lessonsPending) return
        val item = queue.removeFirstOrNull() ?: return
        val updatedItem = item.copyForRepeat(answer)

        saveSummaryData(updatedItem)

        val instant = timeUtils.now()
        val reviewDuration = instant - currentReviewStartInstant

        if (answer.srsAnswer.card.interval < 1.days) {
            placeItemBackToQueue(updatedItem)
        }

        updateState()

        // A refresher leaves the schedule and the history as they were.
        if (refresher) return
        val countedAt = countedTime(instant)
        val answered = if (countedAt == instant) answer.srsAnswer.card else answer.srsAnswer.card.reviewedAt(countedAt)
        val card = reviewSpreader.spread(item.srsCardKey, answered, countedAt)
        srsCardRepository.update(item.srsCardKey, card)
        saveReviewHistory(item, answer, countedAt, reviewDuration)
        reviewReporter.reportReview(updatedItem, answer, reviewDuration)
    }

    /**
     * When an answer is counted: its own time, or, past the reset that ended the session's
     * study day, just before that reset (each a moment apart, as history keeps one answer per
     * card and moment). The schedule moves back by as much, which is only minutes.
     */
    private fun countedTime(instant: Instant): Instant {
        val end = sessionDayEnd ?: return instant
        if (instant < end) return instant
        answersMovedBack++
        return end - 1.minutes + (answersMovedBack % 59_000).milliseconds
    }

    /** The same answer, as if it were given at [time]. */
    private fun SrsCard.reviewedAt(time: Instant): SrsCard {
        val params = fsrsCard.params as? FsrsCardParams.Existing ?: return this
        return copy(fsrsCard = fsrsCard.copy(params = params.copy(reviewTime = time)))
    }

    private suspend fun updateState() {
        val item = queue.getOrNull(0)
        if (item == null) {
            immediateFinish()
        } else {
            if (!item.data.isCompleted) {
                _state.value = getLoadingState()
            }
            val time = timeUtils.now()
            val srsAnswers = srsScheduler.answers(item.srsCard, time)

            item.data.await()
            currentReviewStartInstant = timeUtils.now()

            _state.value = getReviewState(
                item = item,
                answers = getAnswers(srsAnswers),
                isLesson = item.srsCardKey in lessonsPending
            )

            queue.getOrNull(1)?.apply {
                data.start()
            }
        }
    }

    private fun placeItemBackToQueue(
        updatedQueueItem: QueueItem
    ) {
        val nextReviewTime = getExpectedReviewTime(updatedQueueItem.srsCard)
        val insertPosition = queue.asSequence()
            .map { getExpectedReviewTime(it.srsCard) }
            .indexOfFirst { nextReviewTime < it }
            .takeIf { it != -1 }
            ?.let {
                if (it == 0 && queue.size > 0) min(MIN_QUEUE_POSITION_SHIFT - 1, queue.size)
                else min(it, MAX_QUEUE_POSITION_SHIFT - 1)
            }
            ?: min(queue.size, MAX_QUEUE_POSITION_SHIFT - 1)

        queue.add(insertPosition, updatedQueueItem)
    }

    private fun getExpectedReviewTime(srsItem: SrsCard): Instant {
        return (srsItem.lastReview ?: Instant.DISTANT_PAST) + srsItem.interval
    }

    private fun saveSummaryData(queueItem: QueueItem) {
        val summaryItem = createSummaryItem(
            queueItem = queueItem,
            totalReviews = practiceScope.async {
                queueItem.srsCardKey.run {
                    reviewHistoryRepository.getTotalReviewCount(itemKey, practiceType)
                        .toInt()
                        .plus(1) // To count current review before its saved
                }
            }
        )
        summaryItems[queueItem.srsCardKey] = summaryItem
    }

    private suspend fun saveReviewHistory(
        queueItem: QueueItem,
        answer: PracticeAnswer,
        reviewStart: Instant,
        reviewDuration: Duration
    ) {
        val item = ReviewHistoryItem(
            key = queueItem.srsCardKey.itemKey,
            practiceType = queueItem.srsCardKey.practiceType,
            timestamp = reviewStart,
            duration = reviewDuration,
            grade = answer.srsAnswer.grade,
            mistakes = answer.mistakes,
            deckId = queueItem.deckId
        )
        reviewHistoryRepository.addReview(item)
    }


    companion object {
        private const val MIN_QUEUE_POSITION_SHIFT = 3
        private const val MAX_QUEUE_POSITION_SHIFT = 10

        /** How many cards come between a lesson and its first question. */
        private const val LESSON_TO_QUESTION_DISTANCE = 3
    }

    private object LessonDone

}

private class PracticeReviewReporter<T : PracticeQueueItem<*>>(
    private val analyticsManager: AnalyticsManager
) {

    fun reportReview(
        item: T,
        answer: PracticeAnswer,
        reviewDuration: Duration
    ) {
        analyticsManager.sendEvent("review") {
            put("key", item.srsCardKey.itemKey)
            put("practice_type", item.srsCardKey.practiceType)
            put("duration", reviewDuration.inWholeMilliseconds)
            put("mistakes", answer.mistakes)
            put("repeats", item.srsCard.fsrsCard.repeats)
            put("lapses", item.srsCard.fsrsCard.lapses)
        }
    }

}
