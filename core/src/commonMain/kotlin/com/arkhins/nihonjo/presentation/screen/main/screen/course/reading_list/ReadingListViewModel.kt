package com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.ReadingProgressManager
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list.ReadingListScreenContract.ReadingListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list.ReadingListScreenContract.ScreenState

class ReadingListViewModel(
    private val viewModelScope: CoroutineScope,
    private val content: CourseContentRepository,
    private val readingProgress: ReadingProgressManager
) : ReadingListScreenContract.ViewModel {

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)
    override val state: StateFlow<ScreenState> = _state

    /** Runs again each time the list comes back on screen, so scores follow what was just read. */
    override fun load(level: JlptLevel) {
        viewModelScope.launch {
            val scores = readingProgress.scores()
            _state.value = ScreenState.Loaded(
                level = level,
                items = content.reading(level).map {
                    ReadingListItem(
                        id = it.id,
                        title = stripFuriganaMarkup(it.title),
                        kind = it.kind,
                        questions = it.questions.size,
                        bestScore = scores[it.id]
                    )
                }
            )
        }
    }

}
