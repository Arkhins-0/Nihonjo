package com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_passage

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.snapshots.SnapshotStateList
import kotlinx.coroutines.flow.StateFlow
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.ReadingPassage

interface ReadingPassageScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>
        fun load(passageId: String)
        fun selectAnswer(question: Int, choice: Int)
        fun checkAnswers()
    }

    sealed interface ScreenState {

        data object Loading : ScreenState

        data class Loaded(
            val level: JlptLevel,
            val passage: ReadingPassage,
            /** The choice picked for each question, null while unanswered. */
            val answers: SnapshotStateList<Int?>,
            /** Once checked, answers are locked and the right ones are shown. */
            val checked: MutableState<Boolean>
        ) : ScreenState {

            val allAnswered: Boolean get() = answers.none { it == null }

            val correctCount: Int
                get() = passage.questions.indices.count { answers[it] == passage.questions[it].answer }

        }

        data object NotFound : ScreenState

    }

}
