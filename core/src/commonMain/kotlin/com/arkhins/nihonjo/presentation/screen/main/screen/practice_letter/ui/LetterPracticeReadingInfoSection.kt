package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.ui

import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.foundation.layout.padding
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticePrompt
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.arkhins.nihonjo.presentation.common.editorial.tintCard
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.WrongRed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import com.arkhins.nihonjo.presentation.common.AutoPlaySpeech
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

    // A review is one big card: the character, then its meaning and readings fading in under
    // it and out again on "Hide answer". Keyed by card, so a new card starts covered at once.
    // (A new character is taught by LetterPracticeLessonUI instead.)
    key(state) {
    val alpha = animateFloatAsState(if (state.revealed.value) 1f else 0f, tween(220))
    val clickable = state.revealed.value
    // Kanji in the kanji red, kana in teal, as on the word page.
    val tint = StudyTint.Accent

    Column(
        modifier = modifier.padding(top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {

        val twinData = state.itemData as? LetterPracticeItemData.KanjiReadingData
        // Spot the twin: the meaning and readings are the question, the kanji is picked among its look-alikes.
        if (state.twins.isNotEmpty() && twinData != null) TwinFront(state, twinData)
        // The card: the character very large on a plain card that takes the top of the page.
        else Column(
            modifier = Modifier.fillMaxWidth().plainCard(RoundedCornerShape(32.dp))
                .heightIn(min = 250.dp)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            PracticePrompt(
                text = if (state.revealed.value) "Did you know it?" else "What does it mean, and how is it read?",
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Text(
                text = state.itemData.character,
                fontSize = 136.textDp,
                lineHeight = 156.textDp,
                fontFamily = MaterialTheme.japaneseFontFamily,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // The answer on a card of its own, laid out from the start and floated in when revealed.
        Column(
            modifier = Modifier.fillMaxWidth().plainCard(RoundedCornerShape(28.dp))
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Text(
                text = "ANSWER",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = tint.color,
                modifier = Modifier.alpha(alpha.value)
            )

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

}

/**
 * The front of a "spot the twin" card: what the kanji means and how it is read, and the kanji
 * among the ones that look like it. A pick shows the answer; the card is then graded as any other.
 */
@Composable
private fun TwinFront(state: LetterPracticeReviewState.Reading, data: LetterPracticeItemData.KanjiReadingData) {
    val haptic = rememberHaptic()
    val revealed = state.revealed.value
    var picked by remember(state) { mutableStateOf<String?>(null) }
    // "Hide answer" puts the question back as it was.
    LaunchedEffect(revealed) { if (!revealed) picked = null }

    Column(
        modifier = Modifier.fillMaxWidth().plainCard(RoundedCornerShape(32.dp))
            .heightIn(min = 250.dp)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
    ) {
        PracticePrompt(text = if (revealed) "Did you know it?" else "Which kanji is it?")
        Text(
            text = data.meanings.withoutDictionaryNotes().joinToString(", "),
            fontSize = 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )
        val readings = (data.on + data.kun).take(6).joinToString("　")
        if (readings.isNotBlank()) Text(
            text = readings,
            style = MaterialTheme.typography.bodyLarge,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.twins.forEach { kanji ->
                val isAnswer = kanji == data.character
                val shape = RoundedCornerShape(18.dp)
                val tile = when {
                    !revealed -> Modifier.clip(shape).background(MaterialTheme.colorScheme.background)
                    isAnswer -> Modifier.tintCard(StudyTint.Sentences.color, shape)
                    kanji == picked -> Modifier.tintCard(WrongRed, shape)
                    else -> Modifier.clip(shape).background(MaterialTheme.colorScheme.background.copy(alpha = 0.5f))
                }
                Box(
                    modifier = Modifier.weight(1f).aspectRatio(1f).then(tile)
                        .clickable(enabled = !revealed) {
                            picked = kanji
                            haptic(if (isAnswer) Haptic.Confirm else Haptic.Reject)
                            state.revealed.value = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = kanji,
                        fontSize = 40.sp,
                        lineHeight = 48.sp,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        color = when {
                            !revealed -> MaterialTheme.colorScheme.onSurface
                            isAnswer -> StudyTint.Sentences.color
                            kanji == picked -> WrongRed
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        }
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
            text = data.meanings.withoutDictionaryNotes().joinToString(", "),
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

    // The readings said aloud belong to the answer: there only once it shows, and said by themselves
    // as it shows when "Play words in practice" is on, as word cards are.
    val readingsSpeech = remember(data) { speakTextOfReadings(data.on, data.kun) }
    AutoPlaySpeech(readingsSpeech, active = clickable)
    if (clickable) {
        PlayPill(
            text = readingsSpeech,
            label = "Hear the readings",
            modifier = Modifier.align(Alignment.CenterHorizontally).alpha(alpha.value)
        )
    }

    if (data.variants != null) {
        KanjiVariantsRow(
            variants = data.variants,
            modifier = Modifier.alpha(alpha.value),
            chipColor = StudyTint.Accent.color.copy(alpha = 0.22f)
        )
    }

}
