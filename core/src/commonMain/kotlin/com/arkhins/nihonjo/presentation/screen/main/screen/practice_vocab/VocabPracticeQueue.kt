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
import com.arkhins.nihonjo.core.srs.VocabPracticeType
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.BasePracticeQueue
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswers
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeQueue
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.MutableVocabReviewState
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
            srsCard = srsCardRepository.get(srsCardKey) ?: firstCard(),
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

    /** A word already met on flashcards starts its reading or writing card past the one-minute step. */
    private suspend fun VocabPracticeQueueItemDescriptor.firstCard() =
        if (this !is VocabPracticeQueueItemDescriptor.Flashcard &&
            srsCardRepository.get(VocabPracticeType.Flashcard.toSrsKey(cardId))?.lastReview != null
        ) srsScheduler.startedCard() else srsScheduler.newCard()

    override fun createSummaryItem(queueItem: VocabPracticeQueueItem, totalReviews: Deferred<Int>): VocabSummaryItem {
        return getSummaryItemUseCase(queueItem, totalReviews)
    }

    override fun getLoadingState(): VocabPracticeQueueState = VocabPracticeQueueState.Loading

    /**
     * New words are taught first. In the reading and writing practices a word already met on
     * flashcards is known, so it is asked straight away.
     */
    override suspend fun teachesFirst(item: VocabPracticeQueueItem): Boolean = when (item.descriptor) {
        is VocabPracticeQueueItemDescriptor.Flashcard -> true
        else -> srsCardRepository.get(VocabPracticeType.Flashcard.toSrsKey(item.descriptor.cardId))?.lastReview == null
    }

    override suspend fun getReviewState(
        item: VocabPracticeQueueItem,
        answers: PracticeAnswers,
        isLesson: Boolean
    ): VocabPracticeQueueState {
        val state = when {
            // The reading and writing practices teach with the word's flashcard: word, reading and meaning.
            isLesson && item.descriptor !is VocabPracticeQueueItemDescriptor.Flashcard -> getFlashcardReviewStateUseCase(
                VocabPracticeQueueItemDescriptor.Flashcard(
                    cardId = item.descriptor.cardId,
                    deckId = item.descriptor.deckId,
                    translationInFont = false
                )
            ).toReviewState(coroutineScope)

            else -> item.data.await().toReviewState(coroutineScope)
        }
        if (isLesson && state is MutableVocabReviewState.Flashcard) {
            // A lesson is the card with its answer already in view.
            state.isLesson = true
            state.showAnswer.value = true
        }
        return VocabPracticeQueueState.Review(
            progress = getProgress(),
            state = state,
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