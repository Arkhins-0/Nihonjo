package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab

import androidx.compose.runtime.State
import kotlinx.coroutines.flow.StateFlow
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeConfigurationCardsSelectorState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeReviewState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabSummaryItem
import kotlin.time.Duration

interface VocabPracticeScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>

        fun initialize(configuration: VocabPracticeScreenConfiguration)
        fun configure()

        fun revealFlashcard()
        fun hideFlashcard()
        fun completeLesson()
        fun submitReadingPickerAnswer(answer: String)
        fun next(answer: PracticeAnswer)
        fun finishPractice()

    }

    sealed interface ScreenState {

        object Loading : ScreenState

        data class Configuration(
            val practiceType: ScreenVocabPracticeType,
            val cardsSelectorState: PracticeConfigurationCardsSelectorState,
            val flashcard: VocabPracticeConfiguration.Flashcard,
            val readingPicker: VocabPracticeConfiguration.ReadingPicker,
            val writing: VocabPracticeConfiguration.Writing
        ) : ScreenState

        data class Review(
            val state: State<VocabPracticeReviewState>
        ) : ScreenState

        data class Summary(
            val practiceDuration: Duration,
            val results: List<VocabSummaryItem>
        ) : ScreenState

    }

}