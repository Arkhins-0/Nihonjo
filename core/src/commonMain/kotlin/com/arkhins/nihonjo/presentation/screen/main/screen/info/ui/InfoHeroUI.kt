package com.arkhins.nihonjo.presentation.screen.main.screen.info.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeakText
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic

/*
 * The coloured top of a word, kanji or kana page, in the part's soft colour:
 * back on the left, Add on the right, then the item itself set big and centred.
 */

@Composable
fun InfoHero(
    tint: StudyTint,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(tint.soft)
            .padding(bottom = 22.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Rounded.ArrowBackIosNew,
                    contentDescription = "Back",
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.weight(1f))
            actions()
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}

/** A light pill on the hero, like "+ Add" or "Jisho". */
@Composable
fun HeroPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable (Color) -> Unit)? = null
) {
    val haptic = rememberHaptic()
    val content = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier.clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(text = text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = content)
        icon?.invoke(content)
    }
}

/** A small fact on the hero: the level, part of speech, strokes. */
@Composable
fun HeroChip(text: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/** "▶ Listen" filled in the part's colour; "■ Stop" while it speaks. Hidden without a voice. */
@Composable
fun ListenPill(text: SpeakText, tint: StudyTint, label: String = "Listen") {
    val speech = koinInject<JapaneseSpeech>()
    val availability = speech.availability.collectAsState()
    if (availability.value != SpeechAvailability.Ready || text.isBlank) return
    val isSpeaking = speech.speaking.collectAsState().value == text
    val haptic = rememberHaptic()

    // Leaving the page ends what this pill started.
    DisposableEffect(text) {
        onDispose { if (speech.speaking.value == text) speech.stop() }
    }

    Row(
        modifier = Modifier.clip(CircleShape)
            .background(tint.color)
            .clickable { haptic(Haptic.Tick); speech.toggle(text) }
            .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.PlayArrow,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = if (isSpeaking) "Stop" else label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

/** A round play button filled with [color], for a sentence card. Hidden without a voice. */
@Composable
fun TintedPlayButton(text: SpeakText, color: Color, size: Dp = 34.dp) {
    val speech = koinInject<JapaneseSpeech>()
    val availability = speech.availability.collectAsState()
    if (availability.value != SpeechAvailability.Ready || text.isBlank) return
    val isSpeaking = speech.speaking.collectAsState().value == text

    DisposableEffect(text) {
        onDispose { if (speech.speaking.value == text) speech.stop() }
    }

    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(color)
            .clickable { speech.toggle(text) },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.PlayArrow,
            contentDescription = if (isSpeaking) "Stop" else "Listen",
            tint = Color.White,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}
