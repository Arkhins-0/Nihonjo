package com.arkhins.nihonjo.presentation.screen.main.screen.exam

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.ColorBlock
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import kotlinx.datetime.Clock
import kotlinx.coroutines.delay
import com.arkhins.nihonjo.core.exam.InProgressExam
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.arkhins.nihonjo.core.exam.ExamDayShape
import com.arkhins.nihonjo.core.exam.ExamHistoryManager
import com.arkhins.nihonjo.core.exam.ExamPool
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.core.exam.MockShape
import com.arkhins.nihonjo.core.exam.JlptScale
import com.arkhins.nihonjo.core.exam.PassChance
import com.arkhins.nihonjo.core.exam.PassMark
import com.arkhins.nihonjo.core.exam.PassPredictor
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import org.koin.compose.koinInject
import com.arkhins.nihonjo.presentation.common.InvertedButton
import com.arkhins.nihonjo.presentation.common.PullUpSheet
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.courseFormat

// region Contract and view model

interface ExamHomeScreenContract {
    interface ViewModel {
        val history: StateFlow<List<ExamAttempt>?>
        val inProgress: StateFlow<InProgressExam?>
        val mistakes: StateFlow<com.arkhins.nihonjo.core.exam.MistakeBank?>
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

    private val _mistakes = MutableStateFlow<com.arkhins.nihonjo.core.exam.MistakeBank?>(null)
    override val mistakes: StateFlow<com.arkhins.nihonjo.core.exam.MistakeBank?> = _mistakes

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
        _mistakes.value = historyManager.mistakes()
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
    val mistakeBank by viewModel.mistakes.collectAsState()
    // The unfinished test's timer runs on, so its "min left" line is refreshed while the page is open.
    var now by remember { mutableStateOf(Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(unfinished) {
        while (unfinished?.exam?.config?.minutes != null) {
            now = Clock.System.now().toEpochMilliseconds()
            delay(15_000)
        }
    }

    // The Listening part is spoken by the phone's own Japanese voices. Without them it is left out.
    val voice by koinInject<JapaneseSpeech>().availability.collectAsState()
    val listeningAt: (JlptLevel) -> Boolean = { voice == SpeechAvailability.Ready }
    val listening = JlptLevel.entries.any(listeningAt)

    var heroLevel by remember { mutableStateOf(JlptLevel.N5) }
    var mockLevel by remember { mutableStateOf<JlptLevel?>(null) }
    var examDayLevel by remember { mutableStateOf<JlptLevel?>(null) }
    var showCustom by remember { mutableStateOf(false) }
    val start: (ExamConfig) -> Unit = { config ->
        mockLevel = null
        examDayLevel = null
        showCustom = false
        mainNavigationState.navigate(MainDestination.ExamSession(config))
    }

    examDayLevel?.let { level ->
        ExamDaySheet(
            level = level,
            listening = listeningAt(level),
            onDismiss = { examDayLevel = null },
            onStart = start
        )
    }

    mockLevel?.let { level ->
        MockSheet(
            level = level,
            listening = listeningAt(level),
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
            ColorBlock(
                glyph = "続",
                title = "Continue ${saved.exam.config.title}",
                detail = "answered" + unfinishedTimeText(saved.exam.config.minutes, saved.startedAt, now),
                color = levelTint(saved.exam.config.level.label).block,
                figure = "${saved.answeredCount}/${saved.exam.questions.size}",
                minHeight = 132.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp),
                onClick = { mainNavigationState.navigate(MainDestination.ExamSession(saved.exam.config)) }
            )
            EditorialNote("Starting another test asks before throwing this one away.")
        }

        // The hero: a mock exam at the level picked, with its time and size, and the way to start it.
        EditorialSection("Mock exam", "模試")
        val heard = listeningAt(heroLevel)
        val heroConfig = ExamConfig.mock(heroLevel, heard)
        val heroQuestions = MockShape.vocabulary + MockShape.grammar + if (heard) MockShape.listening(heroLevel) else 0
        val heroInk = Color.White.copy(alpha = 0.85f)
        HeroBlock(
            color = StudyTint.Kanji.block,
            art = "試",
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
        ) {
            BlockEyebrow("Pick a level")
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                JlptLevel.entries.forEach { option ->
                    HeroLevelPill(option.label, option == heroLevel, Modifier.weight(1f)) { heroLevel = option }
                }
            }
            Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Figure(heroLevel.label, "Level", color = Color.White, labelColor = heroInk, size = 40.sp)
                Figure(heroConfig.minutes?.toString() ?: "-", "Minutes", color = Color.White, labelColor = heroInk, size = 40.sp)
                Figure("$heroQuestions", "Questions", color = Color.White, labelColor = heroInk, size = 40.sp)
            }
            HeroPill("Start a test", Modifier.padding(top = 18.dp)) { mockLevel = heroLevel }
        }
        val parts = if (listening) "vocabulary, grammar, reading and listening" else "vocabulary, grammar and reading"
        EditorialNote(
            "A shorter test laid out like the JLPT: $parts, timed. " +
                    "You get a score, a percentage and an estimated pass or fail."
        )

