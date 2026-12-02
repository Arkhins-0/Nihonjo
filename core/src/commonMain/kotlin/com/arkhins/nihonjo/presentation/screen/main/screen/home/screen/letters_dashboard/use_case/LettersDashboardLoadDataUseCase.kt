package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard.use_case

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import com.arkhins.nihonjo.core.RefreshableData
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.refreshableDataFlow
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.LetterSrsDeckProgress
import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.presentation.LifecycleState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.LetterDeckDashboardItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.LetterDeckStudyProgress
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard.LettersDashboardScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard.LettersDashboardScreenData

class LettersDashboardLoadDataUseCase(
    private val srsManager: LetterSrsManager,
    private val timeUtils: TimeUtils,
    private val courseManager: CourseManager
) : LettersDashboardScreenContract.LoadDataUseCase {

    override fun load(
        lifecycleState: StateFlow<LifecycleState>
    ): Flow<RefreshableData<LettersDashboardScreenData>> {
        return refreshableDataFlow(
            dataChangeFlow = srsManager.dataChangeFlow,
            lifecycleState = lifecycleState,
            valueProvider = { getUpdatedScreenData() }
        )
    }

    private suspend fun getUpdatedScreenData(): LettersDashboardScreenData {
        Logger.logMethod()
        val srsDecksData = srsManager.getDecks()
        val currentInstant = timeUtils.now()
        val locked = courseManager.lockedDecks().letterDeckIds
        return LettersDashboardScreenData(
            items = srsDecksData.decks.map { deck ->
                val isLocked = deck.id in locked
                val writingProgress = deck.progressMap
                    .getValue(LetterPracticeType.Writing)
                    .toPracticeStudyProgress(isLocked)
                val readingProgress = deck.progressMap
                    .getValue(LetterPracticeType.Reading)
                    .toPracticeStudyProgress(isLocked)
                LetterDeckDashboardItem(
                    deckId = deck.id,
                    title = deck.title,
                    position = deck.position,
                    elapsedSinceLastReview = deck.lastReview?.let { currentInstant - it },
                    writingProgress = writingProgress,
                    readingProgress = readingProgress
                )
            },
            dailyLimitEnabled = srsDecksData.dailyLimitEnabled
        )
    }

    /** A locked course deck offers its reviews but no new cards. */
    private fun LetterSrsDeckProgress.toPracticeStudyProgress(isLocked: Boolean): LetterDeckStudyProgress {
        return LetterDeckStudyProgress(
            all = itemsData.keys.toList(),
            completed = done,
            due = due,
            new = new,
            dailyNew = if (isLocked) emptyList() else dailyNew,
            dailyDue = dailyDue
        )
    }

}
