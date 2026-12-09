package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case

import com.arkhins.nihonjo.core.VocabCardResolver
import com.arkhins.nihonjo.core.course.CourseWordForms
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesNewCardsOrder
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.VocabPracticeScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeCardConfigurationData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration

interface GetVocabPracticeQueueDataUseCase {
    suspend operator fun invoke(
        configuration: VocabPracticeScreenConfiguration,
        configuratedState: ScreenState.Configuration
    ): List<VocabPracticeQueueItemDescriptor>
}

class DefaultGetVocabPracticeQueueDataUseCase(
    private val srsCardRepository: SrsCardRepository,
    private val vocabCardResolver: VocabCardResolver,
    private val courseWordForms: CourseWordForms
) : GetVocabPracticeQueueDataUseCase {

    override suspend fun invoke(
        configuration: VocabPracticeScreenConfiguration,
        configuratedState: ScreenState.Configuration
    ): List<VocabPracticeQueueItemDescriptor> {
        // The reading picker asks how a word's kanji are read: a course word still learned in
        // kana (a kanji of it not met yet) waits for it until its kanji are met.
        val view = if (configuratedState.practiceType == ScreenVocabPracticeType.ReadingPicker) courseWordForms.load()
        else null
        val cards = if (view == null) configuration.cards else {
            val userCards = vocabCardResolver.cardsCache.await()
            configuration.cards.filterNot { card ->
                view.isKanaForNow(card.deckId, userCards[card.cardId]?.data?.kanjiReading)
            }
        }
        return cards
            .let {
                val srsCardCache = srsCardRepository.getAll()
                val defaultCardsOrder = cards.map {
                    val srsKey = configuration.practiceType.dataType.toSrsKey(it.cardId)
                    VocabPracticeCardConfigurationData(
                        cardId = it.cardId,
                        deckId = it.deckId,
                        srsCardKey = srsKey,
                        isNew = srsCardCache.contains(srsKey).not()
                    )
                }

                val newCards = defaultCardsOrder.filter { it.isNew }
                val nonNewCards = defaultCardsOrder.filterNot { it.isNew }

                val selectorState = configuratedState.cardsSelectorState
                val shuffle = selectorState.shuffle.value
                val newCardsOrder = selectorState.newCardsOrder.value

                fun <T> List<T>.withShuffleApplied(): List<T> =
                    if (shuffle) shuffled() else this

                // A course session teaches its new words in the course's order (kana-only
                // words first, then words whose kanji are known) and shuffles only the reviews.
                if (configuration.startAtOnce) newCards + nonNewCards.shuffled()
                else when (newCardsOrder) {
                    PreferencesNewCardsOrder.First -> newCards.withShuffleApplied()
                        .plus(nonNewCards.withShuffleApplied())

                    PreferencesNewCardsOrder.Last -> nonNewCards.withShuffleApplied()
                        .plus(newCards.withShuffleApplied())

                    PreferencesNewCardsOrder.Mixed -> defaultCardsOrder.withShuffleApplied()
                }
            }
            .take(configuratedState.cardsSelectorState.selectedCountIntState.value)
            .asSequence()
            .map { (wordId, deckId) ->
                when (configuratedState.practiceType) {
                    ScreenVocabPracticeType.Flashcard -> {
                        VocabPracticeQueueItemDescriptor.Flashcard(
                            cardId = wordId,
                            deckId = deckId,
                            translationInFont = configuratedState.flashcard.translationInFront.value
                        )
                    }

                    ScreenVocabPracticeType.ReadingPicker -> {
                        VocabPracticeQueueItemDescriptor.ReadingPicker(
                            cardId = wordId,
                            deckId = deckId,
                            showMeaning = configuratedState.readingPicker.showMeaning.value
                        )
                    }

                    ScreenVocabPracticeType.Writing -> {
                        VocabPracticeQueueItemDescriptor.Writing(
                            cardId = wordId,
                            deckId = deckId,
                            showKanaReading = configuratedState.writing.showKanaReading.value
                        )
                    }
                }
            }
            .toList()
    }

}