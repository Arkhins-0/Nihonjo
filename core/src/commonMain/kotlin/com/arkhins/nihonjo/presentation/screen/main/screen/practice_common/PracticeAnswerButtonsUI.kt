package com.arkhins.nihonjo.presentation.screen.main.screen.practice_common

import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.srs.SrsAnswer
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import kotlin.time.Duration

data class PracticeAnswers(
    val again: PracticeAnswer,
    val hard: PracticeAnswer,
    val good: PracticeAnswer,
    val easy: PracticeAnswer
)

data class PracticeAnswer(
    val srsAnswer: SrsAnswer,
    val mistakes: Int = 0
)

@Composable
fun PracticeAnswerButtonsContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {

    // Sits on the page itself; the buttons carry their own colour, so no rule above them.
    Column(
        modifier = modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 8.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        content()
    }

}

@Composable
fun PracticeAnswerButtonsRow(
    answers: PracticeAnswers,
    enableKeyboardControls: Boolean = true,
    onClick: (PracticeAnswer) -> Unit,
    modifier: Modifier = Modifier,
    /** Space, when the row has the keyboard: flashcards hide the answer again with it. */
    onSpacebar: (() -> Unit)? = null
) {
    val haptic = rememberHaptic()
    val answer: (PracticeAnswer) -> Unit = {
        haptic(if (it == answers.again) Haptic.Reject else Haptic.Confirm)
        onClick(it)
    }

    val keyboardControlsModifier = if (enableKeyboardControls) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { focusRequester.requestFocus() }

        Modifier.focusable()
            .focusRequester(focusRequester)
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyUp) return@onKeyEvent false
                if (event.key == Key.Spacebar && onSpacebar != null) {
                    onSpacebar()
                    return@onKeyEvent true
                }

                val srsCard = when (event.key) {
                    Key.One -> answers.again
                    Key.Two -> answers.hard
                    Key.Three -> answers.good
                    Key.Four -> answers.easy
                    else -> null
                }

                srsCard?.let { answer(it); true } ?: false
            }
    } else {
        Modifier
    }

    PracticeAnswerButtonsContainer(
        modifier = modifier.then(keyboardControlsModifier)
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState())
                .widthIn(min = 400.dp)
                .padding(horizontal = 16.dp)
                .width(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Solid grade colours: Again red, Hard amber, Good green, Easy blue.
            SrsAnswerButton(
                label = resolveString { commonPractice.againButton },
                interval = answers.again.srsAnswer.card.interval,
                onClick = { answer(answers.again) },
                color = AgainColor
            )
            SrsAnswerButton(
                label = resolveString { commonPractice.hardButton },
                interval = answers.hard.srsAnswer.card.interval,
                onClick = { answer(answers.hard) },
                color = StudyTint.Grammar.light
            )
            SrsAnswerButton(
                label = resolveString { commonPractice.goodButton },
                interval = answers.good.srsAnswer.card.interval,
                onClick = { answer(answers.good) },
                color = StudyTint.Sentences.light
            )
            SrsAnswerButton(
                label = resolveString { commonPractice.easyButton },
                interval = answers.easy.srsAnswer.card.interval,
                onClick = { answer(answers.easy) },
                color = StudyTint.Words.light
            )
        }
    }

}

/** The red of "Again": a little softer than the error red. */
private val AgainColor = Color(0xFFE5484D)

data class ExpandableVocabPracticeAnswersRowState(
    val answers: PracticeAnswers,
    val showButton: Boolean
)

@Composable
fun ExpandablePracticeAnswerButtonsRow(
    state: State<ExpandableVocabPracticeAnswersRowState>,
    onClick: (PracticeAnswer) -> Unit,
    modifier: Modifier = Modifier,
) {

    AnimatedContent(
        targetState = state.value,
        contentKey = {},
        transitionSpec = { fadeIn(snap()) togetherWith fadeOut(snap()) },
        modifier = modifier
    ) { data ->

        val offset = animateFloatAsState(if (data.showButton) 0f else 1f)

        PracticeAnswerButtonsRow(
            answers = data.answers,
            onClick = onClick,
            enableKeyboardControls = data.showButton,
            modifier = Modifier.graphicsLayer { translationY = size.height * offset.value },
        )

    }

}

/**
 * The bottom of a flashcard. Question: one "Show answer" button. Answer: the four grades
 * and a small "Hide answer" above them, which puts the card back as it started; only the
 * grade that is finally picked counts. Space does what the visible button does.
 */
