package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study

import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.AnswerWhy
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.NewWordsRow
import com.arkhins.nihonjo.presentation.common.editorial.BurstColors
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.GrammarQuizItem
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.ChoiceState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseBackButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseCard
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseContentMaxWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseJapaneseText
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseMessage
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePrimaryButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseProgressBar
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.FuriganaToggle
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.GrammarLessonContent
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.GrammarLessonPager
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.GrammarSentence
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.WrongRed
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.courseChoiceColors
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study.GrammarStudyScreenContract.ScreenState

@Composable
fun GrammarStudyScreenUI(
    state: State<ScreenState>,
    navigateBack: () -> Unit,
    onQuizShown: (GrammarStep.Quiz) -> Unit,
    onAnswered: (GrammarStep.Quiz, Boolean, Int?) -> Unit,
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
                    if (session?.current != null) {
                        CourseProgressBar(session.progress, Modifier.weight(1f), color = StudyTint.Grammar.color)
                    } else Box(Modifier.weight(1f))
                    FuriganaToggle(showFurigana, tint = StudyTint.Grammar) { showFurigana = !showFurigana }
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
                        null -> Box(Modifier.fillMaxSize()) {
                            // The end of a session is felt as well as seen.
                            val doneHaptic = rememberHaptic()
                            LaunchedEffect(Unit) { doneHaptic(Haptic.Success) }
                            CourseMessage(
                                title = "Session done",
                                body = "${current.session.pointsRight} of ${current.session.pointsDone} reviews right first time.",
                                action = "Back",
                                onAction = navigateBack
                            )
                            ColorBurst(originY = 0.25f, colors = BurstColors)
                        }

                        is GrammarStep.Lesson -> LessonStep(step, showFurigana, onNext)

                        is GrammarStep.Quiz -> {
                            LaunchedEffect(step) { onQuizShown(step) }
                            QuizStep(
                                step = step,
                                showFurigana = showFurigana,
                                onAnswered = { correct, picked -> onAnswered(step, correct, picked) },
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
    // A new point is taught page by page where it has a lesson; a recap stays the one-page look.
    if (!step.recap && step.item.point.lesson.isNotEmpty()) {
        GrammarLessonPager(
            level = step.item.level,
            point = step.item.point,
            showFurigana = showFurigana,
            doneLabel = "Practise it",
            onDone = onNext
        )
        return
    }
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
            modifier = Modifier.padding(horizontal = 16.dp),
            color = StudyTint.Grammar.light
        )
    }
}

