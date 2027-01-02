package com.arkhins.nihonjo.presentation.screen.main.screen.practice_common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeakText
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic

/*
 * Small pieces shared by the lesson cards: the step bar over a lesson, and play
 * buttons in the colour of the part being taught.
 */

/** One segment per step of a lesson, filled in the part's colour up to the step in view. */
@Composable
fun LessonStepBar(
    steps: Int,
    current: Int,
    tint: StudyTint,
    modifier: Modifier = Modifier
) {
    val color = tint.color
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(steps) { step ->
            Box(
                Modifier.weight(1f).height(6.dp).clip(CircleShape)
                    .background(if (step <= current) color else empty)
            )
        }
    }
}

/**
 * A round play button filled with a part's colour: ▶, turning into ■ while it speaks.
 * Takes no room where there is no Japanese voice.
 */
@Composable
fun TintedPlayButton(
    text: SpeakText,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    /** The icon: white on a part's colour, or dark on a white disc over a solid block. */
    iconColor: Color = Color.White
) {
    val haptic = rememberHaptic()
    val speech = koinInject<JapaneseSpeech>()
    val availability = speech.availability.collectAsState()
    if (availability.value != SpeechAvailability.Ready || text.isBlank) return

    val isSpeaking = speech.speaking.collectAsState().value == text

    // Leaving the card ends what this button started.
    DisposableEffect(text) {
        onDispose { if (speech.speaking.value == text) speech.stop() }
    }

    Box(
        modifier = modifier.size(size).clip(CircleShape).background(color)
            .clickable { haptic(Haptic.Tick); speech.toggle(text) },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.PlayArrow,
            contentDescription = if (isSpeaking) "Stop" else "Listen",
            tint = iconColor,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

/** "▶ Listen" as a solid pill in a part's colour. */
@Composable
fun TintedListenPill(
    text: SpeakText,
    color: Color,
    modifier: Modifier = Modifier,
    label: String = "Listen"
) {
    val haptic = rememberHaptic()
    val speech = koinInject<JapaneseSpeech>()
    val availability = speech.availability.collectAsState()
    if (availability.value != SpeechAvailability.Ready || text.isBlank) return

    val isSpeaking = speech.speaking.collectAsState().value == text

    DisposableEffect(text) {
        onDispose { if (speech.speaking.value == text) speech.stop() }
    }

    Row(
        modifier = modifier.clip(CircleShape)
            .background(color)
            .clickable { haptic(Haptic.Tick); speech.toggle(text) }
            .padding(start = 12.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.PlayArrow,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = if (isSpeaking) "Stop" else label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}
