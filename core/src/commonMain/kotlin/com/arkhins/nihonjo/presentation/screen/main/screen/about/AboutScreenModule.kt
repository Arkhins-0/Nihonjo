package com.arkhins.nihonjo.presentation.screen.main.screen.about

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel

val aboutScreenModule = module {

    multiplatformViewModel<AboutScreenContract.ViewModel> {
        AboutScreenViewModel(analyticsManager = get())
    }

}