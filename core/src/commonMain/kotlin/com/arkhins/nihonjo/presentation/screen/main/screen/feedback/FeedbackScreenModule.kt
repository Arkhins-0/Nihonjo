package com.arkhins.nihonjo.presentation.screen.main.screen.feedback

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel

val feedbackScreenModule = module {

    multiplatformViewModel<FeedbackScreenContract.ViewModel> {
        FeedbackViewModel(
            viewModelScope = it.component1(),
            feedbackManager = get()
        )
    }

}