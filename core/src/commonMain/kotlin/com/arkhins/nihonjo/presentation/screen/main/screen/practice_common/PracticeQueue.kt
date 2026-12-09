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
import kotlinx.datetime.Instant
import com.arkhins.nihonjo.core.analytics.AnalyticsManager
import com.arkhins.nihonjo.core.debounceFirst
import com.arkhins.nihonjo.core.srs.SrsAnswers
import com.arkhins.nihonjo.core.srs.SrsCard
import com.arkhins.nihonjo.core.srs.SrsCardKey
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.srs.SrsScheduler
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryItem
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import kotlin.math.min
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days


interface PracticeQueue<State, Descriptor> {

    val state: StateFlow<State>

    suspend fun initialize(items: List<Descriptor>)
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
) : PracticeQueue<State, Descriptor>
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

    override suspend fun initialize(items: List<Descriptor>) {
        practiceStartInstant = timeUtils.now()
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

        srsCardRepository.update(item.srsCardKey, answer.srsAnswer.card)
        saveReviewHistory(item, answer, instant, reviewDuration)
        reviewReporter.reportReview(updatedItem, answer, reviewDuration)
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
