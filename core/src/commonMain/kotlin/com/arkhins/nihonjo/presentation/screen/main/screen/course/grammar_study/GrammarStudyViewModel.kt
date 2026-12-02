package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.GrammarReviewManager
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study.GrammarStudyScreenContract.ScreenState

class GrammarStudyViewModel(
    private val viewModelScope: CoroutineScope,
    private val courseManager: CourseManager,
    private val grammarReviews: GrammarReviewManager
) : GrammarStudyScreenContract.ViewModel {

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)
    override val state: StateFlow<ScreenState> = _state

    private var loadStarted = false

    override fun load(pointIds: List<String>?) {
        // A session in progress survives leaving and returning to the screen.
        if (loadStarted) return
        loadStarted = true
        viewModelScope.launch {
            val items = courseManager.grammarSession(pointIds)
            _state.value = if (items.isEmpty()) ScreenState.NothingToStudy
            else ScreenState.Studying(GrammarSession(items))
        }
    }

    override fun onQuizShown(step: GrammarStep.Quiz) {
        session()?.onQuizShown(step)
    }

    override fun onAnswered(step: GrammarStep.Quiz, correct: Boolean) {
        val result = session()?.onAnswered(step, correct) ?: return
        viewModelScope.launch {
            grammarReviews.record(result.pointId, result.correct, result.mistakes, result.duration)
        }
    }

    override fun next() {
        session()?.next()
    }

    private fun session(): GrammarSession? = (_state.value as? ScreenState.Studying)?.session

}
