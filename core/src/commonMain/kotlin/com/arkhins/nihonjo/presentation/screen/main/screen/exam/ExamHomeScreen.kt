package com.arkhins.nihonjo.presentation.screen.main.screen.exam

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.exam.ExamAttempt
import com.arkhins.nihonjo.core.exam.ExamConfig
import com.arkhins.nihonjo.core.exam.ExamHistoryManager
import com.arkhins.nihonjo.core.exam.ExamPool
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.core.exam.MockShape
import com.arkhins.nihonjo.core.exam.PassMark
import com.arkhins.nihonjo.presentation.common.InvertedButton
import com.arkhins.nihonjo.presentation.common.PullUpSheet
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialRow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.courseChipColors
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.courseFormat

// region Contract and view model

interface ExamHomeScreenContract {
    interface ViewModel {
        val history: StateFlow<List<ExamAttempt>?>
        fun load()
    }
}

class ExamHomeViewModel(
    private val viewModelScope: CoroutineScope,
    private val historyManager: ExamHistoryManager
) : ExamHomeScreenContract.ViewModel {

    private val _history = MutableStateFlow<List<ExamAttempt>?>(null)
    override val history: StateFlow<List<ExamAttempt>?> = _history

    init {
        // A finished test adds to the list while this page waits underneath.
        historyManager.changesFlow
            .onEach { _history.value = historyManager.history().attempts }
            .launchIn(viewModelScope)
    }

    override fun load() {
        viewModelScope.launch { _history.value = historyManager.history().attempts }
    }
}

// endregion

/** The Exam page: a mock exam per JLPT level, a custom test, and past results. */
@Composable
fun ExamHomeScreen(
    mainNavigationState: MainNavigationState,
    viewModel: ExamHomeScreenContract.ViewModel = getMultiplatformViewModel()
) {
    LaunchedEffect(Unit) { viewModel.load() }
    val history by viewModel.history.collectAsState()

    var mockLevel by remember { mutableStateOf<JlptLevel?>(null) }
    var showCustom by remember { mutableStateOf(false) }
    val start: (ExamConfig) -> Unit = { config ->
        mockLevel = null
        showCustom = false
        mainNavigationState.navigate(MainDestination.ExamSession(config))
    }

    mockLevel?.let { level -> MockSheet(level, onDismiss = { mockLevel = null }, onStart = start) }
    if (showCustom) CustomTestSheet(onDismiss = { showCustom = false }, onStart = start)

    EditorialPage(
        title = "Exam",
        glyph = "試",
        eyebrow = "Test what you know",
        onBack = { mainNavigationState.navigateBack() }
    ) {

        EditorialSection("Mock exam", "模試")
        EditorialNote(
            "A shorter test laid out like the JLPT: vocabulary, grammar and reading, timed. " +
                    "You get a score, a percentage and an estimated pass or fail."
        )
        JlptLevel.entries.forEach { level ->
            EditorialRow(
                glyph = level.label,
                title = "${level.label} mock exam",
                detail = "Vocabulary, grammar and reading · ${MockShape.minutes(level)} min",
                onClick = { mockLevel = level }
            )
        }

        EditorialSection("Custom test", "自作")
        EditorialRow(
            glyph = "選",
            title = "Build a test",
            detail = "Pick the level, the parts, how many questions and a timer",
            onClick = { showCustom = true }
        )

        EditorialSection("History", "記録")
        val attempts = history
        when {
            attempts == null -> Unit
            attempts.isEmpty() -> EditorialNote("Your finished tests show here, newest first.")
            else -> attempts.forEach { attempt -> AttemptRow(attempt) }
        }
    }
}

@Composable
private fun AttemptRow(attempt: ExamAttempt) {
    val date = Instant.fromEpochMilliseconds(attempt.finishedAt)
        .toLocalDateTime(TimeZone.currentSystemDefault()).date.courseFormat()
    EditorialRow(
        glyph = JlptLevel.of(attempt.levelNumber).label,
        title = "${attempt.title} · ${attempt.percent}%",
        detail = "${attempt.correct}/${attempt.total} · ${if (attempt.passed) "Passed" else "Not passed"} · $date",
        state = if (attempt.passed) TileState.Done else TileState.Open,
        trailing = { EditorialChip(if (attempt.passed) "Pass" else "Fail", emphasis = attempt.passed) }
    )
}

@Composable
private fun MockSheet(level: JlptLevel, onDismiss: () -> Unit, onStart: (ExamConfig) -> Unit) {
    PullUpSheet(onDismiss = onDismiss, title = "${level.label} mock exam") {
        val body = MaterialTheme.typography.bodyLarge
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Text(
            "${MockShape.vocabulary} vocabulary questions, ${MockShape.grammar} grammar questions " +
                    "and ${MockShape.readingPassages} reading passages, in ${MockShape.minutes(level)} minutes.",
            style = body, color = muted
        )
        Text(
            "Nothing is marked until you finish. You can go back, change answers and flag questions. " +
                    "The pass mark is an estimate: about ${PassMark.total(level, mock = true)}% overall " +
                    "and ${PassMark.sectionMinimum}% in each part.",
            style = body, color = muted
        )
        InvertedButton(
            onClick = { onStart(ExamConfig.mock(level)) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text("Start the exam") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomTestSheet(onDismiss: () -> Unit, onStart: (ExamConfig) -> Unit) {
    var level by remember { mutableStateOf(JlptLevel.N5) }
    val sections = remember { mutableStateListOf(*ExamSection.entries.toTypedArray()) }
    var count by remember { mutableStateOf(20) }
    var minutes by remember { mutableStateOf<Int?>(null) }
    var pool by remember { mutableStateOf(ExamPool.Syllabus) }

    PullUpSheet(onDismiss = onDismiss, title = "Custom test") {

        SetupLabel("Level")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JlptLevel.entries.forEach { option ->
                FilterChip(
                    selected = level == option, onClick = { level = option },
                    label = { Text(option.label) }, colors = courseChipColors()
                )
            }
        }

        SetupLabel("Parts")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExamSection.entries.forEach { section ->
                val on = section in sections
                FilterChip(
                    selected = on,
                    // At least one part stays on.
                    onClick = { if (on) { if (sections.size > 1) sections.remove(section) } else sections.add(section) },
                    label = { Text(section.label) }, colors = courseChipColors()
                )
            }
        }

        SetupLabel("Questions")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(10, 20, 30, 50).forEach { option ->
                FilterChip(
                    selected = count == option, onClick = { count = option },
                    label = { Text("$option") }, colors = courseChipColors()
                )
            }
        }

        SetupLabel("Timer")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf<Int?>(null, 10, 20, 30, 45).forEach { option ->
                FilterChip(
                    selected = minutes == option, onClick = { minutes = option },
                    label = { Text(option?.let { "$it min" } ?: "Off") }, colors = courseChipColors()
                )
            }
        }

        SetupLabel("Questions from")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExamPool.entries.forEach { option ->
                FilterChip(
                    selected = pool == option, onClick = { pool = option },
                    label = { Text(option.label) }, colors = courseChipColors()
                )
            }
        }
        Text(pool.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        InvertedButton(
            onClick = {
                onStart(
                    ExamConfig(
                        mock = false,
                        levelNumber = level.number,
                        sections = ExamSection.entries.filter { it in sections },
                        questionCount = count,
                        minutes = minutes,
                        pool = pool
                    )
                )
            },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text("Start the test") }
    }
}

@Composable
private fun SetupLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp)
    )
}
