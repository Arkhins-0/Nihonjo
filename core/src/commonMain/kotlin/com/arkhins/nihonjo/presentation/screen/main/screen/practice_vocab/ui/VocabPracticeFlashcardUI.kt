package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.speech.speakTextOfWord
import com.arkhins.nihonjo.core.speech.toSpeakText
import com.arkhins.nihonjo.presentation.common.AutoPlaySpeech
import com.arkhins.nihonjo.presentation.common.AutopaddedScrollableColumn
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.theme.Dimens
import com.arkhins.nihonjo.presentation.common.ui.CenteredBoxWithSide
import com.arkhins.nihonjo.presentation.common.ui.FuriganaText
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.FlashcardLessonButtonRow
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.FlashcardPracticeAnswerButtonsRow
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.swipeToAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.LessonPrompt
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswers
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabReviewState

/**
 * A word flashcard. The question never leaves the screen: "Show answer" fades the answer in
 * around it (furigana over the word, the meaning, the sentence's reading and translation),
 * and "Hide answer" covers it again. Everything keeps its place in both states, so the card
 * doesn't jump.
 */
@Composable
fun VocabPracticeFlashcardUI(
    reviewState: VocabReviewState.Flashcard,
    answers: PracticeAnswers,
    onRevealAnswerClick: () -> Unit,
    onHideAnswerClick: () -> Unit,
    onLessonDoneClick: () -> Unit,
    onNextClick: (PracticeAnswer) -> Unit,
    onInfoClick: () -> Unit
) {

    AutopaddedScrollableColumn(
        // Once the answer is shown: swipe left for Again, right for Good.
        modifier = Modifier.fillMaxSize().swipeToAnswer(
            enabled = reviewState.showAnswer.value && !reviewState.isLesson,
            onAgain = { onNextClick(answers.again) },
            onGood = { onNextClick(answers.good) }
        ),
        bottomOverlayContent = {
            if (reviewState.isLesson) {
                // A new word: taught first, so one button and no grades.
                FlashcardLessonButtonRow(onGotItClick = onLessonDoneClick)
            } else {
                FlashcardPracticeAnswerButtonsRow(
                    answers = answers,
                    showAnswer = reviewState.showAnswer,
                    onRevealAnswerClick = onRevealAnswerClick,
                    onAnswerClick = onNextClick,
                    onHideAnswerClick = onHideAnswerClick
                )
            }
        }
    ) {
        // A new card starts covered at once, instead of fading the last card's answer out.
        key(reviewState) {

            val shown = reviewState.showAnswer.value
            // 0 = question only, 1 = answer in view.
            val reveal by animateFloatAsState(if (shown) 1f else 0f, tween(220))
            val textColor = MaterialTheme.colorScheme.onSurface
            val furiganaColor = textColor.copy(alpha = reveal)

            // An answer part: laid out from the start, floated in when revealed.
            fun Modifier.answerPart(): Modifier = this
                .graphicsLayer {
                    alpha = reveal
                    translationY = (1f - reveal) * 10.dp.toPx()
                }
                .then(if (shown) Modifier else Modifier.clearAndSetSemantics { })

            val meaningUI = @Composable { isAnswer: Boolean ->
                CenteredBoxWithSide(
                    modifier = Modifier.widthIn(max = 400.dp).then(if (isAnswer) Modifier.answerPart() else Modifier),
                    placeSideContentAtStart = false,
                    centerContent = {
                        Text(
                            text = reviewState.meaning,
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    sideContent = {
                        IconButton(
                            enabled = shown,
                            onClick = onInfoClick,
                            modifier = Modifier.graphicsLayer { alpha = reveal }
                        ) {
                            Icon(Icons.Default.ArrowOutward, null)
                        }
                    }
                )
            }

            // The word with its furigana: as a question the furigana is there but clear.
            val wordUI = @Composable { isAnswer: Boolean ->
                FuriganaText(
                    furiganaString = reviewState.reading,
                    color = textColor,
                    annotationColor = if (isAnswer) textColor else furiganaColor,
                    alwaysShownParts = reviewState.readingHelp,
                    textStyle = MaterialTheme.typography.displayLarge,
                    annotationTextStyle = MaterialTheme.typography.bodyLarge,
                    modifier = if (isAnswer) Modifier.answerPart() else Modifier
                )
            }

            // The word said aloud belongs to the answer: it keeps its place and floats in with it.
            val wordSpeech = remember(reviewState) {
                val reference = reviewState.vocabReference
                reference.kanaReading?.let { speakTextOfWord(it, reference.kanjiReading) }
                    ?: reviewState.reading.toSpeakText()
            }
            val listenUI = @Composable {
                PlayButton(text = wordSpeech, enabled = shown, modifier = Modifier.answerPart())
            }
            AutoPlaySpeech(wordSpeech, active = shown)

            val sentenceUI = @Composable { isAnswer: Boolean ->
                reviewState.exampleSentence?.let {
                    Spacer(Modifier.height(Dimens.SpacingBig))
                    Column(
                        modifier = Modifier.width(Dimens.ScreenWidth)
                            .then(if (isAnswer) Modifier.answerPart() else Modifier)
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SelectionContainer {
                            FuriganaText(
                                furiganaString = it.furigana,
                                color = textColor,
                                annotationColor = if (isAnswer) textColor else furiganaColor,
                                alwaysShownParts = it.help,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
                                modifier = Modifier.width(Dimens.ScreenWidth)
                            )
                        }
                        Text(
                            text = it.translation,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(Dimens.ScreenWidth)
                                .then(if (isAnswer) Modifier else Modifier.answerPart())
                        )
                        // The sentence said aloud is part of the answer, like the word.
                        PlayButton(
                            text = remember(it) { it.furigana.toSpeakText() },
                            enabled = shown,
                            modifier = Modifier.answerPart()
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                if (reviewState.isLesson) {
                    LessonPrompt("word")
                    Spacer(Modifier.height(Dimens.SpacingMid))
                }

                if (reviewState.showMeaningInFront) {
                    // Question: the meaning. Answer: the word and its sentence.
                    meaningUI(false)
                    Spacer(Modifier.height(8.dp))
                    wordUI(true)
                    listenUI()
                    sentenceUI(true)

                } else {
                    // Question: the word and its sentence, as written. Answer: how they are
                    // read and what they mean.
                    wordUI(false)
                    listenUI()
                    Spacer(Modifier.height(Dimens.SpacingMid))
                    meaningUI(true)
                    sentenceUI(false)
                }

            }

        }
    }

}
