package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case

import com.arkhins.nihonjo.core.VocabCardResolver
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.app_data.data.formattedVocabReading
import com.arkhins.nihonjo.core.app_data.data.toFurigana
import com.arkhins.nihonjo.core.app_data.data.withoutAnnotations
import com.arkhins.nihonjo.core.course.CourseWordForms
import com.arkhins.nihonjo.core.stroke_evaluator.DefaultKanjiStrokeEvaluator
import com.arkhins.nihonjo.core.toInfoScreenData
import com.arkhins.nihonjo.presentation.common.ui.kanji.parseKanjiStrokes
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.CharacterWriterConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.CharacterWriterData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor

interface GetVocabPracticeWritingDataUseCase {
    suspend operator fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.Writing
    ): VocabPracticeItemData.Writing
}

class DefaultGetVocabPracticeWritingDataUseCase(
    private val vocabCardResolver: VocabCardResolver,
    private val appDataRepository: AppDataRepository,
    private val courseWordForms: CourseWordForms
) : GetVocabPracticeWritingDataUseCase {

    override suspend fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.Writing
    ): VocabPracticeItemData.Writing {
        val card = vocabCardResolver.resolveUserCard(descriptor.cardId)
        val strokeEvaluator = DefaultKanjiStrokeEvaluator()

        val letters: String
        val summaryReading: FuriganaString

        // A course word whose kanji aren't all met yet is written in kana until they are.
        val kanaForNow = courseWordForms.load()?.isKanaForNow(descriptor.deckId, card.kanjiReading) == true

        when {
            kanaForNow -> {
                letters = card.kanaReading
                summaryReading = card.kanaReading.toFurigana()
            }

            card.furigana != null -> {
                letters = card.furigana.withoutAnnotations()
                summaryReading = card.furigana
            }

            card.kanjiReading != null -> {
                letters = card.kanjiReading
                summaryReading = formattedVocabReading(
                    kanaReading = card.kanaReading,
                    kanjiReading = card.kanjiReading
                )
            }

            else -> {
                letters = card.kanaReading
                summaryReading = card.kanaReading.toFurigana()
            }
        }

        val writerData = letters
            .map { it.toString() }
            .map { character ->
                val strokes = appDataRepository.getStrokes(character)

                val characterWriterData = when {
                    strokes.isEmpty() -> null
                    else -> CharacterWriterData(
                        character = character,
                        strokeEvaluator = strokeEvaluator,
                        strokes = parseKanjiStrokes(strokes),
                        configuration = CharacterWriterConfiguration.CharacterInput
                    )
                }
                character to characterWriterData
            }

        return VocabPracticeItemData.Writing(
            meaning = card.meaning,
            summaryReading = summaryReading,
            writerData = writerData,
            vocabReference = card.toInfoScreenData(),
            showKanaReading = descriptor.showKanaReading,
            kanaReading = card.kanaReading
        )
    }

}