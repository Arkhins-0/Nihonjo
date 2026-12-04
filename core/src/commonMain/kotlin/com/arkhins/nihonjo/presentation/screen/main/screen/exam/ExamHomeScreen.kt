package com.arkhins.nihonjo.presentation.screen.main.screen.exam

import kotlinx.datetime.Clock
import kotlinx.coroutines.delay
import com.arkhins.nihonjo.core.exam.InProgressExam
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.arkhins.nihonjo.core.listening.ListeningRecordings
import com.arkhins.nihonjo.core.listening.PackState
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import org.koin.compose.koinInject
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
        val inProgress: StateFlow<InProgressExam?>
        fun load()
    }
}

class ExamHomeViewModel(
    private val viewModelScope: CoroutineScope,
    private val historyManager: ExamHistoryManager
) : ExamHomeScreenContract.ViewModel {

    private val _history = MutableStateFlow<List<ExamAttempt>?>(null)
    override val history: StateFlow<List<ExamAttempt>?> = _history

    private val _inProgress = MutableStateFlow<InProgressExam?>(null)
    override val inProgress: StateFlow<InProgressExam?> = _inProgress

    init {
        // A finished or started test changes the page while it waits underneath.
        historyManager.changesFlow
            .onEach { refresh() }
            .launchIn(viewModelScope)
    }

    override fun load() {
        viewModelScope.launch { refresh() }
    }

    private suspend fun refresh() {
        _history.value = historyManager.history().attempts
        _inProgress.value = historyManager.inProgress()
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
    val unfinished by viewModel.inProgress.collectAsState()
    // The unfinished test's timer runs on, so its "min left" line is refreshed while the page is open.
    var now by remember { mutableStateOf(Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(unfinished) {
        while (unfinished?.exam?.config?.minutes != null) {
            now = Clock.System.now().toEpochMilliseconds()
            delay(15_000)
        }
    }

    // The Listening part is spoken by the device's Japanese voice, or played from the level's
    // recorded voices. Where a level has neither, the part is left out.
    val voice by koinInject<JapaneseSpeech>().availability.collectAsState()
    val recordings = koinInject<ListeningRecordings>()
    LaunchedEffect(recordings) { recordings.load() }
    val packs by recordings.packs.collectAsState()
    val listeningAt: (JlptLevel) -> Boolean = { level ->
        voice == SpeechAvailability.Ready || packs[level] is PackState.Installed
    }
    val listening = JlptLevel.entries.any(listeningAt)

    var mockLevel by remember { mutableStateOf<JlptLevel?>(null) }
    var showCustom by remember { mutableStateOf(false) }
    val start: (ExamConfig) -> Unit = { config ->
        mockLevel = null
        showCustom = false
        mainNavigationState.navigate(MainDestination.ExamSession(config))
    }

    mockLevel?.let { level ->
        MockSheet(
            level = level,
            listening = listeningAt(level),
            recordingsOffered = level in packs,
            onDismiss = { mockLevel = null },
            onStart = start
        )
    }
    if (showCustom) CustomTestSheet(listeningAt, onDismiss = { showCustom = false }, onStart = start)

    EditorialPage(
        title = "Exam",
        glyph = "試",
        eyebrow = "Test what you know",
        onBack = { mainNavigationState.navigateBack() }
    ) {

        unfinished?.let { saved ->
            EditorialSection("Unfinished", "続き")
            EditorialRow(
                glyph = "続",
                title = "Continue ${saved.exam.config.title}",
                detail = "${saved.answeredCount} of ${saved.exam.questions.size} answered" +
                        unfinishedTimeText(saved.exam.config.minutes, saved.startedAt, now),
                onClick = { mainNavigationState.navigate(MainDestination.ExamSession(saved.exam.config)) }
            )
            EditorialNote("Starting another test asks before throwing this one away.")
        }

        EditorialSection("Mock exam", "模試")
        val parts = if (listening) "vocabulary, grammar, reading and listening" else "vocabulary, grammar and reading"
        EditorialNote(
            "A shorter test laid out like the JLPT: $parts, timed. " +
                    "You get a score, a percentage and an estimated pass or fail."
        )
        JlptLevel.entries.forEach { level ->
            val heard = listeningAt(level)
            val levelParts = if (heard) "Vocabulary, grammar, reading and listening" else "Vocabulary, grammar and reading"
            EditorialRow(
                glyph = level.label,
                title = "${level.label} mock exam",
                detail = "$levelParts · ${ExamConfig.mock(level, heard).minutes} min",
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
private fun MockSheet(
    level: JlptLevel,
    listening: Boolean,
    recordingsOffered: Boolean,
    onDismiss: () -> Unit,
    onStart: (ExamConfig) -> Unit
) {
    val config = ExamConfig.mock(level, listening)
    PullUpSheet(onDismiss = onDismiss, title = "${level.label} mock exam") {
        val body = MaterialTheme.typography.bodyLarge
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Text(
            if (listening) {
                "${MockShape.vocabulary} vocabulary questions, ${MockShape.grammar} grammar questions, " +
                        "${MockShape.readingPassages} reading passages and ${MockShape.listening(level)} listening questions, " +
                        "in ${config.minutes} minutes."
            } else {
                "${MockShape.vocabulary} vocabulary questions, ${MockShape.grammar} grammar questions " +
                        "and ${MockShape.readingPassages} reading passages, in ${config.minutes} minutes."
            },
            style = body, color = muted
        )
        Text(
            if (listening) {
                "Listening comes last. Each recording starts by itself and plays once, as in the JLPT, " +
                        "so have the sound on."
            } else if (recordingsOffered) {
                "Listening is left out here: it needs a Japanese voice on the device, or this level's " +
                        "recorded voices from the Listening page."
            } else {
                "Listening is left out here: it needs a phone with the Japanese voice."
            },
            style = body, color = muted
        )
        Text(
            "Nothing is marked until you finish. You can go back, change answers and flag questions. " +
                    "The pass mark is an estimate: about ${PassMark.total(level, mock = true)}% overall " +
                    "and ${PassMark.sectionMinimum}% in each scored part.",
            style = body, color = muted
        )
        InvertedButton(
            onClick = { onStart(config) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text("Start the exam") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomTestSheet(listeningAt: (JlptLevel) -> Boolean, onDismiss: () -> Unit, onStart: (ExamConfig) -> Unit) {
    var level by remember { mutableStateOf(JlptLevel.N5) }
    // Listening is a part to tick only where the level picked can be heard on this device.
    val parts: List<ExamSection> = if (listeningAt(level)) ExamSection.entries else ExamSection.written
    val sections = remember { mutableStateListOf(*ExamSection.entries.toTypedArray()) }
    val chosen = parts.filter { it in sections }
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
            parts.forEach { section ->
                val on = section in sections
                FilterChip(
                    selected = on,
                    // At least one part stays on.
                    onClick = { if (on) { if (chosen.size > 1) sections.remove(section) } else sections.add(section) },
                    label = { Text(section.label) },
                    // Each part in its own colour, as in the test.
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = section.tint.soft,
                        selectedLabelColor = section.tint.color
                    )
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
        if (ExamSection.Listening in chosen) {
            Text(
                "Listening: each recording starts by itself and can be replayed once.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "Pass mark: ${PassMark.total(level, mock = false)}% overall. If the pool is too small for $count " +
                    "questions, you'll be told before the test starts.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        InvertedButton(
            onClick = {
                onStart(
                    ExamConfig(
                        mock = false,
                        levelNumber = level.number,
                        sections = chosen,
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

/** How the unfinished test's timer stands: the timer keeps running while the app is closed. */
private fun unfinishedTimeText(minutes: Int?, startedAt: Long, now: Long): String {
    if (minutes == null) return ""
    val left = minutes * 60 - ((now - startedAt) / 1000).toInt()
    return if (left <= 0) " · time ran out: open it to see the result or throw it away"
    else " · about ${(left + 59) / 60} min left"
}
