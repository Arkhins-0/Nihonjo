package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data

import kotlinx.coroutines.Deferred
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.SrsCard
import com.arkhins.nihonjo.core.srs.SrsCardKey
import com.arkhins.nihonjo.core.stroke_evaluator.KanjiStrokeEvaluator
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswers
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeQueueItem
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeQueueProgress
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeSummaryItem
import kotlin.time.Duration


sealed interface LetterPracticeQueueState {

    object Loading : LetterPracticeQueueState

    data class Review(
        val descriptor: LetterPracticeQueueItemDescriptor,
        val data: LetterPracticeItemData,
        val currentItemRepeat: Int,
        val progress: PracticeQueueProgress,
        val answers: PracticeAnswers,
        /** A new character's first showing: taught with everything visible, not graded. */
        val isLesson: Boolean = false
    ) : LetterPracticeQueueState

    data class Summary(
        val duration: Duration,
        val items: List<LetterPracticeSummaryItem>
    ) : LetterPracticeQueueState

}

sealed interface LetterPracticeQueueItemDescriptor {

    val character: String
    val practiceType: LetterPracticeType
    val deckId: Long
    val romajiReading: Boolean
    val layoutConfiguration: LetterPracticeLayoutConfiguration

    data class Writing(
        override val character: String,
        override val deckId: Long,
        override val romajiReading: Boolean,
        override val layoutConfiguration: LetterPracticeLayoutConfiguration.WritingLayoutConfiguration,
        val inputMode: WritingPracticeInputMode,
        val evaluator: KanjiStrokeEvaluator,
        val shouldStudy: Boolean,
        /** Never written before: taught in steps before its strokes are traced. */
        val isNew: Boolean = false
    ) : LetterPracticeQueueItemDescriptor {
        override val practiceType = LetterPracticeType.Writing
    }

    data class Reading(
        override val character: String,
        override val deckId: Long,
        override val romajiReading: Boolean,
        override val layoutConfiguration: LetterPracticeLayoutConfiguration.ReadingLayoutConfiguration
    ) : LetterPracticeQueueItemDescriptor {
        override val practiceType: LetterPracticeType = LetterPracticeType.Reading
    }

}

data class LetterPracticeQueueItem(
    val descriptor: LetterPracticeQueueItemDescriptor,
    override val srsCardKey: SrsCardKey,
    override val srsCard: SrsCard,
    override val deckId: Long,
    override val repeats: Int,
    override val totalMistakes: Int,
    override val data: Deferred<LetterPracticeItemData>
) : PracticeQueueItem<LetterPracticeQueueItem> {

    override fun copyWithCard(card: SrsCard) = copy(srsCard = card)

    override fun copyForRepeat(answer: PracticeAnswer): LetterPracticeQueueItem {
        return copy(
            srsCard = answer.srsAnswer.card,
            repeats = repeats + 1,
            totalMistakes = totalMistakes + answer.mistakes
        )
    }

}

sealed interface LetterPracticeSummaryItem : PracticeSummaryItem {

    val letter: String
    override val nextInterval: Duration

    data class Writing(
        override val letter: String,
        override val nextInterval: Duration,
        override val totalReviews: Deferred<Int>,
        val strokeCount: Int,
        val mistakes: Int
    ) : LetterPracticeSummaryItem

    data class Reading(
        override val letter: String,
        override val totalReviews: Deferred<Int>,
        override val nextInterval: Duration
    ) : LetterPracticeSummaryItem

}
