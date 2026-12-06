package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.course.ConfusionNotebook
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.GrammarReviewManager
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study.GrammarStudyScreenContract.ScreenState

class GrammarStudyViewModel(
    private val viewModelScope: CoroutineScope,
    private val courseManager: CourseManager,
    private val grammarReviews: GrammarReviewManager,
    private val notebook: ConfusionNotebook
) : GrammarStudyScreenContract.ViewModel {

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)
    override val state: StateFlow<ScreenState> = _state

    private var loadStarted = false

    override fun load(pointIds: List<String>?, lessonSeen: Boolean) {
        // A session in progress survives leaving and returning to the screen.
        if (loadStarted) return
        loadStarted = true
        viewModelScope.launch {
            val items = courseManager.grammarSession(pointIds)
            _state.value = if (items.isEmpty()) ScreenState.NothingToStudy
            else ScreenState.Studying(GrammarSession(items, skipLessons = lessonSeen))
        }
    }

    override fun onQuizShown(step: GrammarStep.Quiz) {
        session()?.onQuizShown(step)
    }

    override fun onAnswered(step: GrammarStep.Quiz, correct: Boolean, picked: Int?) {
        // A wrong choice goes into the confusion notebook with its reasons.
        val quiz = step.quiz
        if (!correct && picked != null && picked != quiz.answer && quiz.choices.isNotEmpty()) {
            viewModelScope.launch {
                notebook.record(
                    pointId = step.item.point.id,
                    level = step.item.level,
                    picked = quiz.choices.getOrNull(picked) ?: return@launch,
                    answer = quiz.choices.getOrNull(quiz.answer) ?: return@launch,
                    sentence = quiz.sentence.orEmpty(),
                    reason = quiz.reasons.getOrNull(picked),
                    why = quiz.why ?: quiz.reasons.getOrNull(quiz.answer)
                )
            }
        }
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
