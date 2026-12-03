package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case

import com.arkhins.nihonjo.core.VocabCardResolver
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.data.formattedVocabReading
import com.arkhins.nihonjo.core.app_data.data.toFurigana
import com.arkhins.nihonjo.core.app_data.data.withEmptyFurigana
import com.arkhins.nihonjo.core.course.KnownKanji
import com.arkhins.nihonjo.core.course.unmetKanjiParts
import com.arkhins.nihonjo.core.toInfoScreenData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabExampleSentence
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor

interface GetVocabPracticeFlashcardDataUseCase {
    suspend operator fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.Flashcard
    ): VocabPracticeItemData.Flashcard
}

class DefaultGetVocabPracticeFlashcardDataUseCase(
    private val vocabCardResolver: VocabCardResolver,
    private val appDataRepository: AppDataRepository,
    private val knownKanji: KnownKanji
) : GetVocabPracticeFlashcardDataUseCase {

    override suspend fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.Flashcard
    ): VocabPracticeItemData.Flashcard {
        val card = vocabCardResolver.resolveUserCard(descriptor.cardId)
        val revealedReading = card.run {
            formattedVocabReading(kanaReading, kanjiReading, furigana)
        }
        val hiddenReading = card.furigana?.withEmptyFurigana()
            ?: card.kanjiReading?.toFurigana()
            ?: card.kanaReading.toFurigana()

        val sentence = appDataRepository.getSentencesWithText(
            text = card.kanjiReading ?: card.kanaReading,
            limit = 1
        ).firstOrNull()

        // While the course runs, kanji not met yet keep their furigana on the question side,
        // so the word and its sentence can always be read.
        val known = knownKanji.get()

        return VocabPracticeItemData.Flashcard(
            reading = revealedReading,
            readingHelp = revealedReading.unmetKanjiParts(known),
            hiddenReading = hiddenReading,
            meaning = card.meaning,
            exampleSentence = sentence?.let {
                VocabExampleSentence(
                    text = it.value,
                    it.furigana,
                    translation = it.translation,
                    help = it.furigana.unmetKanjiParts(known)
                )
            },
            showMeaningInFront = descriptor.translationInFont,
            vocabReference = card.toInfoScreenData()
        )
    }

}