package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list

import kotlinx.coroutines.flow.StateFlow
import com.arkhins.nihonjo.core.course.JlptLevel

interface GrammarListScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>
        fun load(level: JlptLevel)
    }

    sealed interface ScreenState {

        data object Loading : ScreenState

        data class Loaded(
            val level: JlptLevel,
            val items: List<GrammarListItem>
        ) : ScreenState {
            val startedCount: Int = items.count { it.started }
        }

    }

    data class GrammarListItem(
        val id: String,
        val pattern: String,
        val meaning: String,
        val started: Boolean
    )

}
