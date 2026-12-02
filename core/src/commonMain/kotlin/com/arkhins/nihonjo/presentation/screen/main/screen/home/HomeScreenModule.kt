package com.arkhins.nihonjo.presentation.screen.main.screen.home

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel

val homeScreenModule = module {

    multiplatformViewModel<HomeScreenContract.ViewModel> { parametersHolder ->
        HomeViewModel(
            viewModelScope = parametersHolder.component1(),
            appPreferences = get(),
            syncManager = get()
        )
    }

}