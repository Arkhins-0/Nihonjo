package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.use_case.DefaultSubscribeOnGeneralDashboardScreenDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.use_case.SubscribeOnGeneralDashboardScreenDataUseCase

val generalDashboardScreenModule = module {

    factory<SubscribeOnGeneralDashboardScreenDataUseCase> {
        DefaultSubscribeOnGeneralDashboardScreenDataUseCase(
            letterSrsManager = get(),
            vocabSrsManager = get(),
            preferencesRepository = get(),
            reviewHistoryRepository = get(),
            timeUtils = get(),
            courseManager = get()
        )
    }

    multiplatformViewModel<GeneralDashboardScreenContract.ViewModel> {
        GeneralDashboardViewModel(
            viewModelScope = it.component1(),
            subscribeOnScreenDataUseCase = get()
        )
    }

}