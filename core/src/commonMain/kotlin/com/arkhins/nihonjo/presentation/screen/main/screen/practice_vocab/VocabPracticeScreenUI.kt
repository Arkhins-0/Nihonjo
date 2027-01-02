package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.presentation.common.MultiplatformBackHandler
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.snapToBiggerContainerCrossfadeTransitionSpec
import com.arkhins.nihonjo.presentation.common.ui.FancyLoading
import com.arkhins.nihonjo.presentation.common.ui.FuriganaText
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeConfigurationContainer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeConfigurationItemsSelector
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeConfigurationOption
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeEarlyFinishDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeSummaryContainer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeSummaryEmptyList
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeSummaryItem
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeToolbar
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeToolbarState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.VocabPracticeScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabReviewState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabSummaryItem
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.ui.VocabPracticeFlashcardUI
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.ui.VocabPracticeReadingPickerUI
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.ui.VocabPracticeWritingUI

@Composable
fun VocabPracticeScreenUI(
    state: State<ScreenState>,
    onConfigured: () -> Unit,
    onFlashcardAnswerRevealClick: () -> Unit,
    onFlashcardAnswerHideClick: () -> Unit,
    onLessonDoneClick: () -> Unit,
    onReadingPickerAnswerSelected: (String) -> Unit,
    onNext: (PracticeAnswer) -> Unit,
    onInfoClick: (VocabReviewState) -> Unit,
    onSummaryItemClick: (VocabSummaryItem) -> Unit,
    onFeedback: (JapaneseWord) -> Unit,
    navigateBack: () -> Unit,
    finishPractice: () -> Unit
) {

    var showPracticeFinishDialog by rememberSaveable { mutableStateOf(false) }
    if (showPracticeFinishDialog) {
        PracticeEarlyFinishDialog(
            onDismissRequest = { showPracticeFinishDialog = false },
            onConfirmClick = {
                finishPractice()
                showPracticeFinishDialog = false
            }
        )
    }

    val tryNavigateBack = {
        val isSafeToLeave = state.value.let {
            it is ScreenState.Configuration || it is ScreenState.Summary
        }

        if (isSafeToLeave) navigateBack()
        else showPracticeFinishDialog = true
    }

    MultiplatformBackHandler(onBack = tryNavigateBack)

    Scaffold(
        topBar = {
            PracticeToolbar(
                state = state.toPracticeToolbarState(),
                onUpButtonClick = tryNavigateBack,
                celebrate = state.value is ScreenState.Summary,
                tint = StudyTint.Accent
            )
        },
        modifier = Modifier.fillMaxSize()
    ) { paddingValues ->

        AnimatedContent(
            targetState = state.value,
            transitionSpec = snapToBiggerContainerCrossfadeTransitionSpec(),
            modifier = Modifier.fillMaxSize().padding(paddingValues)
        ) {

            when (it) {
                ScreenState.Loading -> {
                    FancyLoading(Modifier.fillMaxSize().wrapContentSize())
                }

                is ScreenState.Configuration -> {
                    ScreenConfiguration(
                        screenState = it,
                        onConfigured = onConfigured
                    )
                }

                is ScreenState.Review -> {
                    ScreenReview(
                        screenState = it,
                        onFlashcardAnswerRevealClick = onFlashcardAnswerRevealClick,
                        onFlashcardAnswerHideClick = onFlashcardAnswerHideClick,
                        onLessonDoneClick = onLessonDoneClick,
                        onAnswerSelected = onReadingPickerAnswerSelected,
                        onNextClick = onNext,
                        onInfoClick = onInfoClick,
                        onFeedbackClick = onFeedback
                    )
                }

                is ScreenState.Summary -> {
                    ScreenSummary(
                        screenState = it,
                        onVocabClick = onSummaryItemClick,
                        onFinishClick = navigateBack
                    )
                }
            }

        }

    }

}

@Composable
private fun State<ScreenState>.toPracticeToolbarState(): State<PracticeToolbarState> {
    return remember {
        derivedStateOf {
            when (val currentValue = value) {
                ScreenState.Loading,
                is ScreenState.Summary -> PracticeToolbarState.Idle

                is ScreenState.Configuration -> PracticeToolbarState.Configuration

                is ScreenState.Review -> PracticeToolbarState.Review(
                    practiceQueueProgress = currentValue.state.value.progress
                )
            }
        }
    }
}

