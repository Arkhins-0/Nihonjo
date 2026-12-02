package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_point

import kotlinx.coroutines.flow.StateFlow
import com.arkhins.nihonjo.core.course.GrammarPoint
import com.arkhins.nihonjo.core.course.JlptLevel

interface GrammarPointScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>
        fun load(pointId: String)
    }

    sealed interface ScreenState {

        data object Loading : ScreenState

        data class Loaded(
            val level: JlptLevel,
            val point: GrammarPoint
        ) : ScreenState

        data object NotFound : ScreenState

    }

}
