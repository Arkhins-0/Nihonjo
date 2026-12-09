package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.presentation.common.AutoPlaySpeech
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.speakText
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.FuriganaText
import com.arkhins.nihonjo.presentation.common.ui.LocalOrientation
import com.arkhins.nihonjo.presentation.common.ui.Orientation
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.ExpandablePracticeAnswerButtonsRow
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.ExpandableVocabPracticeAnswersRowState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswers
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.SelectedReadingAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabReviewState

/**
 * Pick how a word is read. The word sits on the same blue card as a flashcard; once a reading is
 * picked, its meaning, the word said aloud and Details join it under a thin line. The readings
 * are tiles two to a row: the right one turns green, a wrong pick red, the rest fade.
 */
@Composable
fun VocabPracticeReadingPickerUI(
    reviewState: VocabReviewState.Reading,
    answers: PracticeAnswers,
    onInfoClick: () -> Unit,
    onAnswerSelected: (String) -> Unit,
    onNextClick: (PracticeAnswer) -> Unit,
    onFeedbackClick: (JapaneseWord) -> Unit
) {

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(top = 8.dp)
    ) {

        val selectedAnswer by reviewState.selectedAnswer
        val wordTint = StudyTint.Words

        // The pick is felt as right or wrong once it is made (not again when the card comes back).
        val haptic by rememberUpdatedState(rememberHaptic())
        LaunchedEffect(reviewState) {
            snapshotFlow { reviewState.selectedAnswer.value }.drop(1).collect { picked ->
                if (picked != null) haptic(if (picked.isCorrect) Haptic.Confirm else Haptic.Reject)
            }
        }
        val cardShape = RoundedCornerShape(28.dp)

        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp)
                .clip(cardShape)
                .background(wordTint.soft)
                .border(1.dp, wordTint.color.copy(alpha = 0.22f), cardShape)
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FuriganaText(
                furiganaString = reviewState.displayReading.value,
                textStyle = MaterialTheme.typography.displayLarge,
                annotationTextStyle = MaterialTheme.typography.bodyLarge,
            )

            // The word said aloud is the answer here, so it comes after the pick.
            val wordSpeech = remember(reviewState) { reviewState.vocabReference.speakText() }
            if (wordSpeech != null) {
                if (selectedAnswer != null) PlayButton(wordSpeech)
                AutoPlaySpeech(wordSpeech, active = selectedAnswer != null)
            }

            if (selectedAnswer != null || reviewState.showMeaning) {
                Box(
                    Modifier.padding(vertical = 18.dp).fillMaxWidth(0.35f).height(2.dp)
                        .clip(CircleShape).background(wordTint.color.copy(alpha = 0.3f))
                )
                Text(
                    text = reviewState.meaning,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 420.dp)
                )
                if (selectedAnswer != null) {
                    Row(
                        modifier = Modifier.padding(top = 12.dp)
                            .clip(CircleShape)
                            .background(wordTint.color.copy(alpha = 0.14f))
                            .clickable(onClick = onInfoClick)
                            .padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Details", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = wordTint.color)
                        Icon(Icons.Default.ArrowOutward, null, Modifier.padding(start = 4.dp).size(16.dp), wordTint.color)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f).heightIn(min = 24.dp))

        val maxItemsInEachRow = when (LocalOrientation.current) {
            Orientation.Portrait -> 2
            Orientation.Landscape -> 4
        }
        val answerRows = reviewState.answers.chunked(maxItemsInEachRow)

        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            answerRows.forEach { rowAnswers ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowAnswers.forEach { answer ->
                        ReadingAnswerTile(
                            answer = answer,
                            selectedAnswer = selectedAnswer,
                            onClick = { onAnswerSelected(answer) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    val missingSpots = maxItemsInEachRow - rowAnswers.size
                    if (missingSpots != 0) Spacer(Modifier.weight(missingSpots.toFloat()))
                }
            }
        }

        val updatedState = rememberUpdatedState(reviewState to answers)

        ExpandablePracticeAnswerButtonsRow(
            state = remember {
                derivedStateOf {
                    val (state, updatedAnswers) = updatedState.value
                    ExpandableVocabPracticeAnswersRowState(
                        answers = updatedAnswers,
                        showButton = state.selectedAnswer.value != null
                    )
                }
            },
            onClick = {
                val updatedAnswer = it.copy(
                    mistakes = if (selectedAnswer!!.isCorrect) 0 else 1
                )
                onNextClick(updatedAnswer)
            },
            modifier = Modifier.width(IntrinsicSize.Max)
        )
    }
}

/** One reading to pick, on a rounded tile: green when it's the right one, red when picked wrong. */
@Composable
private fun ReadingAnswerTile(
    answer: String,
    selectedAnswer: SelectedReadingAnswer?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    val tint: StudyTint? = when {
        answer == selectedAnswer?.correct -> StudyTint.Sentences
        answer == selectedAnswer?.selected && !selectedAnswer.isCorrect -> StudyTint.Kanji
        else -> null
    }
    val answered = selectedAnswer != null
    Box(
        modifier = modifier.fillMaxSize().heightIn(min = 64.dp)
            .alpha(if (answered && tint == null) 0.45f else 1f)
            .clip(shape)
            .background(tint?.soft ?: MaterialTheme.colorScheme.surfaceContainerLow)
            .border(
                width = if (tint != null) 2.dp else 1.dp,
                color = tint?.color ?: MaterialTheme.colorScheme.outlineVariant,
                shape = shape
            )
            .clickable(enabled = !answered) { onClick() }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = answer,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = MaterialTheme.japaneseFontFamily,
            color = tint?.color ?: MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
    }
}