        EditorialSection("Exam day", "本番")
        EditorialNote(
            "The whole paper as it is sat: the real test's parts and timings, a break between parts, " +
                    "no going back to a finished part, and a mark sheet."
        )
        ListGroup {
            JlptLevel.entries.forEach { level ->
                val config = ExamConfig.examDay(level, listeningAt(level))
                ListRow(
                    glyph = level.label,
                    title = "${level.label} exam day",
                    detail = "${config.periods.size} parts · ${config.minutes} min, plus breaks",
                    color = levelTint(level.label).block,
                    value = "${config.minutes} min",
                    onClick = { examDayLevel = level }
                )
            }
        }

        EditorialSection("Custom test", "自作")
        ListGroup {
            ListRow(
                glyph = "選",
                title = "Build a test",
                detail = "Pick the level, the parts, how many questions and a timer",
                color = StudyTint.Skill.block,
                onClick = { showCustom = true }
            )
        }

        EditorialSection("Redo my mistakes", "復習")
        val bank = mistakeBank
        val withMistakes = JlptLevel.entries.filter { (bank?.count(it.number) ?: 0) > 0 }
        if (bank != null && withMistakes.isEmpty()) {
            EditorialNote(
                "The questions you get wrong in a test wait here, to be asked again. " +
                        "Each one leaves once you get it right ${com.arkhins.nihonjo.core.exam.MistakeBank.RightToClear} times."
            )
        } else if (bank != null) {
            EditorialNote(
                "Questions you got wrong, asked again without a timer. " +
                        "Each one leaves once you get it right ${com.arkhins.nihonjo.core.exam.MistakeBank.RightToClear} times."
            )
            ListGroup {
                withMistakes.forEach { level ->
                    val count = bank.count(level.number)
                    val asked = minOf(count, com.arkhins.nihonjo.core.exam.MistakeBank.TestSize)
                    ListRow(
                        glyph = level.label,
                        title = "${level.label} mistakes",
                        detail = if (count == 1) "1 question waiting" else "$count questions waiting" +
                                if (asked < count) " · $asked at a time" else "",
                        color = levelTint(level.label).block,
                        value = "$count",
                        onClick = { start(ExamConfig.redo(level)) }
                    )
                }
            }
        }

        history?.let { PassPredictorSection(it) }

        EditorialSection("History", "記録")
        val attempts = history
        when {
            attempts == null -> Unit
            attempts.isEmpty() -> EditorialNote("Your finished tests show here, newest first.")
            else -> ListGroup { attempts.forEach { attempt -> AttemptRow(attempt) } }
        }
    }
}

/** One level of the hero's picker: a white pill once picked, a faint white one otherwise. */
@Composable
private fun HeroLevelPill(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Box(
        modifier = modifier.clip(CircleShape)
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.2f))
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color(0xFF1E1A1C) else Color.White,
            maxLines = 1
        )
    }
}

/**
 * Where each level stands, from its last mock exams on the JLPT's own 180-point scale, with every
 * scored part against its minimum: the real test fails a part under 19 of 60 whatever the total.
 */
@Composable
private fun PassPredictorSection(attempts: List<ExamAttempt>) {
    val predictions = remember(attempts) { PassPredictor.predict(attempts) }
    if (predictions.isEmpty()) return
    EditorialSection("Pass predictor", "合否")
    EditorialNote(
        "From your last ${PassPredictor.Window} mock exams at each level, the newest counting most, " +
                "on the JLPT's scale: each part out of 60 and a minimum of ${JlptScale.partMinimum} in every part."
    )
    ListGroup {
        predictions.forEach { prediction ->
            val parts = prediction.parts.joinToString(" · ") { part ->
                val score = part.points?.let { "$it/${part.max}" } ?: "not tested"
                val low = if (part.underMinimum) " (under ${part.minimum})" else ""
                "${part.label} $score$low"
            }
            val total = if (prediction.untested.isEmpty()) {
                "${prediction.total} of ${JlptScale.max}, pass ${prediction.passTotal}"
            } else {
                "${prediction.total} of ${prediction.testedMax} tested, about ${prediction.needed} needed"
            }
            val mocks = if (prediction.mocks == 1) "1 mock" else "${prediction.mocks} mocks"
            val likely = prediction.chance == PassChance.Likely
            ListRow(
                glyph = prediction.level.label,
                title = "${prediction.level.label} · ${prediction.chance.label}",
                detail = "$total · $parts · $mocks",
                color = levelTint(prediction.level.label).block,
                value = "${prediction.total}",
                state = if (likely) TileState.Done else TileState.Open
            )
        }
    }
}

