package com.arkhins.nihonjo.presentation.screen.main.screen.vocab_card

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel

val vocabCardScreenModule = module {

    multiplatformViewModel<VocabCardScreenContract.ViewModel> {
        VocabCardViewModel(
            viewModelScope = it.component1(),
            screenMode = it.component2(),
            suggestedVocabCardData = it.component3(),
            appDataRepository = get()
        )
    }

}