package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.ui

import com.arkhins.nihonjo.presentation.common.editorial.solid
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.TintedPlayButton
import androidx.compose.ui.graphics.Color
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.speech.speakTextOfWord
import com.arkhins.nihonjo.presentation.common.AutopaddedScrollableColumn
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.ui.CenteredBoxWithSide
import com.arkhins.nihonjo.presentation.common.ui.LocalOrientation
import com.arkhins.nihonjo.presentation.common.ui.Orientation
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.CharacterWriter
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.CharacterWriterDecorations
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.CharacterWritingProgress
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.ExpandablePracticeAnswerButtonsRow
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.ExpandableVocabPracticeAnswersRowState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswers
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabCharacterWritingData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabReviewState

@Composable
fun VocabPracticeWritingUI(
    reviewState: VocabReviewState.Writing,
    answers: PracticeAnswers,
    answerSelected: (PracticeAnswer) -> Unit,
    onInfoClick: () -> Unit,
    onFeedbackClick: (JapaneseWord) -> Unit
) {

    AutoSwitchSelectedItemLaunchedEffect(reviewState)

    val handleAnswer = { answer: PracticeAnswer ->
        val updatedAnswer = answer.copy(
            mistakes = reviewState.charactersData
                .filterIsInstance<VocabCharacterWritingData.WithStrokes>()
                .map { it.writerState.progress.value }
                .filterIsInstance<CharacterWritingProgress.Completed>()
                .sumOf { it.mistakes }
        )
        answerSelected(updatedAnswer)
    }

    val revealAnswer = remember(reviewState) {
        derivedStateOf {
            reviewState.charactersData.filterIsInstance<VocabCharacterWritingData.WithStrokes>()
                .all { it.writerState.progress.value is CharacterWritingProgress.Completed }
        }
    }

    val showAnswerButtons = remember(reviewState) {
        derivedStateOf {
            reviewState.charactersData.filterIsInstance<VocabCharacterWritingData.WithStrokes>()
                .all { it.writerState.progress.value is CharacterWritingProgress.Completed.Idle }
        }
    }

    val updatedState = rememberUpdatedState(showAnswerButtons to answers)

    val answersRowState = remember {
        derivedStateOf {
            val (updatedShowNextButtonState, updatedAnswers) = updatedState.value
            ExpandableVocabPracticeAnswersRowState(
                answers = updatedAnswers,
                showButton = updatedShowNextButtonState.value
            )
        }
    }

    val selectedReviewState = rememberUpdatedState(reviewState.selected.value)

    Box(
        modifier = Modifier.fillMaxSize()
    ) {

        when (LocalOrientation.current) {
            Orientation.Portrait -> {
                AutopaddedScrollableColumn(
                    modifier = Modifier.fillMaxSize(),
                    bottomOverlayContent = {
                        Input(
                            state = selectedReviewState,
                            modifier = Modifier.fillMaxWidth()
                                .padding(20.dp)
                                .wrapContentSize()
                                .widthIn(max = 400.dp)
                                .aspectRatio(1f, matchHeightConstraintsFirst = true)
                        )
                    }
                ) {

                    Progress(
                        reviewState = reviewState,
                        onInfoClick = onInfoClick,
                        revealAnswer = revealAnswer,
                        modifier = Modifier.fillMaxSize().padding(20.dp)
                    )

                }
            }

            Orientation.Landscape -> {
                Row {

                    Progress(
                        reviewState = reviewState,
                        onInfoClick = onInfoClick,
                        revealAnswer = revealAnswer,
                        modifier = Modifier.weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                    )

                    Input(
                        state = selectedReviewState,
                        modifier = Modifier.weight(1f)
                            .fillMaxHeight()
                            .padding(20.dp)
                            .wrapContentSize()
                            .widthIn(max = 400.dp)
                            .aspectRatio(1f, matchHeightConstraintsFirst = true)
                    )

                }
            }
        }

        ExpandablePracticeAnswerButtonsRow(
            state = answersRowState,
            onClick = handleAnswer,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

    }

}

@Composable
private fun Progress(
    reviewState: VocabReviewState.Writing,
    revealAnswer: State<Boolean>,
    onInfoClick: () -> Unit,
    modifier: Modifier,
) {

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {

        // What to write, on one solid word-blue block: the meaning big, its reading when shown, the
        // word said aloud, and Details once it's written.
        val wordTint = StudyTint.Accent
        val haptic = rememberHaptic()
        HeroBlock(
            color = wordTint.solid,
            modifier = Modifier.widthIn(max = 480.dp)
        ) {
            Text(
                text = reviewState.meaning,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = Color.White,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )

            if (reviewState.showKanaReading) {
                Text(
                    text = reviewState.kanaReading,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontSize = 20.sp,
                    color = Color.White.copy(alpha = 0.86f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Hearing the word names it, so it is offered with the reading or once the word is written.
            val showListen = reviewState.showKanaReading || revealAnswer.value
            if (showListen || revealAnswer.value) {
                Row(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showListen) {
                        TintedPlayButton(
                            text = remember(reviewState) { speakTextOfWord(reviewState.kanaReading, reviewState.vocabReference.kanjiReading) },
                            color = Color.White,
                            iconColor = wordTint.solid
                        )
                    }
                    if (revealAnswer.value) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f))
                                .clickable { haptic(Haptic.Tick); onInfoClick() }
                                .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Details", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White)
                            Icon(Icons.Default.ArrowOutward, null, Modifier.padding(start = 4.dp).size(16.dp), Color.White)
                        }
                    }
                }
            }
        }

        val lazyListState = rememberLazyListState()
        AutoscrollCharacterIndicatorRowLaunchedEffect(reviewState, lazyListState)

        LazyRow(
            modifier = Modifier,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            state = lazyListState
        ) {

            items(reviewState.charactersData) {
                CharacterStateIndicator(
                    characterData = it,
                    selectedState = reviewState.selected
                )
            }

        }
    }

}

