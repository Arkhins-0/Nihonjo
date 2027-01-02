package com.arkhins.nihonjo.presentation.screen.main.screen.exam

import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.ProgressRing
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.wrapContentHeight
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.ColorBurst
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.exam.ExamConfig
import com.arkhins.nihonjo.core.exam.ExamDayShape
import com.arkhins.nihonjo.core.exam.ExamQuestion
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.core.exam.PassMark
import com.arkhins.nihonjo.core.exam.paperName
import com.arkhins.nihonjo.core.exam.ExamPace
import com.arkhins.nihonjo.core.exam.typeGrade
import com.arkhins.nihonjo.presentation.common.InvertedButton
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.MultiplatformBackHandler
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.PlayPill
import com.arkhins.nihonjo.core.listening.spoken
import com.arkhins.nihonjo.core.listening.toSpeakText
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.PlayArrow
import com.arkhins.nihonjo.presentation.common.PullUpAlert
import com.arkhins.nihonjo.presentation.common.PullUpSheet
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.ChoiceState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseCard
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseChoice
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseContentMaxWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseJapaneseText
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseMessage
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.FuriganaToggle
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.NoticeCard
import com.arkhins.nihonjo.presentation.screen.main.screen.exam.ExamSessionScreenContract.MistakesState
import com.arkhins.nihonjo.presentation.screen.main.screen.exam.ExamSessionScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.listening.ListeningSceneCard
import com.arkhins.nihonjo.presentation.screen.main.screen.listening.PictureChoices
import com.arkhins.nihonjo.presentation.screen.main.screen.listening.PictureThumbnail

@Composable
fun ExamSessionScreen(
    config: ExamConfig,
    mainNavigationState: MainNavigationState,
    viewModel: ExamSessionScreenContract.ViewModel = getMultiplatformViewModel()
) {
    LaunchedEffect(Unit) { viewModel.start(config) }
    val state by viewModel.state.collectAsState()
    val back = { mainNavigationState.navigateBack() }

    when (val current = state) {
        ScreenState.Loading -> CourseLoading()
        ScreenState.Empty -> CourseMessage(
            title = "Nothing to test yet",
            body = "There's nothing in this test's pool. Study some of the level first, or pick " +
                    "\"JLPT syllabus\" to test the whole level.",
            action = "Back",
            onAction = back
        )

        is ScreenState.OtherTestUnfinished -> {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
            PullUpAlert(
                title = "You have a test in progress",
                message = "${current.savedTitle}: ${current.answered} of ${current.total} answered. " +
                        "Starting this test throws it away. To finish it instead, open it from Continue on the Exam page.",
                confirmLabel = "Discard it and start",
                onConfirm = { viewModel.discardAndStart() },
                dismissLabel = "Keep it",
                onDismiss = back,
                destructive = true
            )
        }

        is ScreenState.TimeUp -> {
            // The timer running out is felt: a long buzz, unless it ran out while away.
            val haptic = rememberHaptic()
            LaunchedEffect(Unit) { if (!current.whileAway) haptic(Haptic.TimeUp) }
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
            // Swiping it away mustn't decide for the learner, so only the two buttons close it.
            PullUpSheet(
                onDismiss = { },
                title = if (current.whileAway) "Time ran out while you were away" else "Time's up",
                dismissible = false
            ) {
                Text(
                    text = "${current.title}: ${current.answered} of ${current.total} answered. " +
                            "See the result to mark it and save it to your history, or throw the test away " +
                            "and nothing is saved.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SheetButtons(
                    primary = "See my result",
                    onPrimary = { viewModel.seeTimedOutResult() },
                    secondary = "Throw it away",
                    onSecondary = { viewModel.abandon(); back() },
                    secondaryIsDestructive = true
                )
            }
        }

        is ScreenState.Taking -> TakingUI(current, viewModel, onLeave = back)
        is ScreenState.Finished -> ResultsUI(current, onSendMistakes = viewModel::sendMistakes, onDone = back)
    }
}

// region Taking the test

