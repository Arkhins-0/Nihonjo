package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import org.koin.dsl.module
import com.arkhins.nihonjo.core.listening.ListeningBuilder
import com.arkhins.nihonjo.presentation.multiplatformViewModel

/** The Listening section: building its drills, and its two screens. */
val listeningModule = module {

    factory { ListeningBuilder(pools = get(), content = get()) }

    multiplatformViewModel<ListeningHomeScreenContract.ViewModel> {
        ListeningHomeViewModel(
            viewModelScope = it.component1(),
            appPreferences = get(),
            speech = get(),
            content = get()
        )
    }

    multiplatformViewModel<ListeningSessionScreenContract.ViewModel> {
        ListeningSessionViewModel(
            viewModelScope = it.component1(),
            builder = get(),
            speech = get(),
            mistakes = get(),
            appPreferences = get()
        )
    }

}
