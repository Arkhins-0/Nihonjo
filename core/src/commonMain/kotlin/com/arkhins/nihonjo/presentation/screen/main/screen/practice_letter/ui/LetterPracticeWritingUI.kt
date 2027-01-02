package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.rememberBottomSheetScaffoldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.arkhins.nihonjo.presentation.dialog.SaveWordDialog
import com.arkhins.nihonjo.presentation.common.collectAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.app_data.data.formattedVocabDefinition
import com.arkhins.nihonjo.core.app_data.data.withEncodedText
import com.arkhins.nihonjo.core.japanese.KanaReading
import com.arkhins.nihonjo.presentation.common.AppListItemDefaults
import com.arkhins.nihonjo.presentation.common.FuriganaWordHeadline
import com.arkhins.nihonjo.presentation.common.MultiplatformBackHandler
import com.arkhins.nihonjo.presentation.common.clickable
import com.arkhins.nihonjo.presentation.common.copyCentered
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.Dimens
import com.arkhins.nihonjo.presentation.common.trackItemPosition
import com.arkhins.nihonjo.presentation.common.ui.FuriganaText
import com.arkhins.nihonjo.presentation.common.ui.LocalOrientation
import com.arkhins.nihonjo.presentation.common.ui.Material3BottomSheetScaffold
import com.arkhins.nihonjo.presentation.common.ui.Orientation
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.CharacterWritingProgress
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswerButtonsContainer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswerButtonsRow
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswers
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeExampleWord
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeLayoutConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeReviewState

