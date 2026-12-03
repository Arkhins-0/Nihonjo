package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import com.arkhins.nihonjo.core.japanese.KanaReading
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeQueueProgress
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeReviewState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeSummaryItem
import kotlin.time.Duration

interface LetterPracticeScreenContract {

    companion object {
        const val EXAMPLES_LOAD_PAGE_SIZE = 40
        const val EXAMPLES_PRELOAD_DISTANCE = 20
    }

    interface Content {

        @Composable
        operator fun invoke(
            configuration: LetterPracticeScreenConfiguration,
            mainNavigationState: MainNavigationState,
            viewModel: ViewModel
        )

    }

    interface ViewModel {

        val state: State<ScreenState>

        fun initialize(configuration: LetterPracticeScreenConfiguration)
        fun configure()

        fun submitAnswer(answer: PracticeAnswer)
        fun completeLesson()
        fun speakKana(reading: KanaReading)
        fun finishPractice()

    }

    sealed interface ScreenState {

        object Loading : ScreenState

        data class Configuring(
            val configuration: LetterPracticeConfiguration
        ) : ScreenState

        data class Review(
            val practiceProgress: PracticeQueueProgress,
            val reviewState: LetterPracticeReviewState
        ) : ScreenState

        data class Summary(
            val duration: Duration,
            val accuracy: Float?,
            val items: List<LetterPracticeSummaryItem>,
        ) : ScreenState

    }

}