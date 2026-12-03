package com.arkhins.nihonjo.presentation.screen.main.screen.info

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.info.use_case.InfoLoadLetterStateUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.info.use_case.InfoLoadVocabStateUseCase

val infoScreenModule = module {

    factory<InfoScreenContract.LoadLetterStateUseCase> {
        InfoLoadLetterStateUseCase(
            appDataRepository = get(),
            characterClassifier = get(),
            analyticsManager = get()
        )
    }

    factory<InfoScreenContract.LoadVocabStateUseCase> {
        InfoLoadVocabStateUseCase(
            appDataRepository = get()
        )
    }

    multiplatformViewModel<InfoScreenContract.ViewModel> {
        InfoScreenViewModel(
            viewModelScope = it.component1(),
            screenData = it.component2(),
            loadLetterStateUseCase = get(),
            loadVocabStateUseCase = get(),
            analyticsManager = get(),
            studyMemory = get()
        )
    }

}