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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic

/*
 * The top of a word, kanji or kana page: the back arrow (and a small action) on the page, then one
 * solid block in the part's colour holding the item itself, with white text on it.
 */

@Composable
fun InfoHero(
    tint: StudyTint,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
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
        HeroBlock(
            color = tint.block,
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp),
            content = content
        )
    }
}

/** A secondary pill on a solid block: a light tint of white with white words, like "Jisho". */
@Composable
fun GhostPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable (Color) -> Unit)? = null
) {
    val haptic = rememberHaptic()
    Row(
        modifier = modifier.clip(CircleShape)
            .background(Color.White.copy(alpha = 0.22f))
            .clickable { haptic(Haptic.Tick); onClick() }
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(text = text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
        icon?.invoke(Color.White)
    }
}

/** A small fact on the block: the part of speech, the kana system. */
@Composable
fun HeroChip(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clip(CircleShape)
            .background(Color.White.copy(alpha = 0.22f))
            .padding(horizontal = 11.dp, vertical = 5.dp)
    )
}

/** "▶ Listen" as a ghost pill; "■ Stop" while it speaks. Hidden without a voice. */
@Composable
fun ListenPill(text: SpeakText, label: String = "Listen") {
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
            .background(Color.White.copy(alpha = 0.22f))
            .clickable { haptic(Haptic.Tick); speech.toggle(text) }
            .heightIn(min = 48.dp)
            .padding(start = 12.dp, end = 16.dp),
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
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

/** A round play button filled with [color] (a block colour), for a sentence. Hidden without a voice. */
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
