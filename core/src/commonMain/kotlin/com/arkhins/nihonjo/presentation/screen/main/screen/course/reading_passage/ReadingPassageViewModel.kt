package com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_passage

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.course.ReadingProgressManager
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_passage.ReadingPassageScreenContract.ScreenState

class ReadingPassageViewModel(
    private val viewModelScope: CoroutineScope,
    private val content: CourseContentRepository,
    private val readingProgress: ReadingProgressManager
) : ReadingPassageScreenContract.ViewModel {

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)
    override val state: StateFlow<ScreenState> = _state

    override fun load(passageId: String) {
        // Answers already picked survive leaving and returning to the screen.
        if (_state.value != ScreenState.Loading) return
        viewModelScope.launch {
            val found = content.findReading(passageId)
            _state.value = if (found == null) ScreenState.NotFound else ScreenState.Loaded(
                level = found.first,
                passage = found.second,
                answers = mutableStateListOf<Int?>().apply { repeat(found.second.questions.size) { add(null) } },
                checked = mutableStateOf(false)
            )
        }
    }

    override fun selectAnswer(question: Int, choice: Int) {
        val loaded = _state.value as? ScreenState.Loaded ?: return
        if (loaded.checked.value) return
        loaded.answers[question] = choice
    }

    override fun checkAnswers() {
        val loaded = _state.value as? ScreenState.Loaded ?: return
        if (loaded.checked.value || !loaded.allAnswered) return
        loaded.checked.value = true
        viewModelScope.launch { readingProgress.saveScore(loaded.passage.id, loaded.correctCount) }
    }

}
