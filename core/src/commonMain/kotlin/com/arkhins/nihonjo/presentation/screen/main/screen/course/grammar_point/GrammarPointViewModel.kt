package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_point

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_point.GrammarPointScreenContract.ScreenState

class GrammarPointViewModel(
    private val viewModelScope: CoroutineScope,
    private val content: CourseContentRepository
) : GrammarPointScreenContract.ViewModel {

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)
    override val state: StateFlow<ScreenState> = _state

    override fun load(pointId: String) {
        if (_state.value != ScreenState.Loading) return
        viewModelScope.launch {
            _state.value = content.findGrammar(pointId)
                ?.let { (level, point) -> ScreenState.Loaded(level, point) }
                ?: ScreenState.NotFound
        }
    }

}
