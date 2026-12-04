package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import com.arkhins.nihonjo.core.srs.SrsCardKey
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesNewCardsOrder
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeConfigurationCardsSelectorState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.WritingPracticeHintMode
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.toScreenType

interface GetLetterPracticeConfigurationUseCase {
    suspend operator fun invoke(
        configuration: LetterPracticeScreenConfiguration
    ): LetterPracticeConfiguration
}

data class LetterPracticeCardConfigurationData(
    val letter: String,
    val deckId: Long,
    val srsCardKey: SrsCardKey,
    val isNew: Boolean
)

class DefaultGetLetterPracticeConfigurationUseCase(
    private val practicePreferences: PreferencesContract.PracticePreferences,
    private val srsCardRepository: SrsCardRepository
) : GetLetterPracticeConfigurationUseCase {

    override suspend fun invoke(configuration: LetterPracticeScreenConfiguration): LetterPracticeConfiguration {
        val srsCardCache = srsCardRepository.getAll()

        val defaultCardsOrder = configuration.cards.toList().map {
            val srsKey = configuration.practiceType.dataType.toSrsKey(it.letter)
            LetterPracticeCardConfigurationData(
                letter = it.letter,
                deckId = it.deckId,
                srsCardKey = srsKey,
                isNew = srsCardCache.contains(srsKey).not()
            )
        }

        val newCards = defaultCardsOrder.filter { it.isNew }
        val nonNewCards = defaultCardsOrder.filterNot { it.isNew }

        val selectorState = PracticeConfigurationCardsSelectorState(
            cardsCount = configuration.cards.size,
            shuffle = mutableStateOf(practicePreferences.shuffle.get()),
            newCardsOrder = mutableStateOf(practicePreferences.newCardsOrder.get())
        )

        val unfilteredResultCardsList = derivedStateOf {
            val shuffle = selectorState.shuffle.value
            val newCardsOrder = selectorState.newCardsOrder.value

            fun <T> List<T>.withShuffleApplied(): List<T> =
                if (shuffle) shuffled() else this

            // A course session teaches its new characters in the course's order (kana in
            // their usual order) and shuffles only the reviews.
            if (configuration.startAtOnce) newCards + nonNewCards.shuffled()
            else when (newCardsOrder) {
                PreferencesNewCardsOrder.First -> newCards.withShuffleApplied()
                    .plus(nonNewCards.withShuffleApplied())

                PreferencesNewCardsOrder.Last -> nonNewCards.withShuffleApplied()
                    .plus(newCards.withShuffleApplied())

                PreferencesNewCardsOrder.Mixed -> defaultCardsOrder.withShuffleApplied()
            }
        }

        return when (configuration.practiceType) {
            ScreenLetterPracticeType.Writing -> {
                LetterPracticeConfiguration.Writing(
                    selectorState = selectorState,
                    unfilteredResultCardsList = unfilteredResultCardsList,
                    noTranslationsLayout = mutableStateOf(practicePreferences.noTranslationLayout.get()),
                    leftHandedMode = mutableStateOf(practicePreferences.leftHandMode.get()),
                    useRomajiForKanaWords = mutableStateOf(practicePreferences.writingRomajiInsteadOfKanaWords.get()),
                    inputMode = mutableStateOf(
                        practicePreferences.writingInputMethod.get().toScreenType()
                    ),
                    hintMode = mutableStateOf(practicePreferences.writingHintMode.get().toScreenType()),
                    altStrokeEvaluatorEnabled = mutableStateOf(practicePreferences.altStrokeEvaluator.get())
                )
            }

            ScreenLetterPracticeType.Reading -> {
                LetterPracticeConfiguration.Reading(
                    selectorState = selectorState,
                    unfilteredResultCardsList = unfilteredResultCardsList,
                    useRomajiForKanaWords = mutableStateOf(practicePreferences.readingRomajiFuriganaForKanaWords.get())
                )
            }
        }
    }

}