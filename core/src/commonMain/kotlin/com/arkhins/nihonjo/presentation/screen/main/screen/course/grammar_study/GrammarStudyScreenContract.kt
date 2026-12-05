package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study

import kotlinx.coroutines.flow.StateFlow

interface GrammarStudyScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>

        /** Today's grammar, or exactly [pointIds] when given. */
        fun load(pointIds: List<String>?)

        fun onQuizShown(step: GrammarStep.Quiz)
        /** [picked] is the choice tapped, or null for an ordering question. */
        fun onAnswered(step: GrammarStep.Quiz, correct: Boolean, picked: Int?)
        fun next()
    }

    sealed interface ScreenState {

        data object Loading : ScreenState

        /** Nothing is due and today's new points are done. */
        data object NothingToStudy : ScreenState

        /** [session] holds the steps; it is finished when it has no current step. */
        data class Studying(
            val session: GrammarSession
        ) : ScreenState

    }

}
