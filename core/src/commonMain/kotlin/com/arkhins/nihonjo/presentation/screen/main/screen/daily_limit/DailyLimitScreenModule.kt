package com.arkhins.nihonjo.presentation.screen.main.screen.daily_limit

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel

val dailyLimitScreenModule = module {

    multiplatformViewModel<DailyLimitScreenContract.ViewModel> {
        DailyLimitScreenViewModel(
            viewModelScope = it.component1(),
            dailyLimitManager = get(),
            analyticsManager = get()
        )
    }

}