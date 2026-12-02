package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import com.arkhins.nihonjo.core.analytics.AnalyticsManager
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.srs.SrsScheduler
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.BasePracticeQueue
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswers
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeQueue
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItem
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabSummaryItem
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeFlashcardDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeReadingDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeSummaryItemUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeWritingDataUseCase

typealias VocabPracticeQueue = PracticeQueue<VocabPracticeQueueState, VocabPracticeQueueItemDescriptor>

private typealias BaseVocabPracticeQueue =
        BasePracticeQueue<VocabPracticeQueueState, VocabPracticeQueueItemDescriptor, VocabPracticeQueueItem, VocabSummaryItem>

class DefaultVocabPracticeQueue(
    private val coroutineScope: CoroutineScope,
    timeUtils: TimeUtils,
    srsCardRepository: SrsCardRepository,
    srsScheduler: SrsScheduler,
    private val getFlashcardReviewStateUseCase: GetVocabPracticeFlashcardDataUseCase,
    private val getReadingReviewStateUseCase: GetVocabPracticeReadingDataUseCase,
    private val getWritingReviewStateUseCase: GetVocabPracticeWritingDataUseCase,
    private val getSummaryItemUseCase: GetVocabPracticeSummaryItemUseCase,
    reviewHistoryRepository: ReviewHistoryRepository,
    analyticsManager: AnalyticsManager
) : BaseVocabPracticeQueue(
    practiceScope = coroutineScope,
    timeUtils = timeUtils,
    srsCardRepository = srsCardRepository,
    reviewHistoryRepository = reviewHistoryRepository,
    srsScheduler = srsScheduler,
    analyticsManager = analyticsManager
), VocabPracticeQueue {

    override suspend fun VocabPracticeQueueItemDescriptor.toQueueItem(): VocabPracticeQueueItem {
        val srsCardKey = practiceType.dataType.toSrsKey(cardId)
        return VocabPracticeQueueItem(
            descriptor = this,
            srsCardKey = srsCardKey,
            srsCard = srsCardRepository.get(srsCardKey) ?: srsScheduler.newCard(),
            deckId = deckId,
            repeats = 0,
            totalMistakes = 0,
            data = coroutineScope.async(Dispatchers.IO, start = CoroutineStart.LAZY) {
                when (this@toQueueItem) {
                    is VocabPracticeQueueItemDescriptor.Flashcard -> {
                        getFlashcardReviewStateUseCase(this@toQueueItem)
                    }

                    is VocabPracticeQueueItemDescriptor.ReadingPicker -> {
                        getReadingReviewStateUseCase(this@toQueueItem)
                    }

                    is VocabPracticeQueueItemDescriptor.Writing -> {
                        getWritingReviewStateUseCase(this@toQueueItem)
                    }
                }
            }
        )
    }

    override fun createSummaryItem(queueItem: VocabPracticeQueueItem, totalReviews: Deferred<Int>): VocabSummaryItem {
        return getSummaryItemUseCase(queueItem, totalReviews)
    }

    override fun getLoadingState(): VocabPracticeQueueState = VocabPracticeQueueState.Loading

    override suspend fun getReviewState(
        item: VocabPracticeQueueItem,
        answers: PracticeAnswers
    ): VocabPracticeQueueState {
        return VocabPracticeQueueState.Review(
            progress = getProgress(),
            state = item.data.await().toReviewState(coroutineScope),
            answers = answers
        )
    }

    override fun getSummaryState(): VocabPracticeQueueState {
        return VocabPracticeQueueState.Summary(
            duration = timeUtils.now() - practiceStartInstant,
            items = summaryItems.values.toList()
        )
    }

}