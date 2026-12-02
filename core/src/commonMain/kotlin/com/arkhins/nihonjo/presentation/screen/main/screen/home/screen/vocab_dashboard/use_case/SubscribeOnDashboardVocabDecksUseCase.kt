package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.vocab_dashboard.use_case

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import com.arkhins.nihonjo.core.RefreshableData
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.refreshableDataFlow
import com.arkhins.nihonjo.core.srs.VocabSrsDeckProgress
import com.arkhins.nihonjo.core.srs.VocabSrsManager
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.presentation.LifecycleState
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.VocabDeckDashboardItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.VocabDeckStudyProgress

interface SubscribeOnDashboardVocabDecksUseCase {
    operator fun invoke(
        lifecycleState: StateFlow<LifecycleState>
    ): Flow<RefreshableData<VocabDashboardScreenData>>
}

data class VocabDashboardScreenData(
    val decks: List<VocabDeckDashboardItem>,
    val dailyLimitEnabled: Boolean
)

class DefaultSubscribeOnDashboardVocabDecksUseCase(
    private val vocabSrsManager: VocabSrsManager,
    private val timeUtils: TimeUtils,
    private val courseManager: CourseManager
) : SubscribeOnDashboardVocabDecksUseCase {

    override fun invoke(
        lifecycleState: StateFlow<LifecycleState>
    ): Flow<RefreshableData<VocabDashboardScreenData>> {
        return refreshableDataFlow(
            dataChangeFlow = vocabSrsManager.dataChangeFlow,
            lifecycleState = lifecycleState,
            valueProvider = { getUpdatedDecks() }
        )
    }

    private suspend fun getUpdatedDecks(): VocabDashboardScreenData {
        Logger.logMethod()
        val decksData = vocabSrsManager.getDecks()
        val decks = decksData.decks
        val now = timeUtils.now()
        val locked = courseManager.lockedDecks().vocabDeckIds
        return VocabDashboardScreenData(
            decks = decks.map {
                VocabDeckDashboardItem(
                    deckId = it.id,
                    title = it.title,
                    position = it.position,
                    elapsedSinceLastReview = it.lastReview?.let { now.minus(it) },
                    studyProgress = it.progressMap
                        .map { (practiceType, srsProgress) ->
                            ScreenVocabPracticeType.from(practiceType) to srsProgress.toStudyProgress(it.id in locked)
                        }
                        .toMap()
                )
            },
            dailyLimitEnabled = decksData.dailyLimitEnabled
        )
    }

    /** A locked course deck offers its reviews but no new cards. */
    private fun VocabSrsDeckProgress.toStudyProgress(isLocked: Boolean): VocabDeckStudyProgress {
        return VocabDeckStudyProgress(
            all = itemsData.keys.toList(),
            completed = done,
            due = due,
            new = new,
            dailyNew = if (isLocked) emptyList() else dailyNew,
            dailyDue = dailyDue
        )
    }

}