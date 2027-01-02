package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.ui

import com.arkhins.nihonjo.presentation.common.editorial.solid
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.ui.rememberPitchAccent
import com.arkhins.nihonjo.presentation.common.ui.PitchKana
import com.arkhins.nihonjo.presentation.common.ui.SayItButton
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.foundation.layout.heightIn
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
    // A word taught again with its kanji is already known: nothing to guess.
    val guessFirst = remember(reviewState) {
        reviewState.isLesson && !reviewState.withKanjiAgain && reviewState.readingHelp.isEmpty() &&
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
                FlashcardLessonButtonRow(onGotItClick = { guessing = false }, color = StudyTint.Accent.solid, text = "Show me")
            } else if (reviewState.isLesson) {
                // A new word: taught first, so one button and no grades.
                FlashcardLessonButtonRow(onGotItClick = onLessonDoneClick, color = StudyTint.Accent.solid)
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

            val haptic = rememberHaptic()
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

            val wordTint = StudyTint.Accent

            // The meaning in full (up to four lines).
            val meaningUI = @Composable { isAnswer: Boolean ->
                Text(
                    text = reviewState.meaning,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 420.dp).then(if (isAnswer) Modifier.answerPart() else Modifier)
                )
            }

            // Details, once the answer shows.
            val detailsUI = @Composable {
                Row(
                    modifier = Modifier.graphicsLayer { alpha = reveal }
                        .clip(CircleShape)
                        .background(wordTint.color.copy(alpha = 0.14f))
                        .clickable(enabled = shown) { haptic(Haptic.Tick); onInfoClick() }
                        .padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Details", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = wordTint.color)
                    Icon(Icons.Default.ArrowOutward, null, Modifier.padding(start = 4.dp).size(16.dp), wordTint.color)
                }
            }

            // The word with its furigana: as a question the furigana is there but clear. Set very large.
            val wordUI = @Composable { isAnswer: Boolean ->
                FuriganaText(
                    furiganaString = reviewState.reading,
                    color = textColor,
                    annotationColor = if (isAnswer) textColor else furiganaColor,
                    alwaysShownParts = reviewState.readingHelp,
                    textStyle = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp, lineHeight = 72.sp),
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
                    Column(
                        modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp)
                            .then(if (isAnswer) Modifier.answerPart() else Modifier)
                            .plainCard(RoundedCornerShape(28.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // 例 Example, as a small label over the sentence.
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlyphTile("例", StudyTint.Sentences.block, 24.dp, fontSize = 12.sp)
                            Text(
                                text = "EXAMPLE",
                                style = MaterialTheme.typography.labelMedium,
                                letterSpacing = 1.5.sp,
                                color = StudyTint.Sentences.color
                            )
                        }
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                // The question: one big plain card that takes the top of the page.
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp)
                        .plainCard(RoundedCornerShape(32.dp))
                        .heightIn(min = 240.dp)
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (reviewState.showMeaningInFront) {
                        // Question: the meaning.
                        meaningUI(false)
                    } else {
                        // Question: the word as written.
                        wordUI(false)
                        listenUI()
                    }
                }

                // The answer on a card of its own, laid out from the start so nothing jumps, shown when revealed.
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp)
                        .graphicsLayer { alpha = reveal }
                        .plainCard(RoundedCornerShape(28.dp))
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (reviewState.showMeaningInFront) "READING" else "MEANING",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = wordTint.color
                    )
                    if (reviewState.showMeaningInFront) {
                        // Answer: how it is written and read.
                        wordUI(true)
                        listenUI()
                    } else {
                        // Answer: what it means.
                        meaningUI(true)
                    }
                    detailsUI()
                }

                // Its sentence on a card of its own: as written in the question, read and translated in the answer.
                sentenceUI(reviewState.showMeaningInFront)

            }

        }
    }

}

