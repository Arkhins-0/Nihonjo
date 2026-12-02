package com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.use_case.DefaultGetDeckPickerCategoriesUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.use_case.GetDeckPickerCategoriesUseCase

val deckPickerScreenModule = module {

    factory<GetDeckPickerCategoriesUseCase> {
        DefaultGetDeckPickerCategoriesUseCase(appDataRepository = get())
    }

    multiplatformViewModel<DeckPickerScreenContract.ViewModel> {
        DeckPickerViewModel(
            viewModelScope = it.component1(),
            getDeckPickerCategoriesUseCase = get()
        )
    }

}