package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.vocab_dashboard

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.vocab_dashboard.use_case.DefaultMergeVocabDecksUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.vocab_dashboard.use_case.DefaultSubscribeOnDashboardVocabDecksUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.vocab_dashboard.use_case.DefaultUpdateVocabDecksOrderUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.vocab_dashboard.use_case.MergeVocabDecksUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.vocab_dashboard.use_case.SubscribeOnDashboardVocabDecksUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.vocab_dashboard.use_case.UpdateVocabDecksOrderUseCase

val vocabDashboardScreenModule = module {

    multiplatformViewModel<VocabDashboardScreenContract.ViewModel> {
        VocabDashboardViewModel(
            viewModelScope = it.component1(),
            subscribeOnDashboardVocabDecksUseCase = get(),
            mergeVocabDecksUseCase = get(),
            updateDecksOrderUseCase = get(),
            preferencesRepository = get(),
            analyticsManager = get()
        )
    }

    factory<SubscribeOnDashboardVocabDecksUseCase> {
        DefaultSubscribeOnDashboardVocabDecksUseCase(
            vocabSrsManager = get(),
            timeUtils = get(),
            courseManager = get()
        )
    }

    factory<MergeVocabDecksUseCase> {
        DefaultMergeVocabDecksUseCase(
            repository = get()
        )
    }

    factory<UpdateVocabDecksOrderUseCase> {
        DefaultUpdateVocabDecksOrderUseCase(
            appPreferences = get(),
            practiceRepository = get()
        )
    }

}