package com.arkhins.nihonjo.presentation.screen.main.screen.exam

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
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.exam.ExamConfig
import com.arkhins.nihonjo.core.exam.ExamQuestion
import com.arkhins.nihonjo.core.exam.PassMark
import com.arkhins.nihonjo.presentation.common.InvertedButton
import com.arkhins.nihonjo.presentation.common.MultiplatformBackHandler
import com.arkhins.nihonjo.presentation.common.PullUpAlert
import com.arkhins.nihonjo.presentation.common.PullUpSheet
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialProgressBar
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

    // Back asks first: leaving loses the answers.
    MultiplatformBackHandler { confirmLeave = true }

    if (confirmLeave) {
        PullUpAlert(
            title = "Leave the test?",
            message = "Your answers so far are lost and nothing is saved to your history.",
            confirmLabel = "Leave",
            onConfirm = { confirmLeave = false; onLeave() },
            dismissLabel = "Keep going",
            onDismiss = { confirmLeave = false },
            destructive = true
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
            IconButton(onClick = { confirmLeave = true }) { Icon(Icons.Rounded.Close, "Leave the test") }
            Spacer(Modifier.weight(1f))
            FuriganaToggle(showFurigana) { showFurigana = !showFurigana }
            state.secondsLeft?.let { TimerPill(it) }
            Text(
                text = "${state.current + 1} / ${questions.size}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { showNavigator = true }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }

        Column(Modifier.padding(horizontal = EditorialMargin, vertical = 8.dp)) {
            Text(
                text = "${question.section.japanese}  ${question.section.label.uppercase()}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.size(8.dp))
            EditorialProgressBar(state.answeredCount.toFloat() / questions.size)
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
                    onRespond = { viewModel.answer(question.id, it) }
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
                            if (answered) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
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
                        color = if (answered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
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
    onRespond: (List<Int>?) -> Unit
) {
    question.passage?.let { passage ->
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

    // Short prompts (a word or a kanji) are shown large; sentences at reading size.
    val prompt = question.prompt
    when {
        prompt.isBlank() -> Unit
        !question.promptIsJapanese -> Text(
            text = prompt,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        stripFuriganaMarkup(prompt).length <= 8 && question.passage == null -> Box(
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
                    Text(
                        text = stripFuriganaMarkup(choice),
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = if (question.choicesAreJapanese) 18.sp else 16.sp,
                        fontFamily = if (question.choicesAreJapanese) MaterialTheme.japaneseFontFamily else null,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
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
        Text(
            text = stripFuriganaMarkup(text),
            style = MaterialTheme.typography.titleMedium,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Medium,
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
    var showAnswers by remember { mutableStateOf(false) }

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
                if (config.mock) append(" and ${PassMark.sectionMinimum}% in every part")
                append(". Took ${state.seconds / 60} min ${state.seconds % 60} s.")
            }
        )

        EditorialSection("By part", "内訳")
        state.sections.forEach { score ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${score.section.label}  ${score.section.japanese}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${score.correct}/${score.total} · ${score.percent}%",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (config.mock && score.percent < PassMark.sectionMinimum) error
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
                EditorialProgressBar(score.correct.toFloat() / score.total.coerceAtLeast(1), height = 6)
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

        EditorialSection("Answers", "答え")
        if (!showAnswers) {
            OutlinedButton(
                onClick = { showAnswers = true },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin).heightIn(min = 52.dp)
            ) { Text("Show every answer", fontWeight = FontWeight.Bold) }
        } else {
            state.exam.questions.forEachIndexed { index, question ->
                AnswerReview(index, question, state.answers[question.id])
            }
        }

        Spacer(Modifier.size(12.dp))
        InvertedButton(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 8.dp)
        ) { Text("Done") }
    }
}

@Composable
private fun AnswerReview(index: Int, question: ExamQuestion, response: List<Int>?) {
    val right = question.isCorrect(response)
    val success = MaterialTheme.extraColorScheme.success
    val error = MaterialTheme.colorScheme.error

    fun textOf(answer: List<Int>?): String = when {
        answer.isNullOrEmpty() -> "Not answered"
        question.isOrdering -> answer.joinToString("") { stripFuriganaMarkup(question.parts[it]) }
        else -> stripFuriganaMarkup(question.choices[answer.first()])
    }

    val rightAnswer = if (question.isOrdering) question.parts.indices.toList() else listOf(question.answer)

    CourseCard(modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${index + 1}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            Text(
                question.kind.instruction,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            EditorialChip(if (right) "Right" else "Wrong", emphasis = !right)
        }
        val prompt = when {
            question.isOrdering -> stripFuriganaMarkup(question.prefix.orEmpty()) + "＿＿" + stripFuriganaMarkup(question.suffix.orEmpty())
            else -> stripFuriganaMarkup(question.prompt)
        }
        if (prompt.isNotBlank()) {
            Spacer(Modifier.size(6.dp))
            Text(
                prompt,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = if (question.promptIsJapanese) MaterialTheme.japaneseFontFamily else null
            )
        }
        Spacer(Modifier.size(6.dp))
        if (!right) {
            Text("Your answer: ${textOf(response)}", style = MaterialTheme.typography.bodyLarge, color = error)
        }
        Text(
            "Answer: ${textOf(rightAnswer)}",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = success
        )
        question.explanation?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.size(4.dp))
            Text(
                stripFuriganaMarkup(it),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// endregion