@Composable
private fun TakingUI(
    state: ScreenState.Taking,
    viewModel: ExamSessionScreenContract.ViewModel,
    onLeave: () -> Unit
) {
    val questions = state.exam.questions
    val question = questions[state.current]
    val isLast = state.current == questions.lastIndex

    var confirmLeave by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    var confirmEndPart by remember { mutableStateOf(false) }
    var showNavigator by remember { mutableStateOf(false) }
    var showFurigana by remember { mutableStateOf(false) }

    val speaking by viewModel.speaking.collectAsState()
    val isPlaying = question.audio?.toSpeakText(state.exam.config.level).let { it != null && it == speaking }
    // Leaving the test any way ends what is being said.
    DisposableEffect(Unit) { onDispose { viewModel.stopPlaying() } }

    // Back asks first: leaving loses the answers. The recording stops while it asks.
    val askToLeave = { viewModel.stopPlaying(); confirmLeave = true }
    MultiplatformBackHandler { askToLeave() }

    if (confirmLeave) {
        PullUpSheet(onDismiss = { confirmLeave = false }, title = "Leave the test?") {
            Text(
                text = buildString {
                    append("Save and leave keeps your answers: continue from the Exam page.")
                    if (state.secondsLeft != null) append(" The timer keeps running while you're away.")
                    append(" Discard throws the test away and saves nothing.")
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SheetButtons(
                primary = "Save and leave",
                onPrimary = { confirmLeave = false; viewModel.saveAndLeave(onLeave) },
                secondary = "Discard the test",
                onSecondary = { confirmLeave = false; viewModel.abandon(); onLeave() },
                secondaryIsDestructive = true,
                tertiary = "Keep going",
                onTertiary = { confirmLeave = false }
            )
        }
    }

    state.notice?.let { notice ->
        PullUpAlert(
            title = "Fewer questions than asked",
            message = notice,
            confirmLabel = "Start with ${questions.size} questions",
            onConfirm = { viewModel.dismissNotice() },
            dismissLabel = "Back",
            onDismiss = { viewModel.abandon(); onLeave() }
        )
    }

    if (confirmFinish) {
        val unanswered = questions.size - state.answeredCount
        PullUpAlert(
            title = "Finish the test?",
            message = buildString {
                append(if (unanswered == 0) "Every question is answered. " else "$unanswered not answered yet; they count as wrong. ")
                if (state.flagged.isNotEmpty()) append("${state.flagged.size} flagged to check. ")
                append("You can't change answers after this.")
            },
            confirmLabel = "Finish and see my score",
            onConfirm = { confirmFinish = false; viewModel.finish() },
            dismissLabel = "Go back",
            onDismiss = { confirmFinish = false }
        )
    }

    if (showNavigator) {
        NavigatorSheet(
            state = state,
            onPick = { showNavigator = false; viewModel.goTo(it) },
            onDismiss = { showNavigator = false }
        )
    }

    if (confirmEndPart) {
        val unanswered = state.reachable.count { state.answers[questions[it].id].isNullOrEmpty() }
        PullUpAlert(
            title = "End part ${state.period + 1}?",
            message = buildString {
                append(
                    if (unanswered == 0) "Every question in this part is answered. "
                    else "$unanswered in this part not answered; they count as wrong. "
                )
                append("You can't come back to it, as on the day. A ${ExamDayShape.BreakMinutes}-minute break comes next.")
            },
            confirmLabel = "End the part",
            onConfirm = { confirmEndPart = false; viewModel.endPart() },
            dismissLabel = "Go back",
            onDismiss = { confirmEndPart = false }
        )
    }

    // Exam day: between two parts, a break instead of the questions.
    if (state.breakUntil != null) {
        BreakUI(state = state, onStart = viewModel::endPart, onLeave = askToLeave)
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().navigationBarsPadding()
    ) {
        // Top bar: leave, furigana, timer, and where you are.
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = askToLeave) { Icon(Icons.Rounded.Close, "Leave the test") }
            state.secondsLeft?.let { TimerPill(it) }
            Spacer(Modifier.weight(1f))
            FuriganaToggle(showFurigana) { showFurigana = !showFurigana }
            CountsPill(
                answered = state.answeredCount,
                unanswered = questions.size - state.answeredCount,
                flagged = state.flagged.size,
                // Listening on exam day goes one way, so its questions can't be picked from a list.
                onClick = { if (!state.oneWay) showNavigator = true }
            )
        }

        // The parts of the test as pill tabs, the one being asked filled in its colour.
        val testSections = remember(questions) { questions.map { it.section }.distinct() }
        if (testSections.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                testSections.forEach { section ->
                    val here = section == question.section
                    Text(
                        text = section.label,
                        fontSize = 14.sp,
                        fontWeight = if (here) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (here) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.clip(CircleShape)
                            .background(if (here) section.tint.block else plainCardColor())
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // The part in its colour: its pill and the progress bar.
        val sectionTint = question.section.tint.color
        Column(Modifier.padding(horizontal = EditorialMargin, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionChip(question.section)
                Text(
                    text = buildString {
                        if (state.examDay) append("Part ${state.period + 1} of ${state.exam.periods.size} · ")
                        append(question.section.label)
                    }.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = sectionTint,
                    modifier = Modifier.weight(1f)
                )
                // On exam day the count is within the part, as on the paper.
                val partRange = if (state.examDay) state.exam.periodRange(state.period) else questions.indices
                Text(
                    text = "Question ${state.current - partRange.first + 1} of ${partRange.count()}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.size(8.dp))
            TintedProgressBar(state.answeredCount.toFloat() / questions.size, color = question.section.tint.block, height = 8)
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = CourseContentMaxWidth).fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = EditorialMargin, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                QuestionBody(
                    question = question,
                    response = state.answers[question.id],
                    showFurigana = showFurigana,
                    onRespond = { viewModel.answer(question.id, it) },
                    player = {
                        ListeningPlayer(
                            isPlaying = isPlaying,
                            playsLeft = state.playsLeft(question),
                            once = state.exam.config.mock,
                            onPlay = viewModel::play
                        )
                    }
                )
            }
        }

        // Bottom bar: back, flag, next or finish.
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val canGoBack = state.current > state.reachable.first && !state.oneWay
            val backHaptic = rememberHaptic()
            Box(
                modifier = Modifier.heightIn(min = 52.dp).clip(CircleShape)
                    .background(plainCardColor())
                    .alpha(if (canGoBack) 1f else 0.4f)
                    .then(if (canGoBack) Modifier.clickable { backHaptic(Haptic.Tick); viewModel.goTo(state.current - 1) } else Modifier)
                    .padding(horizontal = 28.dp),
                contentAlignment = Alignment.Center
            ) { Text("Back", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) }

            val flagged = question.id in state.flagged
            IconButton(onClick = { viewModel.toggleFlag(question.id) }) {
                Icon(
                    imageVector = if (flagged) Icons.Rounded.Flag else Icons.Outlined.Flag,
                    contentDescription = if (flagged) "Remove flag" else "Flag to check later",
                    tint = if (flagged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val endOfPart = state.examDay && !state.isLastPart && state.current == state.reachable.last
            InvertedButton(
                onClick = {
                    when {
                        endOfPart -> confirmEndPart = true
                        isLast -> confirmFinish = true
                        else -> viewModel.goTo(state.current + 1)
                    }
                },
                modifier = Modifier.weight(1f)
            ) { Text(if (endOfPart) "End this part" else if (isLast) "Finish" else "Next") }
        }
    }
}

/**
 * Exam day's mark sheet: the part's questions in rows of numbered bubbles, the picked one filled,
 * as on the answer sheet of the real test. A row opens its question.
 */
@Composable
private fun MarkSheet(state: ScreenState.Taking, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val range = state.reachable
    val questions = state.exam.questions
    PullUpSheet(onDismiss = onDismiss, title = "Mark sheet") {
        val answered = range.count { state.answers[questions[it].id]?.isNotEmpty() == true }
        Text(
            "Part ${state.period + 1}: $answered of ${range.count()} answered" +
                    if (state.flagged.isNotEmpty()) " · ${state.flagged.size} flagged" else "",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            range.forEach { index ->
                val q = questions[index]
                val response = state.answers[q.id].orEmpty()
                val current = index == state.current
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (current) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
                        .clickable { onPick(index) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "${index + 1}",
                        modifier = Modifier.widthIn(min = 32.dp),
                        fontWeight = if (current) FontWeight.ExtraBold else FontWeight.SemiBold
                    )
                    // Ordering and typed answers have no bubbles: they only show as answered.
                    if (q.isOrdering || q.choices.isEmpty()) {
                        Text(
                            if (response.isNotEmpty()) "Answered" else "—",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val marked = response.singleOrNull()
                    if (!q.isOrdering) repeat(q.choices.size) { choice ->
                        val filled = marked == choice
                        Box(
                            modifier = Modifier.size(28.dp).clip(CircleShape)
                                .background(if (filled) MaterialTheme.colorScheme.onSurface else Color.Transparent)
                                .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${choice + 1}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (filled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (q.id in state.flagged) {
                        Icon(
                            Icons.Rounded.Flag,
                            contentDescription = "Flagged",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/** A meaning with its first letter a capital, even after a bracket: "(My) father". */
private fun capitalised(text: String): String {
    val first = text.indexOfFirst { it.isLetter() }
    return if (first < 0) text else text.substring(0, first) + text[first].uppercaseChar() + text.substring(first + 1)
}

/** Exam day's break between two parts: what is done, what comes next, and the time left. */
@Composable
private fun BreakUI(state: ScreenState.Taking, onStart: () -> Unit, onLeave: () -> Unit) {
    val periods = state.exam.periods
    val next = periods.getOrNull(state.period + 1)
    val done = state.exam.periodRange(state.period)
    val answered = done.count { state.answers[state.exam.questions[it].id]?.isNotEmpty() == true }
    val tint = next?.sections?.firstOrNull()?.tint ?: StudyTint.Grammar
    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onLeave) { Icon(Icons.Rounded.Close, "Leave the test") }
            Spacer(Modifier.weight(1f))
            TimerPill(state.secondsLeft ?: 0)
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp)
                .wrapContentHeight()
                .clip(RoundedCornerShape(32.dp))
                .background(tint.block)
                .padding(horizontal = 20.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "休憩",
                style = MaterialTheme.typography.displaySmall,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text("Break", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White)
            Text(
                "Part ${state.period + 1} is done: $answered of ${done.count()} answered. It's closed now, as on the day.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.88f),
                textAlign = TextAlign.Center
            )
            if (next != null) {
                Text(
                    "Next: part ${state.period + 2} of ${periods.size}, ${next.label}" +
                            (next.minutes?.let { ", $it minutes." } ?: "."),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                "The next part starts by itself when the break ends.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.88f),
                textAlign = TextAlign.Center
            )
        }
        InvertedButton(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 12.dp)
        ) { Text("Start the next part now") }
    }
}

/** A sheet's buttons: a filled main choice, an outlined second one, and an optional quiet third. */
@Composable
private fun SheetButtons(
    primary: String,
    onPrimary: () -> Unit,
    secondary: String,
    onSecondary: () -> Unit,
    secondaryIsDestructive: Boolean = false,
    tertiary: String? = null,
    onTertiary: () -> Unit = {}
) {
    Column(
        modifier = Modifier.padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        InvertedButton(
            onClick = onPrimary,
            modifier = Modifier.fillMaxWidth()
        ) { Text(primary) }
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable(onClick = onSecondary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                secondary,
                fontWeight = FontWeight.Bold,
                color = if (secondaryIsDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
        }
        if (tertiary != null) {
            TextButton(
                onClick = onTertiary,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text(tertiary, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun TimerPill(secondsLeft: Int) {
    val low = secondsLeft < 120
    Text(
        text = "${secondsLeft / 60}:${(secondsLeft % 60).toString().padStart(2, '0')}",
        fontSize = 26.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.5).sp,
        fontWeight = FontWeight.Bold,
        color = if (low) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        modifier = Modifier.clip(CircleShape)
            .background(if (low) MaterialTheme.colorScheme.error else plainCardColor())
            .padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

/** Answered (green dot), not answered (red dot) and flagged counts. Opens the question list. */
@Composable
private fun CountsPill(answered: Int, unanswered: Int, flagged: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier.clip(CircleShape)
            .background(plainCardColor())
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CountDot(MaterialTheme.extraColorScheme.success)
        CountText(answered)
        Spacer(Modifier.size(4.dp))
        CountDot(MaterialTheme.colorScheme.error)
        CountText(unanswered)
        Spacer(Modifier.size(4.dp))
        Icon(
            imageVector = Icons.Rounded.Flag,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        CountText(flagged)
    }
}

@Composable
private fun CountDot(color: Color) {
    Box(Modifier.size(8.dp).background(color, CircleShape))
}

@Composable
private fun CountText(count: Int) {
    Text(
        text = "$count",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NavigatorSheet(state: ScreenState.Taking, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    if (state.examDay) return MarkSheet(state, onPick, onDismiss)
    PullUpSheet(onDismiss = onDismiss, title = "Questions") {
        Text(
            "${state.answeredCount} of ${state.exam.questions.size} answered" +
                    if (state.flagged.isNotEmpty()) " · ${state.flagged.size} flagged" else "",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.exam.questions.forEachIndexed { index, q ->
                val answered = state.answers[q.id]?.isNotEmpty() == true
                val flagged = q.id in state.flagged
                val current = index == state.current
                Box(
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                        .background(
                            if (answered) MaterialTheme.extraColorScheme.success.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceContainer
                        )
                        .border(
                            width = if (current || flagged) 2.dp else 0.dp,
                            color = if (flagged) MaterialTheme.colorScheme.primary
                            else if (current) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onPick(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${index + 1}",
                        fontWeight = if (current) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (answered) MaterialTheme.extraColorScheme.success else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionBody(
    question: ExamQuestion,
    response: List<Int>?,
    showFurigana: Boolean,
    onRespond: (List<Int>?) -> Unit,
    /** Shown in place of the text for a question that is heard. */
    player: @Composable () -> Unit
) {
    // A notice comes after its question, as in the real 情報検索: you search it for what is asked.
    val notice = question.passage?.takeIf { it.kind == "notice" }
    question.passage?.takeIf { notice == null }?.let { passage ->
        CourseCard {
            Text(
                text = stripFuriganaMarkup(passage.title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                fontFamily = MaterialTheme.japaneseFontFamily
            )
            Spacer(Modifier.size(8.dp))
            CourseJapaneseText(markup = passage.text, showFurigana = showFurigana)
        }
    }

    Text(
        text = question.kind.instruction,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    if (question.audio != null) player()

    // A scene question: the picture with the arrow at the person who speaks.
    question.scene?.let { ListeningSceneCard(it) }

    // Short prompts (a word or a kanji) are shown large; sentences at reading size.
    val prompt = question.prompt
    when {
        prompt.isBlank() -> Unit
        !question.promptIsJapanese -> Text(
            text = prompt,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        stripFuriganaMarkup(prompt).length <= 8 && question.passage == null && question.audio == null -> Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(question.section.tint.block)
                .padding(vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stripFuriganaMarkup(prompt),
                fontSize = 44.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = MaterialTheme.japaneseFontFamily,
                color = Color.White,
                textAlign = TextAlign.Center
            )
        }

        else -> Box(Modifier.fillMaxWidth().plainCard(RoundedCornerShape(24.dp)).padding(horizontal = 18.dp, vertical = 16.dp)) {
            CourseJapaneseText(
                markup = prompt,
                showFurigana = showFurigana,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)
            )
        }
    }

    notice?.let { NoticeCard(text = it.text, showFurigana = showFurigana) }

    if (question.isOrdering) {
        OrderingInput(question, response.orEmpty(), showFurigana, onRespond)
    } else if (question.choicePictures.isNotEmpty()) {
        // A task asked with pictures: four numbered tiles, picked like any choice.
        PictureChoices(
            question = question,
            stateOf = { index -> if (response == listOf(index)) ChoiceState.Selected else ChoiceState.Idle },
            showFurigana = showFurigana,
            onPick = { index -> onRespond(if (response == listOf(index)) null else listOf(index)) },
            tint = question.section.tint
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            question.choices.forEachIndexed { index, choice ->
                val picked = response == listOf(index)
                CourseChoice(
                    state = if (picked) ChoiceState.Selected else ChoiceState.Idle,
                    onClick = { onRespond(if (picked) null else listOf(index)) },
                    tint = question.section.tint,
                    colourful = true
                ) {
                    if (question.choicesSpoken) {
                        // Heard, not read: only its number is shown, as on the real answer sheet.
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f)
                        )
                    } else if (question.choicesAreJapanese) {
                        // Japanese choices may carry furigana markup; it follows the Furigana switch.
                        CourseJapaneseText(
                            markup = choice,
                            showFurigana = showFurigana,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium),
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Text(
                            // Meanings start with a capital, whatever the dictionary gave.
                            text = capitalised(choice),
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * A listening question's recording. It starts by itself and can be played only as often as the
 * test allows: once in a mock exam, with one replay in a custom test. What is said is shown in
 * the answer review, never here.
 */
@Composable
private fun ListeningPlayer(isPlaying: Boolean, playsLeft: Int, once: Boolean, onPlay: () -> Unit) {
    val canPlay = !isPlaying && playsLeft > 0
    Row(
        modifier = Modifier.fillMaxWidth().plainCard(RoundedCornerShape(28.dp))
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape)
                .background(
                    // Listening's own violet.
                    if (canPlay || isPlaying) ExamSection.Listening.tint.block
                    else MaterialTheme.colorScheme.surfaceContainerHighest
                )
                .then(if (canPlay) Modifier.clickable(onClick = onPlay) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.PlayArrow,
                contentDescription = if (canPlay) "Play" else null,
                tint = if (canPlay || isPlaying) Color.White
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp)
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = when {
                    isPlaying -> "Listening…"
                    playsLeft == 0 -> "Played"
                    else -> "Play"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = when {
                    once -> "Each recording plays once, as in the JLPT"
                    playsLeft == 0 -> "No replays left"
                    playsLeft == 1 -> "One replay left"
                    else -> "You can replay it once"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** The JLPT ★ question: tap parts to build the sentence, tap a placed part to take it back. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderingInput(
    question: ExamQuestion,
    order: List<Int>,
    showFurigana: Boolean,
    onRespond: (List<Int>?) -> Unit
) {
    // Never offered already in the right order: that would give the answer away.
    val shuffled = remember(question.id) {
        val inOrder = question.parts.indices.toList()
        var candidate = inOrder.shuffled()
        var tries = 0
        while (candidate == inOrder && inOrder.size > 1 && tries++ < 10) candidate = inOrder.shuffled()
        if (candidate == inOrder && inOrder.size > 1) inOrder.reversed() else candidate
    }
    val sentenceStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)

    CourseCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!question.prefix.isNullOrEmpty()) CourseJapaneseText(question.prefix, showFurigana, style = sentenceStyle)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(question.parts.size) { slot ->
                    val partIndex = order.getOrNull(slot)
                    PartChip(
                        text = partIndex?.let { question.parts[it] } ?: "　　",
                        showFurigana = showFurigana,
                        border = MaterialTheme.colorScheme.outline,
                        onClick = { if (partIndex != null) onRespond(order - partIndex) }
                    )
                }
            }
            if (!question.suffix.isNullOrEmpty()) CourseJapaneseText(question.suffix, showFurigana, style = sentenceStyle)
        }
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        shuffled.filter { it !in order }.forEach { index ->
            PartChip(
                text = question.parts[index],
                showFurigana = showFurigana,
                border = null,
                container = MaterialTheme.colorScheme.surfaceContainerHighest,
                onClick = { onRespond(order + index) }
            )
        }
    }

    if (order.isNotEmpty()) {
        TextButton(onClick = { onRespond(null) }) { Text("Clear", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun PartChip(
    text: String,
    showFurigana: Boolean,
    border: Color?,
    container: Color = Color.Transparent,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = container,
        modifier = Modifier.clip(MaterialTheme.shapes.small)
            .then(if (border != null) Modifier.border(1.5.dp, border, MaterialTheme.shapes.small) else Modifier)
            .clickable(onClick = onClick)
    ) {
        // Parts may carry furigana markup; it follows the Furigana switch.
        CourseJapaneseText(
            markup = text,
            showFurigana = showFurigana,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

// endregion

// region Results

@Composable
private fun ResultsUI(
    state: ScreenState.Finished,
    onSendMistakes: () -> Unit,
    onDone: () -> Unit
) {
    val config = state.exam.config
    val success = MaterialTheme.extraColorScheme.success
    val error = MaterialTheme.colorScheme.error
    var onlyWrong by remember { mutableStateOf(false) }
    // A pass is felt as well as seen.
    val haptic = rememberHaptic()
    LaunchedEffect(Unit) { if (state.passed) haptic(Haptic.Success) }

    Box(Modifier.fillMaxSize()) {
    EditorialPage(
        title = when {
            config.redo -> "Mistakes redone"
            state.passed -> "Passed"
            else -> "Not passed yet"
        },
        glyph = "結",
        eyebrow = config.title,
        onBack = onDone
    ) {

        // The score: right answers, the percentage as a ring, and pass or fail.
        val share = state.correct.toFloat() / state.total.coerceAtLeast(1)
        HeroBlock(
            color = if (config.redo) accentBlockColor() else if (state.passed) StudyTint.Sentences.block else StudyTint.Kanji.block,
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (config.redo) "MISTAKES" else if (state.passed) "PASS" else "FAIL",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Text(
                        text = "${state.correct}/${state.total}",
                        fontSize = 56.sp,
                        lineHeight = 60.sp,
                        letterSpacing = (-1.5).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                    Text(
                        text = "correct",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
                ProgressRing(
                    fraction = share,
                    color = Color.White,
                    track = Color.White.copy(alpha = 0.25f),
                    size = 96.dp,
                    stroke = 10.dp
                ) {
                    Text("${state.percent}%", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        if (config.redo) EditorialNote(
            "Each question you got right counts towards leaving your mistakes; it leaves at " +
                    "${com.arkhins.nihonjo.core.exam.MistakeBank.RightToClear} right. One you got wrong starts its count again. " +
                    "Took ${ExamPace.duration(state.seconds)}."
        ) else EditorialNote(
            buildString {
                if (state.timedOut) append("Time ran out, so the test finished on its own. ")
                append("Estimated pass mark: ${PassMark.total(config.level, config.mock)}% overall")
                if (config.mock) {
                    append(" and ${PassMark.sectionMinimum}% in every scored part. As in the real test, ")
                    append(
                        if (PassMark.scoredParts(config.level).first().size == 3) "vocabulary, grammar and reading are scored together"
                        else "vocabulary and grammar are scored together"
                    )
                }
                append(". Took ${state.seconds / 60} min ${state.seconds % 60} s.")
            }
        )

        EditorialSection("By part", "内訳")
        val underMinimum = remember(state.sections) { PassMark.underMinimum(config.level, state.sections) }
        state.sections.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp).padding(bottom = 10.dp)
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { score ->
                    val low = config.mock && score.section?.let { it in underMinimum } == true
                    val tint = score.section?.tint?.block ?: accentBlockColor()
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight().plainCard(RoundedCornerShape(24.dp)).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "${score.label}  ${score.japanese}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                        Figure(
                            value = "${score.percent}%",
                            label = "${score.correct}/${score.total}",
                            color = if (low) error else MaterialTheme.colorScheme.onSurface,
                            size = 34.sp
                        )
                        TintedProgressBar(
                            fraction = score.correct.toFloat() / score.total.coerceAtLeast(1),
                            color = if (low) error else tint,
                            height = 8
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        // The real score report grades each question type A, B or C, to show where to work.
        val byType = remember(state.exam, state.answers) {
            state.exam.questions.groupBy { it.kind.paperName }.map { (name, questions) ->
                Triple(name, questions.count { it.isCorrect(state.answers[it.id]) }, questions.size)
            }
        }
        if (byType.size > 1) {
            EditorialSection("By question type", "参考")
            EditorialNote("Graded as on the real score report: A is 67% or more right, B is 34 to 66%, C is less.")
            Column(Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp).plainCard().padding(vertical = 8.dp)) {
            byType.forEach { (name, correct, total) ->
                val grade = typeGrade(correct, total)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text(
                        "$correct/$total",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val gradeColor = when (grade) {
                        "A" -> success
                        "B" -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> error
                    }
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).background(gradeColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(grade, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = gradeColor)
                    }
                }
            }
            }
        }

        PaceSection(state)

        EditorialSection("Mistakes", "復習")
        val wrong = state.total - state.correct
        if (wrong == 0) EditorialNote("No mistakes to review. Well done.")
        else if (state.wrongSources.isEmpty()) EditorialNote("Your mistakes were all grammar. Grammar isn't reviewed: the grammar list on the Course tab lets you read a point again.")
        else when (val mistakes = state.mistakes) {
            MistakesState.Idle -> {
                EditorialNote(
                    "Send the kanji and words you got wrong back to today's reviews. " +
                            "Only items you've already started are sent; new ones keep their place."
                )
                InvertedButton(
                    onClick = onSendMistakes,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 4.dp)
                ) { Text("Send mistakes to review") }
            }

            MistakesState.Sending -> EditorialNote("Sending…")
            is MistakesState.Sent -> EditorialNote(
                buildString {
                    val r = mistakes.result
                    append(if (r.sent == 0) "Nothing was sent. " else "Sent ${r.sent} to today's reviews. ")
                    if (r.notStudied > 0) append("${r.notStudied} weren't studied yet, so they stay as new.")
                }
            )
        }

        // Every question with what you chose and the right answer, in green and red.
        EditorialSection("Answers", "答え")
        if (wrong > 0) {
            Row(
                modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPill("All ${state.total}", selected = !onlyWrong) { onlyWrong = false }
                FilterPill("Wrong $wrong", selected = onlyWrong) { onlyWrong = true }
            }
        }
        state.exam.questions.forEachIndexed { index, question ->
            val response = state.answers[question.id]
            if (!onlyWrong || !question.isCorrect(response)) AnswerReview(index, question, response, state.exam.config.level, state.spent[question.id])
        }

        Spacer(Modifier.size(12.dp))
        InvertedButton(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 8.dp)
        ) { Text("Done") }
    }
    // A pass gets a burst.
    if (state.passed) ColorBurst(originY = 0.18f, waves = 3)
    }
}

/**
 * Time per part: how long each part took and, in a timed test, against its share of the time
 * ("Reading · 14 min · 3 min over"). The slowest questions are named, to show where time went.
 */
@Composable
private fun PaceSection(state: ScreenState.Finished) {
    if (state.spent.isEmpty()) return
    val budget = remember(state.exam) { ExamPace.budget(state.exam) }
    val spent = remember(state.exam, state.spent) { ExamPace.spent(state.exam, state.spent) }
    val error = MaterialTheme.colorScheme.error
    val success = MaterialTheme.extraColorScheme.success
    EditorialSection("Time", "時間")
    val over = budget.mapNotNull { (section, seconds) ->
        val used = spent[section] ?: return@mapNotNull null
        (section to used - seconds).takeIf { it.second >= 60 }
    }.maxByOrNull { it.second }
    EditorialNote(
        when {
            budget.isEmpty() -> "How long each part took. The test had no timer."
            over != null -> "${over.first.label} took ${ExamPace.duration(over.second / 30 * 30)} more than its share of the time. " +
                    "On the day, move on from a question that holds you up and come back to it."
            else -> "Every part kept to its share of the time."
        }
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp).plainCard().padding(vertical = 8.dp)) {
    ExamSection.entries.forEach { section ->
        val used = spent[section] ?: return@forEach
        val count = state.exam.questions.count { it.section == section }
        val share = budget[section]
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("${section.label}  ${section.japanese}", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "${ExamPace.duration(used)} · about ${ExamPace.duration(used / count.coerceAtLeast(1))} a question",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (share != null && share > 0) {
                val verdict = ExamPace.against(used, share)
                val color = when {
                    verdict.endsWith("over") -> error
                    else -> success
                }
                Text(
                    verdict,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = color,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp))
                        .background(color.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
    }
}

@Composable
private fun AnswerReview(index: Int, question: ExamQuestion, response: List<Int>?, level: JlptLevel, spentMs: Long? = null) {
    val right = question.isCorrect(response)
    val success = MaterialTheme.extraColorScheme.success
    val error = MaterialTheme.colorScheme.error

    val unanswered = response.isNullOrEmpty()
    val verdictColor = if (right) success else error

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp, vertical = 5.dp)
            .plainCard(RoundedCornerShape(24.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Number, what was asked, and right / wrong / not answered.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(verdictColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text("${index + 1}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = verdictColor)
            }
            Text(
                (question.passage?.let { "${question.kind.instruction} · ${stripFuriganaMarkup(it.title)}" }
                    ?: question.kind.instruction) +
                        // How long the question took, where it was timed.
                        (spentMs?.takeIf { it >= 1000 }?.let { " · ${ExamPace.duration(it / 1000)}" } ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = when {
                    right -> "Right"
                    unanswered -> "Not answered"
                    else -> "Wrong"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = verdictColor,
                modifier = Modifier.clip(RoundedCornerShape(10.dp))
                    .background(verdictColor.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        // What was heard, shown only now, and a way to hear the word or sentence again.
        val spoken = remember(question) { question.spoken(level) }
        val audio = question.audio
        if (audio != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stripFuriganaMarkup(audio.script),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = MaterialTheme.japaneseFontFamily
                    )
                    audio.translation?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                spoken?.let { PlayButton(it) }
            }
            question.scene?.let { ListeningSceneCard(it) }
        }

        if (question.isOrdering) {
            val sentence = { order: List<Int> ->
                stripFuriganaMarkup(question.prefix.orEmpty()) +
                        order.joinToString("") { stripFuriganaMarkup(question.parts[it]) } +
                        stripFuriganaMarkup(question.suffix.orEmpty())
            }
            if (!right) {
                ReviewLine(
                    label = "Your order",
                    text = if (unanswered) "Not answered" else sentence(response.orEmpty()),
                    color = error
                )
            }
            ReviewLine(label = "Right order", text = sentence(question.parts.indices.toList()), color = success)
            if (spoken != null) PlayPill(spoken, "Listen")
        } else {
            if (question.prompt.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stripFuriganaMarkup(question.prompt),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = if (question.promptIsJapanese) MaterialTheme.japaneseFontFamily else null,
                        modifier = Modifier.weight(1f)
                    )
                    if (spoken != null && audio == null) PlayButton(spoken)
                }
            }
            // Every choice: the right one green, a wrong pick red, the rest faded.
            val picked = response?.firstOrNull()
            question.choices.forEachIndexed { choiceIndex, choice ->
                CourseChoice(
                    state = when {
                        choiceIndex == question.answer -> ChoiceState.Right
                        choiceIndex == picked -> ChoiceState.Wrong
                        else -> ChoiceState.Dimmed
                    },
                    onClick = { }
                ) {
                    question.choicePictures.getOrNull(choiceIndex)?.let {
                        PictureThumbnail(it, Modifier.padding(end = 12.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = (if (question.choicesSpoken) "${choiceIndex + 1}  " else "") +
                                    stripFuriganaMarkup(choice).let { if (question.choicesAreJapanese) it else capitalised(it) },
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = if (question.choicesAreJapanese) 18.sp else 16.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = if (question.choicesAreJapanese) MaterialTheme.japaneseFontFamily else null
                        )
                        // Why this choice is right, or why it only sounds right.
                        question.reasons.getOrNull(choiceIndex)?.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (choiceIndex == picked) {
                            Text(
                                "Your answer",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (right) success else error
                            )
                        }
                    }
                }
            }
            if (unanswered) {
                Text("You didn't answer this one.", style = MaterialTheme.typography.bodyMedium, color = error)
            }
        }

        question.explanation?.takeIf { it.isNotBlank() }?.let {
            Text(
                stripFuriganaMarkup(it),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** A labelled sentence in the review, tinted green or red. */
@Composable
private fun ReviewLine(label: String, text: String, color: Color) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color)
        Text(text, style = MaterialTheme.typography.titleMedium, fontFamily = MaterialTheme.japaneseFontFamily)
    }
}

@Composable
private fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.clip(CircleShape)
            .background(if (selected) accentBlockColor() else plainCardColor())
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

// endregion
