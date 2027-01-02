package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import com.arkhins.nihonjo.core.RefreshableData
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.course.currentStudyDate
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.refreshableDataFlow
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.LetterSrsDeck
import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.srs.SrsCardData
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.LifecycleState
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsData
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.PracticeItemSummary
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.deckItemStatus
import kotlin.coroutines.CoroutineContext
import kotlin.time.measureTime

interface SubscribeOnDeckDetailsDataUseCase {
    operator fun invoke(
        configuration: DeckDetailsScreenConfiguration.LetterDeck,
        lifecycleState: StateFlow<LifecycleState>
    ): Flow<RefreshableData<DeckDetailsData.LetterDeckData>>
}

class DefaultSubscribeOnDeckDetailsDataUseCase(
    private val letterSrsManager: LetterSrsManager,
    private val appDataRepository: AppDataRepository,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val timeUtils: TimeUtils,
    private val coroutineContext: CoroutineContext = Dispatchers.IO
) : SubscribeOnDeckDetailsDataUseCase {

    override operator fun invoke(
        configuration: DeckDetailsScreenConfiguration.LetterDeck,
        lifecycleState: StateFlow<LifecycleState>,
    ): Flow<RefreshableData<DeckDetailsData.LetterDeckData>> {
        val deckId = configuration.deckId
        return refreshableDataFlow(
            dataChangeFlow = letterSrsManager.dataChangeFlow,
            lifecycleState = lifecycleState,
            valueProvider = {
                var data: DeckDetailsData.LetterDeckData
                val timeToRefreshData = measureTime { data = getUpdatedData(deckId) }
                Logger.d("timeToRefreshData[$timeToRefreshData]")
                data
            }
        )
    }

    private suspend fun getUpdatedData(
        deckId: Long
    ): DeckDetailsData.LetterDeckData = withContext(coroutineContext) {
        Logger.logMethod()

        val deck: LetterSrsDeck
        val writingMap: Map<String, SrsCardData>
        val readingMap: Map<String, SrsCardData>

        val timeToGetDeckInfo = measureTime {
            deck = letterSrsManager.getDeck(deckId)
            writingMap = deck.progressMap.getValue(LetterPracticeType.Writing).itemsData
            readingMap = deck.progressMap.getValue(LetterPracticeType.Reading).itemsData
        }
        Logger.d("timeToGetDeckInfo[$timeToGetDeckInfo]")

        val timeZone = TimeZone.currentSystemDefault()
        val today = currentStudyDate(appPreferences, timeUtils)

        val items = deck.items.mapIndexed { index, character ->

            val writingCardData = writingMap.getValue(character)
            // One status on both tabs (see deckItemStatus). The first review card of a kanji
            // comes the day after it was written, as in the course.
            val shownStatus = deckItemStatus(
                learn = writingCardData.status,
                review = readingMap.getValue(character).status,
                firstReviewWaits = writingCardData.firstReviewSrsDate != today
            )
            val writingSummary = PracticeItemSummary(
                firstReviewDate = writingCardData.firstReview?.toLocalDateTime(timeZone),
                lastReviewDate = writingCardData.lastReview?.toLocalDateTime(timeZone),
                expectedReviewDate = writingCardData.expectedReviewDate,
                lapses = writingCardData.lapses,
                repeats = writingCardData.repeats,
                srsItemStatus = shownStatus
            )

            val readingCardData = readingMap.getValue(character)
            val readingSummary = PracticeItemSummary(
                firstReviewDate = readingCardData.firstReview?.toLocalDateTime(timeZone),
                lastReviewDate = readingCardData.lastReview?.toLocalDateTime(timeZone),
                expectedReviewDate = readingCardData.expectedReviewDate,
                lapses = readingCardData.lapses,
                repeats = readingCardData.repeats,
                srsItemStatus = shownStatus
            )

            DeckDetailsItemData.LetterData(
                character = character,
                positionInPractice = index,
                frequency = appDataRepository.getData(character)?.frequency,
                summaryMap = mapOf(
                    ScreenLetterPracticeType.Writing to writingSummary,
                    ScreenLetterPracticeType.Reading to readingSummary
                )
            )
        }

        DeckDetailsData.LetterDeckData(
            deckTitle = deck.title,
            items = items,
            sharableDeckData = items.joinToString("") { it.character }
        )

    }

}