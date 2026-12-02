package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard.use_case

import com.arkhins.nihonjo.core.user_data.database.LetterPracticeRepository
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.DecksSortRequestData
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard.LettersDashboardScreenContract

class LettersDashboardUpdateSortUseCase(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val practiceRepository: LetterPracticeRepository
) : LettersDashboardScreenContract.UpdateSortUseCase {

    override suspend fun update(data: DecksSortRequestData) {
        appPreferences.letterDashboardSortByTime.set(data.sortByTime)
        practiceRepository.updateDeckPositions(
            deckIdToPositionMap = data.reorderedList.reversed()
                .mapIndexed { index, item -> item.deckId to index }
                .toMap()
        )
    }

}