/** A finished test: its percentage big, and pass or fail as a small stamp. */
@Composable
private fun AttemptRow(attempt: ExamAttempt) {
    val date = Instant.fromEpochMilliseconds(attempt.finishedAt)
        .toLocalDateTime(TimeZone.currentSystemDefault()).date.courseFormat()
    val level = JlptLevel.of(attempt.levelNumber).label
    val verdict = if (attempt.passed) MaterialTheme.extraColorScheme.success else MaterialTheme.colorScheme.error
    ListRow(
        glyph = level,
        title = attempt.title,
        detail = "${attempt.correct}/${attempt.total} · $date",
        color = levelTint(level).block,
        value = "${attempt.percent}%",
        trailing = {
            Text(
                text = if (attempt.passed) "Passed" else "Not passed",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = verdict,
                maxLines = 1,
                modifier = Modifier.clip(CircleShape).background(verdict.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    )
}

@Composable
private fun MockSheet(
    level: JlptLevel,
    listening: Boolean,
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

@Composable
private fun ExamDaySheet(
    level: JlptLevel,
    listening: Boolean,
    onDismiss: () -> Unit,
    onStart: (ExamConfig) -> Unit
) {
    val config = ExamConfig.examDay(level, listening)
    PullUpSheet(onDismiss = onDismiss, title = "${level.label} exam day") {
        val body = MaterialTheme.typography.bodyLarge
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        config.periods.forEachIndexed { index, period ->
            Text(
                "Part ${index + 1}: ${period.label}, ${period.minutes} minutes",
                style = body,
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(
            buildString {
                append("About ${ExamDayShape.vocabulary(level)} vocabulary and ${ExamDayShape.grammar(level)} grammar questions ")
                append("and ${ExamDayShape.readingPassages(level)} reading passages")
                if (listening) append(", then ${ExamDayShape.listening(level)} listening questions")
                append(". ")
                if (!listening) append("Listening is left out: it needs a phone with the Japanese voice. ")
            },
            style = body, color = muted
        )
        Text(
            "Each part has its own clock. When it runs out, or you end it, the part closes and a " +
                    "${ExamDayShape.BreakMinutes}-minute break starts; the next part begins when the break ends. " +
                    "Within a part you can go back and change answers on the mark sheet. Listening goes one " +
                    "way: each recording plays once and there's no going back.",
            style = body, color = muted
        )
        Text(
            "Set aside ${config.minutes?.plus(ExamDayShape.BreakMinutes * (config.periods.size - 1))} minutes. " +
                    "It counts as a mock exam, so it feeds the pass predictor.",
            style = body, color = muted
        )
        InvertedButton(
            onClick = { onStart(config) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text("Start exam day") }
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
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            JlptLevel.entries.forEach { option ->
                ChoicePill(option.label, level == option, levelTint(option.label).block) { level = option }
            }
        }

        SetupLabel("Parts")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            parts.forEach { section ->
                val on = section in sections
                // At least one part stays on; each part in its own colour, as in the test.
                ChoicePill(section.label, on, section.tint.block) {
                    if (on) { if (chosen.size > 1) sections.remove(section) } else sections.add(section)
                }
            }
        }

        SetupLabel("Questions")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(10, 20, 30, 50).forEach { option ->
                ChoicePill("$option", count == option, accentBlockColor()) { count = option }
            }
        }

        SetupLabel("Timer")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf<Int?>(null, 10, 20, 30, 45).forEach { option ->
                ChoicePill(option?.let { "$it min" } ?: "Off", minutes == option, accentBlockColor()) { minutes = option }
            }
        }

        SetupLabel("Questions from")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ExamPool.entries.forEach { option ->
                ChoicePill(option.label, pool == option, accentBlockColor()) { pool = option }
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

/** One choice of the custom test: a pill, solid in its colour once picked. */
@Composable
private fun ChoicePill(text: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Text(
        text = text,
        fontSize = 15.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier.clip(CircleShape)
            .background(if (selected) color else MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(horizontal = 18.dp, vertical = 9.dp)
    )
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
