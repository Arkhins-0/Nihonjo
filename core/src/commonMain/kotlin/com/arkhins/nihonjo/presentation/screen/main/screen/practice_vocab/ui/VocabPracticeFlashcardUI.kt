package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.japanese.isKanji
import com.arkhins.nihonjo.core.speech.SpeakText
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.TintedListenPill
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.TintedPlayButton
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

    // A new word made of two or more kanji already known is guessed first: what might 電車
    // mean? Working it out from its kanji, even wrongly, makes the answer stick better than
    // only reading it, and it practises reading new words from their kanji.
    val guessFirst = remember(reviewState) {
        reviewState.isLesson && reviewState.readingHelp.isEmpty() &&
                reviewState.reading.compounds.joinToString("") { it.text }.filter { it.isKanji() }.toSet().size >= 2
    }
    var guessing by remember(reviewState) { mutableStateOf(guessFirst) }

    AutopaddedScrollableColumn(
        // Once the answer is shown: swipe left for Again, right for Good.
        modifier = Modifier.fillMaxSize().swipeToAnswer(
            enabled = reviewState.showAnswer.value && !reviewState.isLesson,
            onAgain = { onNextClick(answers.again) },
            onGood = { onNextClick(answers.good) }
        ),
        bottomOverlayContent = {
            if (reviewState.isLesson && guessing) {
                FlashcardLessonButtonRow(onGotItClick = { guessing = false }, color = StudyTint.Words.color, text = "Show me")
            } else if (reviewState.isLesson) {
                // A new word: taught first, so one button and no grades.
                FlashcardLessonButtonRow(onGotItClick = onLessonDoneClick, color = StudyTint.Words.color)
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

            if (reviewState.isLesson) {
                WordLesson(reviewState = reviewState, guessing = guessing, wordSpeech = wordSpeech, onInfoClick = onInfoClick)
            } else Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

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

/**
 * A new word, shown built from its kanji (電 + 車 = 電車) in the word blue, then its reading,
 * meaning and a Listen pill, and its sentence on a soft green card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordLesson(
    reviewState: VocabReviewState.Flashcard,
    guessing: Boolean,
    wordSpeech: SpeakText,
    onInfoClick: () -> Unit
) {
    val wordTint = StudyTint.Words
    val written = remember(reviewState) { reviewState.reading.compounds.joinToString("") { it.text } }
    val kanji = remember(written) { written.filter { it.isKanji() }.map { it.toString() }.distinct() }
    val kana = remember(reviewState) {
        reviewState.vocabReference.kanaReading
            ?: reviewState.reading.compounds.joinToString("") { it.annotation ?: it.text }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        LessonPrompt(
            what = "word",
            tint = wordTint,
            detail = when {
                kanji.isEmpty() -> null
                // Kanji not met yet carry their reading on the card; then they aren't "known".
                reviewState.readingHelp.isEmpty() -> "built from kanji you know"
                else -> "built from its kanji"
            }
        )

        Spacer(Modifier.height(20.dp))

        // The kanji adding up to the word. A word that is one kanji alone is just its tile.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (kanji.isNotEmpty() && written != kanji.singleOrNull()) {
                kanji.forEachIndexed { index, character ->
                    if (index > 0) BuildSign("+", Modifier.align(Alignment.CenterVertically))
                    // Each kanji with what it means under it: the word is worked out from them.
                    Column(
                        modifier = Modifier.align(Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(60.dp)
                                .clip(RoundedCornerShape(18.dp)).background(StudyTint.Kanji.soft),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = character,
                                fontSize = 32.sp,
                                fontFamily = MaterialTheme.japaneseFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = StudyTint.Kanji.color
                            )
                        }
                        reviewState.kanjiMeanings[character]?.let { meaning ->
                            Text(
                                text = meaning,
                                style = MaterialTheme.typography.labelMedium,
                                color = StudyTint.Kanji.color,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 84.dp).padding(top = 4.dp)
                            )
                        }
                    }
                }
                BuildSign("=", Modifier.align(Alignment.CenterVertically))
            }
            Box(
                modifier = Modifier.align(Alignment.CenterVertically).height(64.dp)
                    .clip(RoundedCornerShape(18.dp)).background(wordTint.color)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = written,
                    fontSize = 32.sp,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // While guessing, only the kanji and the word: the rest comes with Show me.
        if (guessing) {
            Text(
                text = "What might it mean?",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Guess from its kanji, then tap Show me. A wrong guess still helps it stick.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            return@Column
        }

        if (kana != written) {
            Text(
                text = kana,
                fontSize = 17.sp,
                fontFamily = MaterialTheme.japaneseFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        CenteredBoxWithSide(
            modifier = Modifier.widthIn(max = 400.dp),
            placeSideContentAtStart = false,
            centerContent = {
                Text(
                    text = reviewState.meaning,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            sideContent = {
                IconButton(onClick = onInfoClick) { Icon(Icons.Default.ArrowOutward, "About this word") }
            }
        )

        Spacer(Modifier.height(10.dp))
        TintedListenPill(text = wordSpeech, color = wordTint.color)

        // The word used in a sentence, on a soft green card with its own play button.
        reviewState.exampleSentence?.let { sentence ->
            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(StudyTint.Sentences.soft)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SelectionContainer {
                        FuriganaText(
                            furiganaString = sentence.furigana,
                            color = MaterialTheme.colorScheme.onSurface,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Text(
                        text = sentence.translation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TintedPlayButton(
                    text = remember(sentence) { sentence.furigana.toSpeakText() },
                    color = StudyTint.Sentences.color,
                    size = 36.dp
                )
            }
        }
    }
}

@Composable
private fun BuildSign(sign: String, modifier: Modifier = Modifier) {
    Text(
        text = sign,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.outline,
        modifier = modifier
    )
}

