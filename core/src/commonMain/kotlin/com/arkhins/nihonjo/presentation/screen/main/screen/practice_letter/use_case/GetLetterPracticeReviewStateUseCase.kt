package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case

import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlin.random.Random
import com.arkhins.nihonjo.core.exam.KanjiLookalikes
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.CharacterWriterConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.DefaultCharacterWriterState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueItemDescriptor
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeReviewState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.WritingPracticeInputMode

/** Of the kanji written in review, this share is asked as "write from the picture" (where the kanji has one). */
private const val PICTURE_SHARE = 40

/** Of the kanji flashcards with look-alikes, this share is asked as "spot the twin". */
private const val TWIN_SHARE = 30

/** The kanji among the ones it is mixed up with, for some reviews of a kanji that has look-alikes. */
internal fun twinsOf(data: LetterPracticeItemData.ReadingData, random: Random = Random.Default): List<String> {
    val kanji = data as? LetterPracticeItemData.KanjiReadingData ?: return emptyList()
    if (kanji.meanings.isEmpty() || random.nextInt(100) >= TWIN_SHARE) return emptyList()
    val character = kanji.character.singleOrNull() ?: return emptyList()
    val alike = KanjiLookalikes.of(character).take(3).map { it.toString() }
    return if (alike.size < 2) emptyList() else (alike + kanji.character).shuffled(random)
}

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
                    fromPicture = !descriptor.isNew && data is LetterPracticeItemData.KanjiWritingData &&
                            Random.nextInt(100) < PICTURE_SHARE,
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
                val data = queueState.data as LetterPracticeItemData.ReadingData
                LetterPracticeReviewState.Reading(
                    layout = descriptor.layoutConfiguration,
                    itemData = data,
                    answers = queueState.answers,
                    // A lesson is the card with its answer already in view.
                    revealed = mutableStateOf(queueState.isLesson),
                    isLesson = queueState.isLesson,
                    twins = if (queueState.isLesson) emptyList() else twinsOf(data)
                )
            }
        }
    }
}