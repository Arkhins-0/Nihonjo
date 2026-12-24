package com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list

import kotlinx.coroutines.flow.StateFlow
import com.arkhins.nihonjo.core.course.JlptLevel

interface ReadingListScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>
        fun load(level: JlptLevel)
    }

    sealed interface ScreenState {

        data object Loading : ScreenState

        data class Loaded(
            val level: JlptLevel,
            val items: List<ReadingListItem>
        ) : ScreenState {
            val readCount: Int = items.count { it.bestScore != null }
        }

    }

    data class ReadingListItem(
        val id: String,
        val title: String,
        val kind: String,
        val questions: Int,
        /** Questions answered right on the best try; null until the passage has been read. */
        val bestScore: Int?,
        /** Of the passage's listed words, how many aren't studied yet; null when no course runs. */
        val newWords: Int? = null,
        /** Why the course hasn't opened it yet; null when it can be read. */
        val locked: String? = null
    )

}
