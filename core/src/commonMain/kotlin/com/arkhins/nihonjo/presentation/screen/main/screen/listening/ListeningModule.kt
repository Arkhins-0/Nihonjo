package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import org.koin.dsl.module
import com.arkhins.nihonjo.core.listening.ListeningBuilder
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.presentation.multiplatformViewModel

/** The Listening section: building its drills, and its two screens. */
val listeningModule = module {

    factory {
        val speech = get<JapaneseSpeech>()
        ListeningBuilder(
            pools = get(),
            content = get(),
            voice = { speech.availability.value == SpeechAvailability.Ready }
        )
    }

    multiplatformViewModel<ListeningHomeScreenContract.ViewModel> {
        ListeningHomeViewModel(
            viewModelScope = it.component1(),
            appPreferences = get(),
            speech = get(),
            content = get(),
            courseManager = get()
        )
    }

    multiplatformViewModel<ListeningListScreenContract.ViewModel> {
        ListeningListViewModel(
            viewModelScope = it.component1(),
            content = get(),
            courseManager = get()
        )
    }

    multiplatformViewModel<ListeningSessionScreenContract.ViewModel> {
        ListeningSessionViewModel(
            viewModelScope = it.component1(),
            builder = get(),
            speech = get(),
            mistakes = get(),
            appPreferences = get(),
            courseManager = get()
        )
    }

}