@Composable
private fun Input(
    state: State<VocabCharacterWritingData>,
    modifier: Modifier
) {

    CharacterWriterDecorations(
        modifier = modifier,
        state = remember {
            derivedStateOf {
                state.value.let { it as? VocabCharacterWritingData.WithStrokes }?.writerState
            }
        }
    ) {

        Crossfade(
            targetState = state.value
        ) {

            when (it) {
                is VocabCharacterWritingData.NoStrokes -> {}
                is VocabCharacterWritingData.WithStrokes -> CharacterWriter(
                    state = it.writerState,
                    modifier = Modifier.fillMaxSize()
                )
            }

        }

    }

}

private enum class CharacterWritingDisplayState { NoWritingData, Writing, Correct, Failed }

@Composable
private fun CharacterStateIndicator(
    characterData: VocabCharacterWritingData,
    selectedState: MutableState<VocabCharacterWritingData>
) {

    val state = when (characterData) {
        is VocabCharacterWritingData.NoStrokes -> {
            CharacterWritingDisplayState.NoWritingData
        }

        is VocabCharacterWritingData.WithStrokes -> {
            when (val status = characterData.writerState.progress.value) {
                CharacterWritingProgress.Writing -> {
                    CharacterWritingDisplayState.Writing
                }

                is CharacterWritingProgress.Completed -> {
                    if (status.isCorrect) CharacterWritingDisplayState.Correct
                    else CharacterWritingDisplayState.Failed
                }

            }
        }
    }

    val borderColor = when (state) {
        CharacterWritingDisplayState.NoWritingData,
        CharacterWritingDisplayState.Writing -> MaterialTheme.colorScheme.surfaceVariant

        CharacterWritingDisplayState.Failed -> MaterialTheme.colorScheme.error
        CharacterWritingDisplayState.Correct -> MaterialTheme.extraColorScheme.success
    }

    val textColor = when (state) {
        CharacterWritingDisplayState.NoWritingData -> MaterialTheme.colorScheme
            .onSurface.copy(alpha = 0.6f)

        CharacterWritingDisplayState.Writing -> MaterialTheme.colorScheme.onSurfaceVariant
        CharacterWritingDisplayState.Correct,
        CharacterWritingDisplayState.Failed -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = Modifier.width(IntrinsicSize.Max),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {

        Text(
            text = characterData.character,
            color = textColor,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(
                    enabled = state != CharacterWritingDisplayState.NoWritingData
                ) { selectedState.value = characterData }
                .background(plainCardColor())
                // The edge only says how the character went: right or wrong.
                .then(
                    if (state == CharacterWritingDisplayState.Correct || state == CharacterWritingDisplayState.Failed)
                        Modifier.border(2.dp, borderColor, RoundedCornerShape(14.dp)) else Modifier
                )
                .wrapContentSize()
        )

        Box(
            Modifier.fillMaxWidth()
                .height(2.dp)
                .padding(horizontal = 4.dp)
                .clip(CircleShape)
                .background(
                    when (characterData == selectedState.value) {
                        true -> MaterialTheme.colorScheme.onSurface
                        false -> MaterialTheme.colorScheme.surface
                    }
                )
        )

    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
private fun AutoSwitchSelectedItemLaunchedEffect(reviewState: VocabReviewState.Writing) {
    LaunchedEffect(reviewState) {
        val completedItemIndexes = mutableSetOf<Int>()
        val selectedStateToIndexFlow = snapshotFlow {
            val selected = reviewState.selected.value
            val index = reviewState.charactersData.indexOf(selected)
            selected to index
        }

        selectedStateToIndexFlow.filter { (state, index) -> !completedItemIndexes.contains(index) }
            // Filters selected data with completed statuses only
            .flatMapLatest { (state: VocabCharacterWritingData, index: Int) ->
                if (state !is VocabCharacterWritingData.WithStrokes)
                    return@flatMapLatest flow<Int> { }

                val writingStatusFlow = snapshotFlow { state.writerState.progress.value }
                writingStatusFlow.filterIsInstance<CharacterWritingProgress.Completed>()
                    .map { index }
            }
            .onEach { index ->
                completedItemIndexes.add(index)
                delay(800)
                val nextState = reviewState.charactersData
                    .filterIsInstance<VocabCharacterWritingData.WithStrokes>()
                    .find { it.writerState.progress.value !is CharacterWritingProgress.Completed }
                    ?: return@onEach
                reviewState.selected.value = nextState
            }
            .collect()
    }
}

@Composable
fun AutoscrollCharacterIndicatorRowLaunchedEffect(
    reviewState: VocabReviewState.Writing,
    lazyListState: LazyListState
) {
    LaunchedEffect(reviewState) {
        snapshotFlow { reviewState.selected.value }
            .collectLatest {
                val index = reviewState.charactersData.indexOf(it)

                val offset = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull()
                    ?.size?.times(3) ?: return@collectLatest

                val firstVisibleItemIndex = lazyListState.firstVisibleItemIndex
                if (index < firstVisibleItemIndex + 3)
                    lazyListState.animateScrollToItem(index, -offset)

                val lastVisibleItemIndex = lazyListState.layoutInfo.visibleItemsInfo.last().index
                if (index > lastVisibleItemIndex - 3)
                    lazyListState.animateScrollToItem(index, offset)
            }
    }
}
