package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.exam.ExamPool
import com.arkhins.nihonjo.core.listening.ListeningConfig
import com.arkhins.nihonjo.core.listening.ListeningDrill
import com.arkhins.nihonjo.core.listening.ListeningType
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePage
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseRow

// region Contract and view model

interface ListeningListScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>
        fun load(level: JlptLevel)
    }

    sealed interface ScreenState {

        data object Loading : ScreenState

        data class Loaded(val level: JlptLevel, val items: List<ListeningListItem>) : ScreenState {
            val doneCount: Int = items.count { it.done }
        }
    }

    data class ListeningListItem(
        val id: String,
        val situation: String,
        val typeTitle: String,
        val typeGlyph: String,
        val done: Boolean
    )
}

class ListeningListViewModel(
    private val viewModelScope: CoroutineScope,
    private val content: CourseContentRepository,
    private val courseManager: CourseManager
) : ListeningListScreenContract.ViewModel {

    private val _state = MutableStateFlow<ListeningListScreenContract.ScreenState>(ListeningListScreenContract.ScreenState.Loading)
    override val state: StateFlow<ListeningListScreenContract.ScreenState> = _state

    /** Runs again each time the list comes back on screen, so ticks follow what was just heard. */
    override fun load(level: JlptLevel) {
        viewModelScope.launch {
            val done = courseManager.listeningDoneIds()
            _state.value = ListeningListScreenContract.ScreenState.Loaded(
                level = level,
                items = content.listeningItems(level).map { item ->
                    val type = ListeningType.of(item.type)
                    ListeningListScreenContract.ListeningListItem(
                        id = item.id,
                        // Quick replies have no situation: their first line says what it is about.
                        situation = item.situationEn.ifBlank { item.lines.firstOrNull()?.en.orEmpty() }
                            .ifBlank { item.situation }.ifBlank { "Listening" },
                        typeTitle = type?.title ?: item.type,
                        typeGlyph = type?.let { typeGlyph(it) } ?: "聴",
                        done = item.id in done
                    )
                }
            )
        }
    }

    private fun typeGlyph(type: ListeningType): String = when (type) {
        ListeningType.Task -> "課"
        ListeningType.Point -> "要"
        ListeningType.Gist -> "概"
        ListeningType.Utterance -> "発"
        ListeningType.Reply -> "答"
        ListeningType.Integrated -> "総"
    }

}

// endregion

/** Every listening item of a level in order, ticked once heard through, opened one at a time. */
@Composable
fun ListeningListScreen(
    levelNumber: Int,
    mainNavigationState: MainNavigationState,
    viewModel: ListeningListScreenContract.ViewModel = getMultiplatformViewModel()
) {
    val level = JlptLevel.of(levelNumber)
    LaunchedEffect(Unit) { viewModel.load(level) }
    val loaded = viewModel.state.collectAsState().value as? ListeningListScreenContract.ScreenState.Loaded

    CoursePage(
        title = "${level.label} listening",
        subtitle = loaded?.let { "${it.doneCount} of ${it.items.size} done" },
        glyph = "聴",
        onBack = { mainNavigationState.navigateBack() }
    ) {
        when {
            loaded == null -> item { CourseLoading(Modifier.padding(top = 48.dp)) }

            loaded.items.isEmpty() -> item {
                Text(
                    text = "No listening for ${level.label} in this version yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp)
                )
            }

            else -> {
                item {
                    Text(
                        text = "A recording counts as done once you have answered all its questions. Open one to hear it again.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 32.dp, end = 32.dp, bottom = 8.dp)
                    )
                }
                items(loaded.items, key = { it.id }) { item ->
                    CourseRow(
                        title = item.situation,
                        description = item.typeTitle,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        glyph = item.typeGlyph,
                        tint = StudyTint.Dialogue,
                        onClick = {
                            mainNavigationState.navigate(
                                MainDestination.ListeningSession(
                                    ListeningConfig(
                                        drill = ListeningDrill.Point,
                                        levelNumber = level.number,
                                        questionCount = 1,
                                        pool = ExamPool.Studied,
                                        itemId = item.id
                                    )
                                )
                            )
                        },
                        trailing = {
                            Icon(
                                imageVector = if (item.done) Icons.Rounded.Check else Icons.Rounded.ChevronRight,
                                contentDescription = if (item.done) "Done" else null,
                                modifier = Modifier.size(24.dp),
                                tint = StudyTint.Dialogue.color
                            )
                        }
                    )
                }
            }
        }
    }
}
