package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.course.GrammarReviewManager
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list.GrammarListScreenContract.GrammarListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list.GrammarListScreenContract.ScreenState

class GrammarListViewModel(
    private val viewModelScope: CoroutineScope,
    private val content: CourseContentRepository,
    private val grammarReviews: GrammarReviewManager
) : GrammarListScreenContract.ViewModel {

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)
    override val state: StateFlow<ScreenState> = _state

    /** Runs again each time the list comes back on screen, so ticks follow what was just practised. */
    override fun load(level: JlptLevel) {
        viewModelScope.launch {
            val started = grammarReviews.learnedIds()
            _state.value = ScreenState.Loaded(
                level = level,
                items = content.grammar(level).map {
                    GrammarListItem(
                        id = it.id,
                        pattern = stripFuriganaMarkup(it.pattern),
                        meaning = it.meaning,
                        started = it.id in started
                    )
                }
            )
        }
    }

}