@Composable
private fun ScreenConfiguration(
    screenState: ScreenState.Configuration,
    onConfigured: () -> Unit
) {

    val practiceTypeTitle = resolveString(screenState.practiceType.titleResolver)

    PracticeConfigurationContainer(
        onClick = onConfigured,
        practiceTypeMessage = resolveString { vocabPractice.configurationTitle(practiceTypeTitle) }
    ) {

        PracticeConfigurationItemsSelector(
            state = screenState.cardsSelectorState,
            tint = StudyTint.Accent
        ) {
            when (screenState.practiceType) {
                ScreenVocabPracticeType.Flashcard -> {
                    var translationInFront by screenState.flashcard.translationInFront
                    PracticeConfigurationOption(
                        title = resolveString { vocabPractice.translationInFrontConfigurationTitle },
                        subtitle = resolveString { vocabPractice.translationInFrontConfigurationMessage },
                        checked = translationInFront,
                        onChange = { translationInFront = it },
                        glyph = "訳",
                        tint = StudyTint.Grammar
                    )
                }

                ScreenVocabPracticeType.ReadingPicker -> {
                    var showMeaning by screenState.readingPicker.showMeaning
                    PracticeConfigurationOption(
                        title = resolveString { vocabPractice.readingMeaningConfigurationTitle },
                        subtitle = resolveString { vocabPractice.readingMeaningConfigurationMessage },
                        checked = showMeaning,
                        onChange = { showMeaning = it },
                        glyph = "意",
                        tint = StudyTint.Words
                    )
                }

                ScreenVocabPracticeType.Writing -> {
                    var showKanaReading by screenState.writing.showKanaReading
                    PracticeConfigurationOption(
                        title = resolveString { vocabPractice.writingKanaReadingConfigurationTitle },
                        subtitle = resolveString { vocabPractice.writingKanaReadingConfigurationMessage },
                        checked = showKanaReading,
                        onChange = { showKanaReading = it },
                        glyph = "か",
                        tint = StudyTint.Sentences
                    )
                }
            }
        }

    }

}

@Composable
private fun ScreenReview(
    screenState: ScreenState.Review,
    onFlashcardAnswerRevealClick: () -> Unit,
    onFlashcardAnswerHideClick: () -> Unit,
    onLessonDoneClick: () -> Unit,
    onAnswerSelected: (String) -> Unit,
    onNextClick: (PracticeAnswer) -> Unit,
    onInfoClick: (VocabReviewState) -> Unit,
    onFeedbackClick: (JapaneseWord) -> Unit
) {

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        val reviewState = screenState.state.value
        when (val currentState = reviewState.reviewState) {
            is VocabReviewState.Flashcard -> {
                VocabPracticeFlashcardUI(
                    reviewState = currentState,
                    answers = reviewState.answers,
                    onRevealAnswerClick = onFlashcardAnswerRevealClick,
                    onHideAnswerClick = onFlashcardAnswerHideClick,
                    onLessonDoneClick = onLessonDoneClick,
                    onNextClick = onNextClick,
                    onInfoClick = { onInfoClick(currentState) },
                )
            }

            is VocabReviewState.Reading -> {
                VocabPracticeReadingPickerUI(
                    reviewState = currentState,
                    answers = reviewState.answers,
                    onAnswerSelected = onAnswerSelected,
                    onNextClick = onNextClick,
                    onInfoClick = { onInfoClick(currentState) },
                    onFeedbackClick = onFeedbackClick
                )
            }

            is VocabReviewState.Writing -> {
                VocabPracticeWritingUI(
                    reviewState = currentState,
                    answers = reviewState.answers,
                    answerSelected = onNextClick,
                    onInfoClick = { onInfoClick(currentState) },
                    onFeedbackClick = onFeedbackClick
                )
            }
        }

    }

}

@Composable
private fun ScreenSummary(
    screenState: ScreenState.Summary,
    onVocabClick: (VocabSummaryItem) -> Unit,
    onFinishClick: () -> Unit
) {

    PracticeSummaryContainer(
        practiceDuration = screenState.practiceDuration,
        summaryItemsCount = screenState.results.size,
        onFinishClick = onFinishClick,
        comeBack = remember(screenState) {
            screenState.results.map { item -> item.reading.compounds.joinToString("") { it.text } to item.nextInterval }
        }
    ) {

        screenState.results.takeIf { it.isNotEmpty() }
            ?.forEachIndexed { index, item ->
                PracticeSummaryItem(
                    index = index,
                    header = {
                        FuriganaText(
                            furiganaString = item.reading,
                            modifier = Modifier
                        )
                    },
                    totalReviews = item.totalReviews,
                    nextInterval = item.nextInterval,
                    onClick = { onVocabClick(item) }
                )
            }
            ?: PracticeSummaryEmptyList()

    }

}
