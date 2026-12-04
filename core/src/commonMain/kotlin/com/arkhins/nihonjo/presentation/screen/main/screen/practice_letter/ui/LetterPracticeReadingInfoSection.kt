package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.ui

import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.foundation.layout.padding
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticePrompt
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.arkhins.nihonjo.presentation.common.ui.kanji.AnimatedKanji
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.LessonPrompt
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.japanese.KanaReading
import com.arkhins.nihonjo.core.speech.speakTextOfReadings
import com.arkhins.nihonjo.presentation.common.PlayPill
import com.arkhins.nihonjo.presentation.common.textDp
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiReadingsContainer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeReviewState

@Composable
fun LetterPracticeReadingInfoSection(
    state: LetterPracticeReviewState.Reading,
    speakKana: (KanaReading) -> Unit,
    modifier: Modifier
) {

    // The kanji stays where it is; its meaning and readings fade in under it and out again
    // on "Hide answer". Keyed by card, so a new card starts covered at once.
    key(state) {
    val alpha = animateFloatAsState(if (state.revealed.value) 1f else 0f, tween(220))
    val clickable = state.revealed.value

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {

        if (state.isLesson) {
            LessonPrompt(
                what = if (state.itemData is LetterPracticeItemData.KanaReadingData) "kana" else "kanji",
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        } else PracticePrompt(
            text = if (state.revealed.value) "Did you know it?" else "What does it mean, and how is it read?",
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )

        // A new one is shown on a panel in its part's colour: kanji red, kana teal.
        val tint = if (state.itemData is LetterPracticeItemData.KanaReadingData) StudyTint.Skill else StudyTint.Kanji
        Box(
            modifier = Modifier.fillMaxWidth()
                .then(
                    if (state.isLesson) Modifier.clip(RoundedCornerShape(28.dp)).background(tint.soft)
                        .padding(vertical = 8.dp)
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = state.itemData.character,
                fontSize = 112.textDp,
                lineHeight = 128.textDp,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = if (state.isLesson) FontWeight.Bold else null,
                color = if (state.isLesson) tint.color else MaterialTheme.colorScheme.onSurface
            )
        }

        // How it is written, when it is being taught: plays once, and again on a tap.
        if (state.isLesson && state.itemData.strokes.isNotEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier.size(112.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    AnimatedKanji(
                        strokes = state.itemData.strokes,
                        modifier = Modifier.fillMaxSize(),
                        autoPlay = true
                    )
                }
                Text(
                    text = "Stroke order · tap to replay",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when (state.itemData) {

            is LetterPracticeItemData.KanaReadingData -> {
                KanaDetails(
                    data = state.itemData,
                    kanaAutoPlay = state.layout.kanaAutoPlay,
                    toggleKanaAutoPlay = {
                        state.layout.run { kanaAutoPlay.value = !kanaAutoPlay.value }
                    },
                    speakKana = speakKana,
                    alpha = alpha,
                    clickable = clickable
                )
            }

            is LetterPracticeItemData.KanjiReadingData -> {
                KanjiDetails(
                    data = state.itemData,
                    alpha = alpha,
                    clickable = clickable
                )
            }

        }

    }
    }

}

@Composable
private fun ColumnScope.KanaDetails(
    data: LetterPracticeItemData.KanaReadingData,
    kanaAutoPlay: State<Boolean>,
    toggleKanaAutoPlay: () -> Unit,
    speakKana: (reading: KanaReading) -> Unit,
    alpha: State<Float>,
    clickable: Boolean
) {

    LetterPracticeKanaInfo(
        kanaSystem = data.kanaSystem,
        reading = data.reading,
        modifier = Modifier.align(Alignment.CenterHorizontally).alpha(alpha.value)
    )

    KanaVoiceMenu(
        autoPlayEnabled = kanaAutoPlay,
        clickable = clickable,
        onAutoPlayToggleClick = toggleKanaAutoPlay,
        onSpeakClick = { speakKana(data.reading) },
        modifier = Modifier.align(Alignment.CenterHorizontally).alpha(alpha.value)
    )

}

@Composable
private fun ColumnScope.KanjiDetails(
    data: LetterPracticeItemData.KanjiReadingData,
    alpha: State<Float>,
    clickable: Boolean
) {

    if (data.meanings.isNotEmpty()) {
        Text(
            text = data.meanings.joinToString(", "),
            fontSize = 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.align(Alignment.CenterHorizontally).alpha(alpha.value)
        )
    }

    KanjiReadingsContainer(
        on = data.on,
        kun = data.kun,
        modifier = Modifier.fillMaxWidth().alpha(alpha.value)
    )

    // The readings said aloud belong to the answer: there only once it shows.
    if (clickable) {
        PlayPill(
            text = remember(data) { speakTextOfReadings(data.on, data.kun) },
            label = "Hear the readings",
            modifier = Modifier.align(Alignment.CenterHorizontally).alpha(alpha.value)
        )
    }

    if (data.variants != null) {
        KanjiVariantsRow(
            variants = data.variants,
            modifier = Modifier.alpha(alpha.value)
        )
    }

}