@Composable
private fun QuizStep(
    step: GrammarStep.Quiz,
    showFurigana: Boolean,
    onAnswered: (Boolean, Int?) -> Unit,
    onNext: () -> Unit
) {
    val quiz = step.quiz
    // Null until answered, then whether the answer was right.
    var result by remember(step) { mutableStateOf<Boolean?>(null) }
    // The choice picked, for saying why it doesn't fit.
    var picked by remember(step) { mutableStateOf<Int?>(null) }
    var peek by remember(step) { mutableStateOf(false) }
    val haptic = rememberHaptic()

    if (peek) {
        MultiplatformDialog(onDismissRequest = { peek = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp)
            ) {
                GrammarLessonContent(step.item.level, step.item.point, showFurigana)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = (if (quiz.isOrdering) "Put the parts in order" else "Choose what fits the blank").uppercase(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = StudyTint.Grammar.color,
                modifier = Modifier.weight(1f)
            )
            // A look back at the point's lesson, without leaving the question.
            Text(
                text = "See lesson",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = StudyTint.Grammar.color,
                modifier = Modifier.clip(RoundedCornerShape(12.dp))
                    .background(StudyTint.Grammar.soft)
                    .clickable { peek = true }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }

        val answered = { correct: Boolean, choice: Int? ->
            // Right is felt as a confirm, wrong as a firmer buzz.
            haptic(if (correct) Haptic.Confirm else Haptic.Reject)
            picked = choice
            result = correct
            onAnswered(correct, choice)
        }
        if (quiz.isOrdering) OrderingQuiz(step, quiz, showFurigana, result, answered)
        else ChoiceQuiz(step, quiz, showFurigana, result, answered)

        result?.let { correct ->
            QuizFeedback(step, correct, picked)
            CoursePrimaryButton("Next", onNext, color = StudyTint.Grammar.light)
        }
    }
}

@Composable
private fun ChoiceQuiz(
    step: GrammarStep.Quiz,
    quiz: GrammarQuizItem,
    showFurigana: Boolean,
    result: Boolean?,
    onAnswered: (Boolean, Int?) -> Unit
) {
    var picked by remember(step) { mutableStateOf<Int?>(null) }
    val amber = StudyTint.Grammar

    // The sentence on its card, the blank underlined in amber; once answered, the pick is in it.
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
            .padding(horizontal = 18.dp, vertical = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        GrammarSentence(
            markup = quiz.sentence.orEmpty(),
            showFurigana = showFurigana,
            tint = amber,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            blankFill = picked?.let { quiz.choices.getOrNull(it) },
            blankColor = when (result) {
                null -> null
                true -> StudyTint.Sentences.color
                false -> WrongRed
            }
        )
    }

    // Words in the sentence not studied yet, with their meaning, before answering.
    NewWordsRow(quiz.words, Modifier.padding(horizontal = 8.dp))

    // The choices as big tiles, two by two.
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        quiz.choices.indices.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { index ->
                    val state = when {
                        result == null -> if (picked == index) ChoiceState.Selected else ChoiceState.Idle
                        index == quiz.answer -> ChoiceState.Right
                        index == picked -> ChoiceState.Wrong
                        else -> ChoiceState.Dimmed
                    }
                    ChoiceTile(
                        choice = quiz.choices[index],
                        state = state,
                        showFurigana = showFurigana,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (result == null) {
                                picked = index
                                onAnswered(index == quiz.answer, index)
                            }
                        }
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** One choice as a big tile: picked in amber, then right green or wrong red. */
@Composable
private fun ChoiceTile(
    choice: String,
    state: ChoiceState,
    showFurigana: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = courseChoiceColors(state, StudyTint.Grammar)
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(if (state == ChoiceState.Idle) MaterialTheme.colorScheme.surfaceContainerLowest else colors.container)
            .border(
                1.5.dp,
                if (state == ChoiceState.Idle || state == ChoiceState.Dimmed) MaterialTheme.colorScheme.outlineVariant
                else colors.border,
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        // Choices carry readings like the sentence does, and follow the furigana switch.
        CourseJapaneseText(
            markup = choice,
            showFurigana = showFurigana,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            color = colors.content
        )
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
    onAnswered: (Boolean, Int?) -> Unit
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
    val success = StudyTint.Sentences.color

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
                            else -> WrongRed
                        },
                        onClick = { if (result == null && partIndex != null) order.remove(partIndex) }
                    )
                }
            }
            if (!quiz.suffix.isNullOrEmpty()) CourseJapaneseText(quiz.suffix, showFurigana, style = sentenceStyle)
        }
    }

    NewWordsRow(quiz.words, Modifier.padding(horizontal = 8.dp))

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
                    border = StudyTint.Grammar.color,
                    container = StudyTint.Grammar.soft,
                    onClick = { order.add(index) }
                )
            }
        }
        CoursePrimaryButton(
            text = "Check",
            enabled = order.size == quiz.parts.size,
            onClick = { onAnswered(order.toList() == quiz.parts.indices.toList(), null) },
            color = StudyTint.Grammar.light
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
private fun QuizFeedback(step: GrammarStep.Quiz, correct: Boolean, picked: Int?) {
    val accent = if (correct) StudyTint.Sentences.color else WrongRed
    CourseCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (correct) "Right" else "Not quite",
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
                PlayButton(remember(step) { speakTextOfMarkup(step.quiz.completeSentence()) }, tint = StudyTint.Grammar.color)
            }
            if (step.quiz.en.isNotBlank()) Text(step.quiz.en, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = "${step.item.level.label} · ${stripFuriganaMarkup(step.item.point.pattern)} · ${step.item.point.meaning}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AnswerWhy(
                choices = step.quiz.choices,
                answer = step.quiz.answer,
                picked = picked,
                reasons = step.quiz.reasons,
                why = step.quiz.why,
                wrongColor = WrongRed,
                modifier = Modifier.padding(top = 6.dp)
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
