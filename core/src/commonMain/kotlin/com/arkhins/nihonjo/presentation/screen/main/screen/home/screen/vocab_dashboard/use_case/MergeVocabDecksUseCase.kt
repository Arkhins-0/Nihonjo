package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.vocab_dashboard.use_case

import com.arkhins.nihonjo.core.user_data.database.VocabPracticeRepository
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.DecksMergeRequestData

interface MergeVocabDecksUseCase {
    suspend operator fun invoke(data: DecksMergeRequestData)
}

class DefaultMergeVocabDecksUseCase(
    private val repository: VocabPracticeRepository
) : MergeVocabDecksUseCase {

    override suspend operator fun invoke(data: DecksMergeRequestData) {
        repository.mergeDecks(data.title, data.deckIds)
    }

}