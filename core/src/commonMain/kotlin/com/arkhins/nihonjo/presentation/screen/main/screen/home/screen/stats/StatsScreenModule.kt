package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.use_case.DefaultSubscribeOnStatsDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.use_case.SubscribeOnStatsDataUseCase

val statsScreenModule = module {

    multiplatformViewModel<StatsScreenContract.ViewModel> {
        StatsViewModel(
            viewModelScope = it.component1(),
            subscribeOnStatsDataUseCase = get(),
            analyticsManager = get()
        )
    }

    factory<SubscribeOnStatsDataUseCase> {
        DefaultSubscribeOnStatsDataUseCase(
            letterSrsManager = get(),
            reviewHistoryRepository = get(),
            timeUtils = get(),
            appPreferences = get(),
            srsCardRepository = get()
        )
    }

}