package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import com.arkhins.nihonjo.core.analytics.AnalyticsManager
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.srs.SrsScheduler
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.BasePracticeQueue
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswers
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeQueue
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueItem
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueItemDescriptor
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeSummaryItem
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case.GetLetterPracticeQueueItemDataUseCase

typealias LetterPracticeQueue = PracticeQueue<LetterPracticeQueueState, LetterPracticeQueueItemDescriptor>
typealias BaseLetterPracticeQueue = BasePracticeQueue<LetterPracticeQueueState, LetterPracticeQueueItemDescriptor, LetterPracticeQueueItem, LetterPracticeSummaryItem>

class DefaultLetterPracticeQueue(
    private val coroutineScope: CoroutineScope,
    timeUtils: TimeUtils,
    srsCardRepository: SrsCardRepository,
    reviewHistoryRepository: ReviewHistoryRepository,
    srsScheduler: SrsScheduler,
    private val getQueueItemDataUseCase: GetLetterPracticeQueueItemDataUseCase,
    analyticsManager: AnalyticsManager
) : BaseLetterPracticeQueue(
    practiceScope = coroutineScope,
    timeUtils = timeUtils,
    srsScheduler = srsScheduler,
    srsCardRepository = srsCardRepository,
    reviewHistoryRepository = reviewHistoryRepository,
    analyticsManager = analyticsManager
), LetterPracticeQueue {

    override suspend fun LetterPracticeQueueItemDescriptor.toQueueItem(): LetterPracticeQueueItem {
        val srsCardKey = practiceType.toSrsKey(character)
        return LetterPracticeQueueItem(
            descriptor = this,
            srsCardKey = srsCardKey,
            srsCard = srsCardRepository.get(srsCardKey) ?: firstCard(),
            deckId = deckId,
            repeats = 0,
            totalMistakes = 0,
            data = coroutineScope.async(
                context = Dispatchers.IO,
                start = CoroutineStart.LAZY
            ) {
                getQueueItemDataUseCase(this@toQueueItem, coroutineScope)
            }
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun createSummaryItem(
        queueItem: LetterPracticeQueueItem,
        totalReviews: Deferred<Int>
    ): LetterPracticeSummaryItem {
        return when (val data = queueItem.data.getCompleted()) {
            is LetterPracticeItemData.WritingData -> {
                LetterPracticeSummaryItem.Writing(
                    letter = queueItem.descriptor.character,
                    nextInterval = queueItem.srsCard.interval,
                    totalReviews = totalReviews,
                    strokeCount = data.strokes.size,
                    mistakes = queueItem.totalMistakes,
                )
            }

            is LetterPracticeItemData.ReadingData -> {
                LetterPracticeSummaryItem.Reading(
                    letter = queueItem.descriptor.character,
                    totalReviews = totalReviews,
                    nextInterval = queueItem.srsCard.interval
                )
            }

            else -> error("Unsupported")
        }
    }

    /**
     * The first recognition card of a kanji or kana already written in its lesson is a review,
     * not a new card: it starts past the one-minute step (Again 5m, Hard 10m, Good days).
     */
    private suspend fun LetterPracticeQueueItemDescriptor.firstCard() =
        if (this is LetterPracticeQueueItemDescriptor.Reading &&
            srsCardRepository.get(LetterPracticeType.Writing.toSrsKey(character))?.lastReview != null
        ) srsScheduler.startedCard() else srsScheduler.newCard()

    override fun getLoadingState(): LetterPracticeQueueState {
        return LetterPracticeQueueState.Loading
    }

    /**
     * New kanji and kana on recognition cards are taught first, unless they were already
     * learned by writing them. Writing practice teaches a new character through its own
     * "Learn this kanji" step.
     */
    override suspend fun teachesFirst(item: LetterPracticeQueueItem): Boolean =
        item.descriptor is LetterPracticeQueueItemDescriptor.Reading &&
                srsCardRepository.get(LetterPracticeType.Writing.toSrsKey(item.descriptor.character))?.lastReview == null

    override suspend fun getReviewState(
        item: LetterPracticeQueueItem,
        answers: PracticeAnswers,
        isLesson: Boolean
    ): LetterPracticeQueueState {
        return LetterPracticeQueueState.Review(
            descriptor = item.descriptor,
            data = item.data.await(),
            currentItemRepeat = item.repeats,
            progress = getProgress(),
            answers = answers,
            isLesson = isLesson
        )
    }

    override fun getSummaryState(): LetterPracticeQueueState {
        val instant = timeUtils.now()
        return LetterPracticeQueueState.Summary(
            duration = instant - practiceStartInstant,
            items = summaryItems.values.toList()
        )
    }

}