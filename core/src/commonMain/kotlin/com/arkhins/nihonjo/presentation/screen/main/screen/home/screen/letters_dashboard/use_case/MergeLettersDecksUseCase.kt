package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard.use_case

import com.arkhins.nihonjo.core.user_data.database.LetterPracticeRepository
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.DecksMergeRequestData
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard.LettersDashboardScreenContract

class MergeLettersDecksUseCase(
    private val repository: LetterPracticeRepository
) : LettersDashboardScreenContract.MergeDecksUseCase {

    override suspend operator fun invoke(data: DecksMergeRequestData) {
        repository.createDeckAndMerge(data.title, data.deckIds)
    }

}