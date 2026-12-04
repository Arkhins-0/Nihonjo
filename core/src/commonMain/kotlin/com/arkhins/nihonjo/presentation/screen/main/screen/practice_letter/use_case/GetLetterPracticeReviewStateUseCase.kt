package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case

import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.CharacterWriterConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.DefaultCharacterWriterState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueItemDescriptor
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeReviewState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.WritingPracticeInputMode

interface GetLetterPracticeReviewStateUseCase {
    operator fun invoke(queueState: LetterPracticeQueueState.Review): LetterPracticeReviewState
}

class DefaultGetLetterPracticeReviewStateUseCase(
    private val characterWriterCoroutineScope: CoroutineScope
) : GetLetterPracticeReviewStateUseCase {

    override fun invoke(queueState: LetterPracticeQueueState.Review): LetterPracticeReviewState {
        return when (val descriptor = queueState.descriptor) {
            is LetterPracticeQueueItemDescriptor.Writing -> {
                val data = queueState.data as LetterPracticeItemData.WritingData
                LetterPracticeReviewState.Writing(
                    layout = descriptor.layoutConfiguration,
                    itemData = data,
                    answers = queueState.answers,
                    studyWriterState = when (
                        descriptor.shouldStudy && queueState.currentItemRepeat == 0
                    ) {
                        true -> DefaultCharacterWriterState(
                            coroutineScope = characterWriterCoroutineScope,
                            strokeEvaluator = descriptor.evaluator,
                            character = descriptor.character,
                            strokes = data.strokes,
                            configuration = CharacterWriterConfiguration.StrokeInput(isStudyMode = true)
                        )

                        false -> null
                    },
                    isLesson = descriptor.isNew && queueState.currentItemRepeat == 0,
                    reviewWriterState = DefaultCharacterWriterState(
                        coroutineScope = characterWriterCoroutineScope,
                        strokeEvaluator = descriptor.evaluator,
                        character = descriptor.character,
                        strokes = data.strokes,
                        configuration = when (descriptor.inputMode) {
                            WritingPracticeInputMode.Stroke -> {
                                CharacterWriterConfiguration.StrokeInput(isStudyMode = false)
                            }

                            WritingPracticeInputMode.Character -> CharacterWriterConfiguration.CharacterInput
                        }
                    )
                )
            }

            is LetterPracticeQueueItemDescriptor.Reading -> {
                LetterPracticeReviewState.Reading(
                    layout = descriptor.layoutConfiguration,
                    itemData = queueState.data as LetterPracticeItemData.ReadingData,
                    answers = queueState.answers,
                    // A lesson is the card with its answer already in view.
                    revealed = mutableStateOf(queueState.isLesson),
                    isLesson = queueState.isLesson
                )
            }
        }
    }
}