package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.RefreshableData
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.data.formattedVocabStringReading
import com.arkhins.nihonjo.core.course.CourseWordForms
import com.arkhins.nihonjo.core.logger.runWithTimeLog
import com.arkhins.nihonjo.core.refreshableDataFlow
import com.arkhins.nihonjo.core.srs.SrsItemStatus
import com.arkhins.nihonjo.core.srs.VocabSrsManager
import com.arkhins.nihonjo.core.user_data.database.VocabPracticeRepository
import com.arkhins.nihonjo.presentation.LifecycleState
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsData
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.deckItemStatus
import com.arkhins.nihonjo.vocab_card_missing_meaning
import kotlin.coroutines.CoroutineContext

interface SubscribeOnVocabDeckDetailsDataUseCase {
    operator fun invoke(
        configuration: DeckDetailsScreenConfiguration.VocabDeck,
        lifecycleState: StateFlow<LifecycleState>
    ): Flow<RefreshableData<DeckDetailsData.VocabDeckData>>
}

class DefaultSubscribeOnVocabDeckDetailsDataUseCase(
    private val vocabSrsManager: VocabSrsManager,
    private val vocabPracticeRepository: VocabPracticeRepository,
    private val appDataRepository: AppDataRepository,
    private val courseWordForms: CourseWordForms,
    private val coroutineContext: CoroutineContext = Dispatchers.IO
) : SubscribeOnVocabDeckDetailsDataUseCase {

    override operator fun invoke(
        configuration: DeckDetailsScreenConfiguration.VocabDeck,
        lifecycleState: StateFlow<LifecycleState>,
    ): Flow<RefreshableData<DeckDetailsData.VocabDeckData>> {
        return refreshableDataFlow(
            dataChangeFlow = merge(
                vocabSrsManager.dataChangeFlow,
                vocabPracticeRepository.changesFlow
            ),
            lifecycleState = lifecycleState,
            valueProvider = {
                runWithTimeLog("vocabDeckData") { getUpdatedData(configuration) }
            }
        )
    }

    private suspend fun getUpdatedData(
        configuration: DeckDetailsScreenConfiguration.VocabDeck
    ): DeckDetailsData.VocabDeckData = withContext(coroutineContext) {
        val deckInfo = vocabSrsManager.getDeck(configuration.deckId)
        val vocabCards = vocabPracticeRepository.getAllCards()
            .associateBy { it.cardId }

        val deckCards = deckInfo.items.map { vocabCards.getValue(it) }
        val held = courseWordForms.heldWords()
        val wordsWithNoMeanings = deckCards.filter { it.data.meaning == null }
            .mapNotNull { it.data.dictionaryId }
            .toSet()

        val extraMeanings = appDataRepository.getWordSenses(wordsWithNoMeanings)
            .associateBy { it.wordId }

        DeckDetailsData.VocabDeckData(
            deckTitle = deckInfo.title,
            items = deckCards.mapIndexed { index, card ->
                val reading = card.data.run {
                    formattedVocabStringReading(kanaReading, kanjiReading)
                }

                val meaning = card.data.meaning
                    ?: card.data.dictionaryId?.let {
                        runCatching {
                            extraMeanings.getValue(it).getMatchingMeaning(
                                kanjiReading = card.data.kanjiReading,
                                kanaReading = card.data.kanaReading
                            )
                        }.getOrNull()
                    }
                    ?: getString(Res.string.vocab_card_missing_meaning)

                DeckDetailsItemData.VocabData(
                    reading = reading,
                    meaning = meaning,
                    card = card,
                    positionInPractice = index,
                    srsStatus = run {
                        val raw = ScreenVocabPracticeType.entries.associateWith {
                            deckInfo.progressMap.getValue(it.dataType).itemsData
                                .getValue(card.cardId).status
                        }
                        // One status on both tabs (see deckItemStatus). A learned word's first
                        // review waits once its flashcard has come due, as in the course. A course
                        // word waiting for a kanji has no review waiting: its quiz leaves it out.
                        val flashcard = raw.getValue(ScreenVocabPracticeType.Flashcard)
                        val shown = deckItemStatus(
                            learn = flashcard,
                            review = raw.getValue(ScreenVocabPracticeType.ReadingPicker),
                            firstReviewWaits = flashcard == SrsItemStatus.Review && card.cardId !in held
                        )
                        raw + mapOf(
                            ScreenVocabPracticeType.Flashcard to shown,
                            ScreenVocabPracticeType.ReadingPicker to shown
                        )
                    }
                )
            }
        )
    }

}