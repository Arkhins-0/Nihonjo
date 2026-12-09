package com.arkhins.nihonjo.presentation.screen.main.screen.practice_common

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.presentation.common.resources.icon.ExtraIcons
import com.arkhins.nihonjo.presentation.common.resources.icon.Help
import com.arkhins.nihonjo.presentation.common.theme.snapToBiggerContainerCrossfadeTransitionSpec
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiBackground

@Composable
fun CharacterWriterDecorations(
    modifier: Modifier,
    state: State<CharacterWriterState?>,
    content: @Composable BoxScope.() -> Unit
) {

    // A soft red practice square, like the stroke box on the writing review.
    val inputShape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(inputShape)
            // The kanji red, faint, as the stroke box on the review card.
            .background(StudyTint.Kanji.soft, inputShape)
            .border(1.dp, StudyTint.Kanji.color.copy(alpha = 0.22f), inputShape)
            .padding(2.dp)
    ) {
        KanjiBackground(Modifier.fillMaxSize())
        content()
        // The hint, check, undo and play buttons in the kanji red.
        CompositionLocalProvider(LocalContentColor provides StudyTint.Kanji.color) {
            SingleStrokeInputButtons(state)
            MultiStrokeInputButtons(state)
            SummaryButtons(state)
        }
    }

}

@Composable
private fun BoxScope.SingleStrokeInputButtons(state: State<CharacterWriterState?>) {
    val transitionState = remember {
        derivedStateOf {
            val writerState = state.value
            val contentState = writerState?.content?.value
                ?.let { it as? CharacterWriterContent.SingleStrokeInput }
            val progress = writerState?.progress?.value

            contentState?.takeIf { progress == CharacterWritingProgress.Writing }

        }
    }

    val coroutineScope = rememberCoroutineScope()
    val transition = updateTransition(transitionState.value)

    transition.AnimatedContent(
        transitionSpec = snapToBiggerContainerCrossfadeTransitionSpec(),
        modifier = Modifier.align(Alignment.TopEnd)
    ) {
        if (it == null) return@AnimatedContent

        DecorationButton(
            onClick = { coroutineScope.launch { it.notifyHintClick() } }
        ) {
            Icon(ExtraIcons.Help, null, Modifier.size(20.dp))
        }
    }

    transition.AnimatedContent(
        transitionSpec = snapToBiggerContainerCrossfadeTransitionSpec(),
        modifier = Modifier.align(Alignment.BottomEnd)
    ) {
        if (it == null) return@AnimatedContent

        DecorationButton(
            onClick = { it.skipRemainingStrokes() }
        ) {
            Icon(Icons.Default.Check, null, Modifier.size(20.dp))
        }
    }
}


@Composable
private fun BoxScope.MultiStrokeInputButtons(state: State<CharacterWriterState?>) {
    val buttonState = remember {
        derivedStateOf {
            val writerState = state.value
            val contentState = writerState?.content?.value
                ?.let { it as? CharacterWriterContent.MultipleStrokeInput }
            writerState to contentState
        }
    }

    val multipleStrokeButtonsTransition = updateTransition(buttonState.value)
    multipleStrokeButtonsTransition.AnimatedContent(
        contentKey = { (_, contentState) -> contentState },
        transitionSpec = snapToBiggerContainerCrossfadeTransitionSpec(),
        modifier = Modifier.align(Alignment.BottomEnd)
    ) { (writerState, contentState) ->
        if (contentState !is CharacterWriterContent.MultipleStrokeInput.Writing)
            return@AnimatedContent

        DecorationButton(
            onClick = {
                writerState!!.submit(
                    CharacterInputData.MultipleStrokes(
                        characterStrokes = writerState.strokes,
                        inputStrokes = contentState.strokes.value
                    )
                )
            }
        ) {
            Icon(Icons.Default.Check, null, Modifier.size(20.dp))
        }
    }

    multipleStrokeButtonsTransition.AnimatedContent(
        contentKey = { (_, contentState) -> contentState },
        transitionSpec = snapToBiggerContainerCrossfadeTransitionSpec(),
        modifier = Modifier.align(Alignment.BottomStart)
    ) { (_, contentState) ->
        if (contentState !is CharacterWriterContent.MultipleStrokeInput.Writing)
            return@AnimatedContent

        DecorationButton(
            onClick = {
                contentState.strokes.value = contentState.strokes.value.dropLast(1)
            }
        ) {
            Icon(Icons.AutoMirrored.Filled.Undo, null, Modifier.size(20.dp))
        }
    }
}

@Composable
private fun BoxScope.SummaryButtons(state: State<CharacterWriterState?>) {
    val buttonState = remember {
        derivedStateOf {
            val writerState = state.value
            val progress = writerState?.progress?.value
            writerState to progress
        }
    }

    val hintButtonTransition = updateTransition(targetState = buttonState.value)
    hintButtonTransition.AnimatedContent(
        transitionSpec = snapToBiggerContainerCrossfadeTransitionSpec(),
        modifier = Modifier.align(Alignment.TopEnd)
    ) { (writerState, progress) ->
        if (writerState == null || progress == null || progress == CharacterWritingProgress.Writing)
            return@AnimatedContent

        DecorationButton(
            onClick = { writerState.toggleAnimationState() }
        ) {
            val icon = when (progress) {
                is CharacterWritingProgress.Completed.Idle -> Icons.Default.PlayArrow
                is CharacterWritingProgress.Completed.Animating -> Icons.Default.Stop
                CharacterWritingProgress.Writing -> throw IllegalStateException()
            }
            Icon(icon, null, Modifier.size(20.dp))
        }
    }
}

/**
 * A button in a corner of the practice square: the icon in the kanji red on a small white
 * circle with a faint red edge, like the count pill on the review card.
 */
@Composable
private fun DecorationButton(onClick: () -> Unit, icon: @Composable () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.padding(4.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, StudyTint.Kanji.color.copy(alpha = 0.22f), CircleShape)
        ) {
            icon()
        }
    }
}