@Composable
fun FlashcardPracticeAnswerButtonsRow(
    answers: PracticeAnswers,
    showAnswer: State<Boolean>,
    onRevealAnswerClick: () -> Unit,
    onAnswerClick: (PracticeAnswer) -> Unit,
    onHideAnswerClick: (() -> Unit)? = null
) {
    val haptic = rememberHaptic()
    // The answer turning over is felt as a page turn.
    val reveal = { haptic(Haptic.Step); onRevealAnswerClick() }

  Column(
      modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background),
      horizontalAlignment = Alignment.CenterHorizontally
  ) {

    if (onHideAnswerClick != null) {
        // Always takes its room, so nothing jumps when it appears.
        val shown = showAnswer.value
        Text(
            text = resolveString { commonPractice.flashcardHideButton },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 6.dp)
                .graphicsLayer { alpha = if (shown) 1f else 0f }
                .clip(CircleShape)
                .background(plainCardColor())
                .then(if (shown) Modifier.clickable { haptic(Haptic.Tick); onHideAnswerClick() } else Modifier)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }

    Box(
        modifier = Modifier.height(IntrinsicSize.Max)
    ) {

        val hiddenButton = @Composable { isVisible: Boolean ->
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }

            SrsWholeRowButton(
                text = resolveString { commonPractice.flashcardRevealButton },
                onClick = reveal,
                modifier = Modifier
                    .graphicsLayer { if (!isVisible) alpha = 0f }
                    .focusable()
                    .focusRequester(focusRequester)
                    .onKeyEvent {
                        if (it.type == KeyEventType.KeyUp && it.key == Key.Spacebar) {
                            reveal()
                            true
                        } else false
                    }
            )

        }

        val revealedButton = @Composable { isVisible: Boolean ->
            PracticeAnswerButtonsRow(
                answers = answers,
                enableKeyboardControls = isVisible,
                onClick = { if (isVisible) onAnswerClick(it) },
                modifier = Modifier.graphicsLayer { if (!isVisible) alpha = 0f },
                onSpacebar = onHideAnswerClick
            )
        }

        // Laying out both for static button size
        when (showAnswer.value) {
            false -> {
                revealedButton(false)
                hiddenButton(true)
            }

            true -> {
                hiddenButton(false)
                revealedButton(true)
            }
        }

    }

  }
}

/**
 * The bottom of a lesson card (a new kanji or word shown with everything visible): one
 * button, because there is nothing to grade yet. The card returns as a question soon after.
 * [color] fills it in the colour of the part being taught; the rose otherwise.
 */
@Composable
fun FlashcardLessonButtonRow(onGotItClick: () -> Unit, color: Color? = null, text: String = "Got it") {
    val haptic = rememberHaptic()
    val gotIt = { haptic(Haptic.Confirm); onGotItClick() }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    // The button fills the height it is given, so it gets exactly its own: without this
    // it grew over the whole card.
    Box(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        SrsWholeRowButton(
            text = text,
            onClick = gotIt,
            color = color,
            modifier = Modifier
                .focusable()
                .focusRequester(focusRequester)
                .onKeyEvent {
                    if (it.type == KeyEventType.KeyUp && (it.key == Key.Spacebar || it.key == Key.Enter)) {
                        gotIt()
                        true
                    } else false
                }
        )
    }
}

/**
 * The line over a lesson card that says this one is being taught, not asked: "NEW KANJI · MEET IT",
 * small capitals in the part's colour.
 */
@Composable
fun LessonPrompt(
    what: String,
    modifier: Modifier = Modifier,
    tint: StudyTint = StudyTint.Accent,
    detail: String? = null
) {
    Text(
        text = listOfNotNull("New $what", detail).joinToString(" · ").uppercase(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        color = tint.color,
        modifier = modifier
    )
}

expect val SrsAnswerButtonTextBlurRadius: Float

@Composable
fun RowScope.SrsAnswerButton(
    label: String,
    interval: Duration,
    color: Color,
    onClick: () -> Unit
) {
    // A solid button in the grade's colour: the grade in bold white, when it comes back under it.
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(22.dp))
            .background(color)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1
        )
        Text(
            text = resolveString { commonPractice.formattedSrsInterval(interval) },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = Color.White.copy(alpha = 0.9f),
            maxLines = 1
        )
    }

}

@Composable
private fun SrsWholeRowButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color? = null
) {

    PracticeAnswerButtonsContainer(modifier = modifier) {

        // The one action before the answer shows: a full-width rose pill, like every main button.
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (color != null) Color.White else MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .fillMaxSize()
                .wrapContentWidth()
                .width(400.dp)
                .padding(horizontal = 16.dp)
                .clip(CircleShape)
                .background(color ?: MaterialTheme.colorScheme.primary)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .wrapContentSize()
        )

    }

}