@Composable
fun LetterPracticeWritingUI(
    layoutConfiguration: LetterPracticeLayoutConfiguration.WritingLayoutConfiguration,
    reviewState: LetterPracticeReviewState.Writing,
    onNextClick: (PracticeAnswer) -> Unit,
    speakKana: (KanaReading) -> Unit,
    onWordClick: (JapaneseWord) -> Unit
) {

    // A new character is taught in steps first, as on reading cards; then it is traced.
    if (reviewState.lessonPending.value) {
        var wordToAddToVocabDeck by remember { mutableStateOf<JapaneseWord?>(null) }
        wordToAddToVocabDeck?.let {
            SaveWordDialog(word = it, onDismissRequest = { wordToAddToVocabDeck = null })
        }
        LetterPracticeLessonUI(
            data = reviewState.itemData,
            kanaAutoPlay = layoutConfiguration.kanaAutoPlay,
            examples = reviewState.itemData.examples.collectAsState(),
            speakKana = speakKana,
            onWordClick = onWordClick,
            addWordToDeck = { wordToAddToVocabDeck = it },
            onLessonDoneClick = { reviewState.lessonPending.value = false },
            doneLabel = "Now write it"
        )
        return
    }

    val reviewState = rememberUpdatedState(reviewState)

    val infoSectionState = reviewState.asInfoSectionState(layoutConfiguration)
    val wordsBottomSheetState = reviewState.asWordsBottomSheetState()

    val scaffoldState = rememberBottomSheetScaffoldState()
    val coroutineScope = rememberCoroutineScope()

    if (scaffoldState.bottomSheetState.isExpanded) {
        MultiplatformBackHandler {
            coroutineScope.launch { scaffoldState.bottomSheetState.collapse() }
        }
    }

    val expressionSectionCoordinates = remember { MutableSharedFlow<LayoutCoordinates?>(1) }
    val bottomSheetScaffoldCoordinates = remember { MutableSharedFlow<LayoutCoordinates?>(1) }

    val onExpressionSectionCoordinatesUpdate: (LayoutCoordinates?) -> Unit = {
        coroutineScope.launch { expressionSectionCoordinates.emit(it) }
    }
    val onBottomSheetScaffoldCoordinatesUpdate: (LayoutCoordinates) -> Unit = {
        coroutineScope.launch { bottomSheetScaffoldCoordinates.emit(it) }
    }

    val bottomSheetHeight = letterPracticeWritingWordsBottomSheetHeight(
        scaffoldCoordinates = bottomSheetScaffoldCoordinates,
        expressionSectionCoordinates = expressionSectionCoordinates
    )

    val openBottomSheet: () -> Unit = {
        coroutineScope.launch { scaffoldState.bottomSheetState.expand() }
    }

    val hideBottomSheet: () -> Unit = {
        coroutineScope.launch { scaffoldState.bottomSheetState.collapse() }
    }

    val answersSection: @Composable BoxScope.() -> Unit = {
        AnswerButtons(
            letterWritingButtonsState = reviewState.toAnswerButtonsState(),
            studyCompleted = { reviewState.value.isStudyMode.value = false },
            answerSelected = onNextClick,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (LocalOrientation.current == Orientation.Portrait) {

        Material3BottomSheetScaffold(
            scaffoldState = scaffoldState,
            sheetContent = {
                LetterPracticeWritingWordsBottomSheet(
                    state = wordsBottomSheetState,
                    sheetContentHeight = bottomSheetHeight,
                    hideSheet = hideBottomSheet,
                    onWordClick = onWordClick
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned(onBottomSheetScaffoldCoordinatesUpdate)
        ) {

            val infoSectionBottomPadding = remember { mutableStateOf(0.dp) }

            LetterPracticeWritingInfoSection(
                state = infoSectionState,
                onExpressionsClick = openBottomSheet,
                onExpressionSectionCoordinatesUpdate = onExpressionSectionCoordinatesUpdate,
                speakKana = speakKana,
                extraBottomPaddingState = infoSectionBottomPadding,
                modifier = Modifier.fillMaxSize(),
            )

            LetterPracticeWritingInputSection(
                state = reviewState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .trackItemPosition {
                        infoSectionBottomPadding.value = it.heightFromScreenBottom
                    }
                    .sizeIn(maxWidth = 400.dp)
                    .padding(horizontal = 20.dp)
                    // Room for the answer buttons under the square, so they never cover the strokes.
                    .padding(bottom = AnswerButtonsReservedHeight)
                    .aspectRatio(1f, matchHeightConstraintsFirst = true)
            )

            answersSection()

        }

    } else {

        val infoSection: @Composable RowScope.() -> Unit = {
            Material3BottomSheetScaffold(
                scaffoldState = scaffoldState,
                sheetContent = {
                    LetterPracticeWritingWordsBottomSheet(
                        state = wordsBottomSheetState,
                        sheetContentHeight = bottomSheetHeight,
                        hideSheet = hideBottomSheet,
                        onWordClick = onWordClick
                    )
                },
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(1f)
                    .onGloballyPositioned(onBottomSheetScaffoldCoordinatesUpdate)
            ) {
                LetterPracticeWritingInfoSection(
                    state = infoSectionState,
                    onExpressionsClick = openBottomSheet,
                    onExpressionSectionCoordinatesUpdate = onExpressionSectionCoordinatesUpdate,
                    speakKana = speakKana,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        val inputSection: @Composable RowScope.() -> Unit = {
            LetterPracticeWritingInputSection(
                state = reviewState,
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(1f)
                    .wrapContentSize()
                    .sizeIn(maxWidth = 400.dp)
                    .aspectRatio(1f)
                    .padding(20.dp)
            )
        }

        val (firstSection, secondSection) = when (layoutConfiguration.leftHandedMode) {
            true -> inputSection to infoSection
            false -> infoSection to inputSection
        }

        Box {

            Row(
                modifier = Modifier.fillMaxSize()
            ) {

                firstSection()

                secondSection()

            }

            answersSection()

        }

    }

}


private sealed interface LetterWritingButtonsState {
    object Hidden : LetterWritingButtonsState
    object StudyButtons : LetterWritingButtonsState
    data class DefaultButtons(
        val answers: PracticeAnswers,
        val mistakes: Int
    ) : LetterWritingButtonsState
}

@Composable
private fun State<LetterPracticeReviewState.Writing>.toAnswerButtonsState(): State<LetterWritingButtonsState> =
    remember {
        derivedStateOf {
            val currentState = value
            val writerState = currentState.writerState.value
            val progress = writerState.progress.value

            when {
                progress is CharacterWritingProgress.Completed.Idle -> {
                    if (currentState.isStudyMode.value) LetterWritingButtonsState.StudyButtons
                    else LetterWritingButtonsState.DefaultButtons(
                        answers = currentState.answers,
                        mistakes = progress.mistakes
                    )
                }

                else -> LetterWritingButtonsState.Hidden
            }
        }
    }


/** Space kept under the writing square for the answer buttons (their height plus a margin). */
private val AnswerButtonsReservedHeight = 100.dp

/** How long the last stroke takes to glide into place before the buttons come up. */
private const val LastStrokeSettleMillis = 450L

@Composable
private fun AnswerButtons(
    letterWritingButtonsState: State<LetterWritingButtonsState>,
    studyCompleted: () -> Unit,
    answerSelected: (PracticeAnswer) -> Unit,
    modifier: Modifier
) {

    // The buttons used to appear the instant the last stroke was drawn, covering it while it
    // glided into place. Showing them a moment later lets that last stroke finish in view.
    val shownState = remember { mutableStateOf(letterWritingButtonsState.value) }
    LaunchedEffect(Unit) {
        snapshotFlow { letterWritingButtonsState.value }.collectLatest { target ->
            if (target !is LetterWritingButtonsState.Hidden && shownState.value is LetterWritingButtonsState.Hidden) {
                delay(LastStrokeSettleMillis)
            }
            shownState.value = target
        }
    }

    val buttonsTransition = updateTransition(shownState.value)
    buttonsTransition.AnimatedContent(
        transitionSpec = {
            slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Up) + fadeIn() togetherWith
                    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Down) + fadeOut()
        },
        contentKey = { it !is LetterWritingButtonsState.Hidden },
        modifier = modifier
    ) { writingButtonsState ->

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {

            when (writingButtonsState) {
                LetterWritingButtonsState.Hidden -> {

                }

                LetterWritingButtonsState.StudyButtons -> {
                    PracticeAnswerButtonsContainer {
                        // The one action once the character is learned: a full-width accent pill.
                        val haptic = rememberHaptic()
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .fillMaxWidth()
                                .sizeIn(maxWidth = 400.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable { haptic(Haptic.Press); studyCompleted() }
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = resolveString { letterPractice.studyFinishedButton },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                textAlign = TextAlign.Center
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Default.NavigateNext,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(start = 6.dp).defaultMinSize(24.dp, 24.dp)
                            )
                        }
                    }
                }

                is LetterWritingButtonsState.DefaultButtons -> {
                    PracticeAnswerButtonsRow(
                        answers = writingButtonsState.answers,
                        onClick = {
                            val updatedAnswer = it.copy(mistakes = writingButtonsState.mistakes)
                            answerSelected(updatedAnswer)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun WritingPracticeVocabHeadline(
    word: LetterPracticeExampleWord,
    reveal: Boolean,
    letter: String
) {
    when {
        word.romaji != null -> {
            Text(formattedVocabDefinition(word.romaji, word.word.combinedGlossary()))
        }

        reveal -> {
            FuriganaWordHeadline(
                reading = word.word.reading,
                glossary = word.word.combinedGlossary()
            )
        }

        else -> {
            val text = formattedVocabDefinition(word.word.reading, word.word.combinedGlossary())
                .withEncodedText(letter)
            FuriganaText(text)
        }
    }
}
