package com.arkhins.nihonjo.presentation.common

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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

/**
 * Says [text] with the device's Japanese voice: ▶, turning into ■ while it speaks.
 * Takes no room at all where there is no voice (desktop, or a phone without one).
 */
@Composable
fun PlayButton(
    text: SpeakText,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true
) {
    val speech = koinInject<JapaneseSpeech>()
    val availability = speech.availability.collectAsState()
    if (availability.value != SpeechAvailability.Ready || text.isBlank) return

    val speaking = speech.speaking.collectAsState()
    val isSpeaking = speaking.value == text

    // Leaving the screen ends what this button started.
    DisposableEffect(text) {
        onDispose { if (speech.speaking.value == text) speech.stop() }
    }

    IconButton(onClick = { speech.toggle(text) }, enabled = enabled, modifier = modifier.size(size)) {
        Icon(
            imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.PlayArrow,
            contentDescription = if (isSpeaking) "Stop" else "Listen",
            tint = tint
        )
    }
}

/** The same button with a label, for a whole passage: "Read aloud", then "Stop". */
@Composable
fun PlayPill(
    text: SpeakText,
    label: String,
    modifier: Modifier = Modifier
) {
    val speech = koinInject<JapaneseSpeech>()
    val availability = speech.availability.collectAsState()
    if (availability.value != SpeechAvailability.Ready || text.isBlank) return

    val isSpeaking = speech.speaking.collectAsState().value == text

    DisposableEffect(text) {
        onDispose { if (speech.speaking.value == text) speech.stop() }
    }

    Row(
        modifier = modifier.clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable { speech.toggle(text) }
            .padding(start = 12.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = if (isSpeaking) "Stop" else label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Says [text] by itself when [active] turns true, if the learner turned on
 * "Play words in practice". Leaving the card cuts it off.
 */
@Composable
fun AutoPlaySpeech(text: SpeakText, active: Boolean) {
    val speech = koinInject<JapaneseSpeech>()
    LaunchedEffect(text, active) {
        if (active) speech.autoPlay(text)
    }
}
