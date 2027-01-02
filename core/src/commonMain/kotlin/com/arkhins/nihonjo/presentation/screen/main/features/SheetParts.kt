package com.arkhins.nihonjo.presentation.screen.main.features

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic

/**
 * The top of a status sheet: one flat block in the situation's colour, its kanji big and faint
 * behind the words, the title, what is happening and, while it runs, a bar.
 */
@Composable
internal fun SheetStatusBlock(
    tint: StudyTint,
    glyph: String,
    eyebrow: String,
    title: String,
    message: String,
    /** Null: no bar. Negative: a bar that keeps moving. Otherwise how far it is, 0 to 1. */
    progress: Float? = null,
    note: String? = null
) {
    HeroBlock(color = tint.block, art = glyph) {
        BlockEyebrow(eyebrow)
        Text(
            text = title,
            fontSize = 26.sp,
            lineHeight = 31.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            color = Color.White,
            modifier = Modifier.padding(top = 6.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.padding(top = 8.dp)
        )
        if (progress != null) {
            val bar = Modifier.padding(top = 16.dp).fillMaxWidth().height(6.dp)
            if (progress < 0f) {
                LinearProgressIndicator(
                    modifier = bar,
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.3f),
                    strokeCap = StrokeCap.Round
                )
            } else {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = bar,
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.3f),
                    strokeCap = StrokeCap.Round
                )
            }
        }
        if (note != null) {
            Text(
                text = note,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

/** A quiet sheet button: a plain filled pill, no outline. */
@Composable
internal fun SheetQuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptic = rememberHaptic()
    Box(
        modifier = modifier.fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(CircleShape)
            .background(plainCardColor())
            .clickable { haptic(Haptic.Tick); onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}
