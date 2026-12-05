package com.arkhins.nihonjo.presentation.screen.main.screen.exam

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
import com.arkhins.nihonjo.core.exam.ExamQuestion
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.core.exam.PassMark
import com.arkhins.nihonjo.core.exam.paperName
import com.arkhins.nihonjo.core.exam.typeGrade
import com.arkhins.nihonjo.presentation.common.InvertedButton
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
            Spacer(Modifier.weight(1f))
            FuriganaToggle(showFurigana) { showFurigana = !showFurigana }
            state.secondsLeft?.let { TimerPill(it) }
            CountsPill(
                answered = state.answeredCount,
                unanswered = questions.size - state.answeredCount,
                flagged = state.flagged.size,
                onClick = { showNavigator = true }
            )
        }

        // The part in its colour: its pill and the progress bar.
        val sectionTint = question.section.tint.color
        Column(Modifier.padding(horizontal = EditorialMargin, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionChip(question.section)
                Text(
                    text = question.section.label.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = sectionTint,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Question ${state.current + 1} of ${questions.size}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.size(8.dp))
            TintedProgressBar(state.answeredCount.toFloat() / questions.size, color = sectionTint)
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
            OutlinedButton(
                onClick = { viewModel.goTo(state.current - 1) },
                enabled = state.current > 0,
                shape = CircleShape,
                modifier = Modifier.heightIn(min = 52.dp)
            ) { Text("Back", fontWeight = FontWeight.Bold) }

            val flagged = question.id in state.flagged
            IconButton(onClick = { viewModel.toggleFlag(question.id) }) {
                Icon(
                    imageVector = if (flagged) Icons.Rounded.Flag else Icons.Outlined.Flag,
                    contentDescription = if (flagged) "Remove flag" else "Flag to check later",
                    tint = if (flagged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            InvertedButton(
                onClick = { if (isLast) confirmFinish = true else viewModel.goTo(state.current + 1) },
                modifier = Modifier.weight(1f)
            ) { Text(if (isLast) "Finish" else "Next") }
        }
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
        OutlinedButton(
            onClick = onSecondary,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) {
            Text(
                secondary,
                fontWeight = FontWeight.Bold,
                color = if (secondaryIsDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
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
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = if (low) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.clip(CircleShape)
            .background(if (low) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

/** Answered (green dot), not answered (red dot) and flagged counts. Opens the question list. */
@Composable
private fun CountsPill(answered: Int, unanswered: Int, flagged: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier.clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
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
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stripFuriganaMarkup(prompt),
                fontSize = 44.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = MaterialTheme.japaneseFontFamily,
                textAlign = TextAlign.Center
            )
        }

        else -> CourseJapaneseText(
            markup = prompt,
            showFurigana = showFurigana,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)
        )
    }

    notice?.let { NoticeCard(text = it.text, showFurigana = showFurigana) }

    if (question.isOrdering) {
        OrderingInput(question, response.orEmpty(), showFurigana, onRespond)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            question.choices.forEachIndexed { index, choice ->
                val picked = response == listOf(index)
                CourseChoice(
                    state = if (picked) ChoiceState.Selected else ChoiceState.Idle,
                    onClick = { onRespond(if (picked) null else listOf(index)) }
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
                            text = choice,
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
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(64.dp).clip(CircleShape)
                .background(
                    // Listening's own violet.
                    if (canPlay || isPlaying) ExamSection.Listening.tint.color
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
                modifier = Modifier.size(36.dp)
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
                border = MaterialTheme.colorScheme.primary,
                container = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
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
    border: Color,
    container: Color = Color.Transparent,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = container,
        modifier = Modifier.clip(MaterialTheme.shapes.small)
            .border(1.5.dp, border, MaterialTheme.shapes.small)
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

    Box(Modifier.fillMaxSize()) {
    EditorialPage(
        title = if (state.passed) "Passed" else "Not passed yet",
        glyph = "結",
        eyebrow = config.title,
        onBack = onDone
    ) {

        // The score: right answers, the percentage, and pass or fail.
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 8.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${state.correct}/${state.total}",
                    fontSize = 52.sp,
                    lineHeight = 56.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "correct",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${state.percent}%",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (state.passed) "PASS" else "FAIL",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.clip(CircleShape)
                        .background(if (state.passed) success else error)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        EditorialNote(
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
        state.sections.forEach { score ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${score.label}  ${score.japanese}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${score.correct}/${score.total} · ${score.percent}%",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (config.mock && score.section?.let { it in underMinimum } == true) error
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
                TintedProgressBar(
                    fraction = score.correct.toFloat() / score.total.coerceAtLeast(1),
                    color = score.section?.tint?.color ?: MaterialTheme.colorScheme.primary,
                    height = 6
                )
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
            byType.forEach { (name, correct, total) ->
                val grade = typeGrade(correct, total)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 6.dp),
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

        EditorialSection("Mistakes", "復習")
        val wrong = state.total - state.correct
        if (wrong == 0) EditorialNote("No mistakes to review. Well done.") else when (val mistakes = state.mistakes) {
            MistakesState.Idle -> {
                EditorialNote(
                    "Send the kanji, words and grammar you got wrong back to today's reviews. " +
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
            if (!onlyWrong || !question.isCorrect(response)) AnswerReview(index, question, response, state.exam.config.level)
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

@Composable
private fun AnswerReview(index: Int, question: ExamQuestion, response: List<Int>?, level: JlptLevel) {
    val right = question.isCorrect(response)
    val success = MaterialTheme.extraColorScheme.success
    val error = MaterialTheme.colorScheme.error

    val unanswered = response.isNullOrEmpty()
    val verdictColor = if (right) success else error

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 10.dp),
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
                question.passage?.let { "${question.kind.instruction} · ${stripFuriganaMarkup(it.title)}" }
                    ?: question.kind.instruction,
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
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = (if (question.choicesSpoken) "${choiceIndex + 1}  " else "") + stripFuriganaMarkup(choice),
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
            .background(color.copy(alpha = 0.12f))
            .border(1.5.dp, color, RoundedCornerShape(16.dp))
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
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

// endregion
