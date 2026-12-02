package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.vocab_dashboard

import com.arkhins.nihonjo.core.app_data.data.JapaneseWord

sealed interface VocabPracticePreviewState {
    object Loading : VocabPracticePreviewState
    data class Loaded(val words: List<JapaneseWord>) : VocabPracticePreviewState
}
