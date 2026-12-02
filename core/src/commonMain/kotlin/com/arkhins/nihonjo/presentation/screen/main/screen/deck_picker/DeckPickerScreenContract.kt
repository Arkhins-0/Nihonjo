package com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker

import kotlinx.coroutines.flow.StateFlow
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.data.DeckPickerCategory
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.data.DeckPickerScreenConfiguration

interface DeckPickerScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>
        fun loadData(configuration: DeckPickerScreenConfiguration)
    }

    sealed class ScreenState {

        object Loading : ScreenState()

        data class Loaded(
            val categories: List<DeckPickerCategory>
        ) : ScreenState()

    }

}