/**
 * A new word, taught on one solid word-blue block that builds it from its kanji (電 + 車 = 電車),
 * then a plain card with its reading, meaning and a Listen pill, and its sentence on a plain card.
 *
 * A course word with a kanji not met yet is taught in kana, with one line saying how it is
 * written; once its kanji are met it comes back here under "Now with its kanji".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordLesson(
    reviewState: VocabReviewState.Flashcard,
    guessing: Boolean,
    wordSpeech: SpeakText,
    onInfoClick: () -> Unit
) {
    val wordTint = StudyTint.Accent
    val written = remember(reviewState) { reviewState.reading.compounds.joinToString("") { it.text } }
    // Every kanji in order, a repeated one too: 日曜日 is 日 + 曜 + 日.
    val kanji = remember(written) { written.filter { it.isKanji() }.map { it.toString() } }
    val kana = remember(reviewState) {
        reviewState.vocabReference.kanaReading
            ?: reviewState.reading.compounds.joinToString("") { it.annotation ?: it.text }
    }
    val soft = Color.White.copy(alpha = 0.86f)

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {

        // The one solid block: the word and what it is made of.
        HeroBlock(color = wordTint.solid, modifier = Modifier.widthIn(max = 520.dp)) {

            if (reviewState.withKanjiAgain) {
                // A word met in kana, now with its kanji.
                BlockEyebrow("Now with its kanji")
            } else {
                BlockEyebrow("New word")
                val detail = when {
                    kanji.isEmpty() -> null
                    // Kanji not met yet carry their reading on the card; then they aren't "known".
                    reviewState.readingHelp.isEmpty() -> "built from kanji you know"
                    else -> "built from its kanji"
                }
                if (detail != null) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = soft
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // The kanji adding up to the word. A word that is one kanji alone is just its tile.
            // Everything sits on one 64dp line at the top, so the meanings under the kanji tiles
            // don't push those tiles above the signs and the word.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (kanji.isNotEmpty() && written != kanji.singleOrNull()) {
                    kanji.forEachIndexed { index, character ->
                        if (index > 0) BuildSign("+", Modifier.align(Alignment.Top))
                        // Each kanji with what it means under it: the word is worked out from them.
                        Column(
                            modifier = Modifier.align(Alignment.Top),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(Modifier.height(64.dp), contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier.size(60.dp)
                                        .clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = character,
                                        fontSize = 32.sp,
                                        fontFamily = MaterialTheme.japaneseFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                            reviewState.kanjiMeanings.getOrNull(index)?.takeIf { it.isNotEmpty() && reviewState.kanjiMeanings.size == kanji.size }?.let { meaning ->
                                Text(
                                    text = meaning,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = soft,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 84.dp).padding(top = 4.dp)
                                )
                            }
                        }
                    }
                    BuildSign("=", Modifier.align(Alignment.Top))
                }
                Box(
                    modifier = Modifier.align(Alignment.Top).height(64.dp)
                        .clip(RoundedCornerShape(18.dp)).background(Color.White)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = written,
                        fontSize = 32.sp,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = wordTint.solid,
                        maxLines = 1
                    )
                }
            }

            // Taught in kana for now: how it is written, learned with its kanji later.
            reviewState.writtenLater?.let { writtenForm ->
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Written $writtenForm. You'll learn it with its kanji later.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = soft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // While guessing, only the kanji and the word: the rest comes with Show me.
        if (guessing) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)
                    .plainCard(RoundedCornerShape(28.dp))
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "What might it mean?",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Guess from its kanji, then tap Show me. A wrong guess still helps it stick.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            return@Column
        }

        // Its reading and meaning on a plain card, with the word said aloud.
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)
                .plainCard(RoundedCornerShape(28.dp))
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // The reading with its pitch where it's known: a line over the high part.
            val accent = rememberPitchAccent(reviewState.vocabReference.kanjiReading, kana)
            if (accent != null) {
                PitchKana(
                    kana = kana,
                    accent = accent,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 17.sp,
                    letterSpacing = 1.sp
                )
            } else if (kana != written) {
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
            TintedListenPill(text = wordSpeech, color = wordTint.solid)
        }

        // The word used in a sentence, on a plain card with its own play button.
        reviewState.exampleSentence?.let { sentence ->
            Row(
                modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth()
                    .plainCard(RoundedCornerShape(24.dp))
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
                // Say it back: the phone checks it and shows its pitch beside the voice's.
                SayItButton(sentence.furigana, StudyTint.Sentences)
                TintedPlayButton(
                    text = remember(sentence) { sentence.furigana.toSpeakText() },
                    color = StudyTint.Sentences.block,
                    size = 36.dp
                )
            }
        }
    }
}

@Composable
private fun BuildSign(sign: String, modifier: Modifier = Modifier) {
    // As tall as the tiles, so the sign sits level with their middle.
    Box(modifier.height(64.dp), contentAlignment = Alignment.Center) {
        Text(
            text = sign,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.7f)
        )
    }
}

