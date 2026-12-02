package com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.use_case

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.japanese.CharacterClassification
import com.arkhins.nihonjo.core.japanese.dakutenHiraganaReadings
import com.arkhins.nihonjo.core.japanese.hiraganaReadings
import com.arkhins.nihonjo.core.japanese.hiraganaToKatakana
import com.arkhins.nihonjo.core.user_data.database.LetterPracticeRepository
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.DeckEditScreenConfiguration

interface LoadDeckEditLetterDataUseCase {

    suspend operator fun invoke(
        configuration: DeckEditScreenConfiguration.LetterDeck
    ): DeckEditLetterData

}

data class DeckEditLetterData(
    val title: String?,
    val characters: List<String>
)

class DefaultLoadDeckEditLetterDataUseCase(
    private val letterPracticeRepository: LetterPracticeRepository,
    private val appDataRepository: AppDataRepository
) : LoadDeckEditLetterDataUseCase {

    override suspend operator fun invoke(
        configuration: DeckEditScreenConfiguration.LetterDeck
    ): DeckEditLetterData = withContext(Dispatchers.IO) {
        when (configuration) {

            is DeckEditScreenConfiguration.LetterDeck.CreateNew -> {
                DeckEditLetterData(null, emptyList())
            }

            is DeckEditScreenConfiguration.LetterDeck.CreateDerived -> {
                val characters = when (val classification = configuration.classification) {
                    CharacterClassification.Kana.Hiragana -> {
                        (hiraganaReadings.toList() + dakutenHiraganaReadings.toList()).map {
                            it.first.toString()
                        }
                    }

                    CharacterClassification.Kana.Katakana -> {
                        (hiraganaReadings.toList() + dakutenHiraganaReadings.toList()).map {
                            hiraganaToKatakana(it.first).toString()
                        }
                    }

                    else -> {
                        classification as CharacterClassification.DBDefined
                        appDataRepository.getKanjiForClassification(
                            classification = classification.dbValue
                        )
                    }
                }

                DeckEditLetterData(
                    title = configuration.title,
                    characters = characters
                )
            }

            is DeckEditScreenConfiguration.LetterDeck.Edit -> {
                val deck = letterPracticeRepository.getDeck(configuration.letterDeckId)
                val characters =
                    letterPracticeRepository.getDeckCharacters(configuration.letterDeckId)
                DeckEditLetterData(
                    title = deck.name,
                    characters = characters
                )
            }

        }

    }

}