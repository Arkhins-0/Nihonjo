package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.GrammarQuizItem
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.ChoiceState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseBackButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseCard
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseChoice
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseContentMaxWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseJapaneseText
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseMessage
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePrimaryButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseProgressBar
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.FuriganaToggle
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.GrammarLessonContent
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study.GrammarStudyScreenContract.ScreenState

@Composable
fun GrammarStudyScreenUI(
    state: State<ScreenState>,
    navigateBack: () -> Unit,
    onQuizShown: (GrammarStep.Quiz) -> Unit,
    onAnswered: (GrammarStep.Quiz, Boolean) -> Unit,
    onNext: () -> Unit
) {
    var showFurigana by rememberSaveable { mutableStateOf(true) }

    Scaffold { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.fillMaxHeight().widthIn(max = CourseContentMaxWidth)) {

                val session = (state.value as? ScreenState.Studying)?.session

                // Back, how far through the session, and the furigana switch.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CourseBackButton(navigateBack)
                    if (session?.current != null) CourseProgressBar(session.progress, Modifier.weight(1f))
                    else Box(Modifier.weight(1f))
                    FuriganaToggle(showFurigana) { showFurigana = !showFurigana }
                }

                when (val current = state.value) {
                    ScreenState.Loading -> CourseLoading()

                    ScreenState.NothingToStudy -> CourseMessage(
                        title = "Nothing to study right now",
                        body = "No grammar is due and today's new points are done. The grammar list on the Course tab lets you read ahead.",
                        action = "Back",
                        onAction = navigateBack
                    )

                    is ScreenState.Studying -> when (val step = current.session.current) {
                        null -> CourseMessage(
                            title = "Session done",
                            body = "${current.session.pointsRight} of ${current.session.pointsDone} reviews right first time.",
                            action = "Back",
                            onAction = navigateBack
                        )

                        is GrammarStep.Lesson -> LessonStep(step, showFurigana, onNext)

                        is GrammarStep.Quiz -> {
                            LaunchedEffect(step) { onQuizShown(step) }
                            QuizStep(
                                step = step,
                                showFurigana = showFurigana,
                                onAnswered = { onAnswered(step, it) },
                                onNext = onNext
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonStep(step: GrammarStep.Lesson, showFurigana: Boolean, onNext: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        GrammarLessonContent(
            level = step.item.level,
            point = step.item.point,
            showFurigana = showFurigana,
            label = if (step.recap) "One more look" else "New grammar"
        )
        CoursePrimaryButton(
            text = if (step.recap) "Continue" else "Practise it",
            onClick = onNext,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun QuizStep(
    step: GrammarStep.Quiz,
    showFurigana: Boolean,
    onAnswered: (Boolean) -> Unit,
    onNext: () -> Unit
) {
    val quiz = step.quiz
    // Null until answered, then whether the answer was right.
    var result by remember(step) { mutableStateOf<Boolean?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = if (quiz.isOrdering) "Put the parts in order" else "Choose what fits the blank",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        val answered = { correct: Boolean ->
            result = correct
            onAnswered(correct)
        }
        if (quiz.isOrdering) OrderingQuiz(step, quiz, showFurigana, result, answered)
        else ChoiceQuiz(step, quiz, showFurigana, result, answered)

        result?.let { correct ->
            QuizFeedback(step, correct)
            CoursePrimaryButton("Next", onNext)
        }
    }
}

@Composable
private fun ChoiceQuiz(
    step: GrammarStep.Quiz,
    quiz: GrammarQuizItem,
    showFurigana: Boolean,
    result: Boolean?,
    onAnswered: (Boolean) -> Unit
) {
    var picked by remember(step) { mutableStateOf<Int?>(null) }

    CourseJapaneseText(
        markup = quiz.sentence.orEmpty(),
        showFurigana = showFurigana,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        quiz.choices.forEachIndexed { index, choice ->
            CourseChoice(
                state = when {
                    result == null -> ChoiceState.Idle
                    index == quiz.answer -> ChoiceState.Right
                    index == picked -> ChoiceState.Wrong
                    else -> ChoiceState.Dimmed
                },
                onClick = {
                    if (result == null) {
                        picked = index
                        onAnswered(index == quiz.answer)
                    }
                }
            ) {
                // Choices carry readings like the sentence does, and follow the furigana switch.
                CourseJapaneseText(
                    markup = choice,
                    showFurigana = showFurigana,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** The JLPT ★ question: build the sentence from its parts. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderingQuiz(
    step: GrammarStep.Quiz,
    quiz: GrammarQuizItem,
    showFurigana: Boolean,
    result: Boolean?,
    onAnswered: (Boolean) -> Unit
) {
    val order = remember(step) { mutableStateListOf<Int>() }
    // Never offered already in the right order: that would give the answer away.
    val shuffled = remember(step) {
        val inOrder = quiz.parts.indices.toList()
        var candidate = inOrder.shuffled()
        var tries = 0
        while (candidate == inOrder && inOrder.size > 1 && tries++ < 10) candidate = inOrder.shuffled()
        if (candidate == inOrder && inOrder.size > 1) inOrder.reversed() else candidate
    }
    val sentenceStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)
    val success = MaterialTheme.extraColorScheme.success

    CourseCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!quiz.prefix.isNullOrEmpty()) CourseJapaneseText(quiz.prefix, showFurigana, style = sentenceStyle)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(quiz.parts.size) { slot ->
                    val partIndex = order.getOrNull(slot)
                    PartChip(
                        text = partIndex?.let { quiz.parts[it] } ?: "　　",
                        showFurigana = showFurigana,
                        border = when {
                            result == null -> MaterialTheme.colorScheme.outline
                            partIndex == slot -> success
                            else -> MaterialTheme.colorScheme.error
                        },
                        onClick = { if (result == null && partIndex != null) order.remove(partIndex) }
                    )
                }
            }
            if (!quiz.suffix.isNullOrEmpty()) CourseJapaneseText(quiz.suffix, showFurigana, style = sentenceStyle)
        }
    }

    if (result == null) {
        FlowRow(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            shuffled.filter { it !in order }.forEach { index ->
                PartChip(
                    text = quiz.parts[index],
                    showFurigana = showFurigana,
                    border = MaterialTheme.colorScheme.primary,
                    container = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    onClick = { order.add(index) }
                )
            }
        }
        CoursePrimaryButton(
            text = "Check",
            enabled = order.size == quiz.parts.size,
            onClick = { onAnswered(order.toList() == quiz.parts.indices.toList()) }
        )
    } else {
        Text(
            text = stripFuriganaMarkup(quiz.prefix.orEmpty()) + quiz.parts.joinToString("") { stripFuriganaMarkup(it) } +
                    stripFuriganaMarkup(quiz.suffix.orEmpty()),
            style = MaterialTheme.typography.bodyLarge,
            fontFamily = MaterialTheme.japaneseFontFamily,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun QuizFeedback(step: GrammarStep.Quiz, correct: Boolean) {
    val accent = if (correct) MaterialTheme.extraColorScheme.success else MaterialTheme.colorScheme.error
    CourseCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (correct) "Right" else "Not quite",
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
                PlayButton(remember(step) { speakTextOfMarkup(step.quiz.completeSentence()) })
            }
            if (step.quiz.en.isNotBlank()) Text(step.quiz.en, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = "${step.item.level.label} · ${stripFuriganaMarkup(step.item.point.pattern)} · ${step.item.point.meaning}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
        CourseJapaneseText(
            markup = text,
            showFurigana = showFurigana,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}
