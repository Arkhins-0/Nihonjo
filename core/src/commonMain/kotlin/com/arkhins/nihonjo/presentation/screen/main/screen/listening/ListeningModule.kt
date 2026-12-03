package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import org.koin.dsl.module
import com.arkhins.nihonjo.core.listening.ListeningBuilder
import com.arkhins.nihonjo.core.listening.ListeningRecordings
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.presentation.multiplatformViewModel

/** The Listening section: building its drills, and its two screens. */
val listeningModule = module {

    factory {
        val speech = get<JapaneseSpeech>()
        val recordings = get<ListeningRecordings>()
        ListeningBuilder(
            pools = get(),
            content = get(),
            voice = { speech.availability.value == SpeechAvailability.Ready },
            recorded = { recordings.find(it) != null }
        )
    }

    multiplatformViewModel<ListeningHomeScreenContract.ViewModel> {
        ListeningHomeViewModel(
            viewModelScope = it.component1(),
            appPreferences = get(),
            speech = get(),
            content = get(),
            recordings = get()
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
