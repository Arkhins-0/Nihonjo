package com.arkhins.nihonjo.presentation.screen.main.screen.info.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import com.arkhins.nihonjo.core.srs.MemoryState
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic

/**
 * How well a kanji or word is remembered, from its reviews, as one card with a
 * coloured bar; and the way to set it aside as already known. Shown only for
 * items that are in a deck.
 */
@Composable
fun InfoMemorySection(memory: MemoryState, onSetKnown: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val strength = memory.strength
    // Green when it holds, amber when it fades, red when it is nearly gone.
    val tint = when {
        memory.known -> StudyTint.Sentences
        strength == null -> StudyTint.Neutral
        strength >= 70 -> StudyTint.Sentences
        strength >= 40 -> StudyTint.Grammar
        else -> StudyTint.Kanji
    }

    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp)
            .padding(top = 14.dp, bottom = 4.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Your memory",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = when {
                        memory.known -> "Known"
                        strength == null -> "Not studied yet"
                        else -> "$strength%"
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = tint.color
                )
            }
            if (!memory.known && strength != null) {
                Box(
                    Modifier.padding(top = 8.dp).fillMaxWidth().height(6.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Box(
                        Modifier.fillMaxWidth((strength / 100f).coerceIn(0f, 1f)).height(6.dp)
                            .clip(CircleShape).background(tint.color)
                    )
                }
            }
            Text(
                text = when {
                    memory.known -> "Left out of lessons and reviews. Its review history is kept."
                    strength == null -> "Memory strength shows after the first review."
                    else -> listOfNotNull(
                        memory.label,
                        if (memory.reviews == 1) "1 review" else "${memory.reviews} reviews",
                        memory.nextReview?.let(::nextReviewText)
                    ).joinToString(" · ")
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        if (memory.known) {
            MemoryAction(
                title = "Marked as known",
                detail = "Tap Undo to bring it back to lessons and reviews.",
                chip = "Undo",
                onClick = { onSetKnown(false) }
            )
        } else {
            MemoryAction(
                title = "I know this already",
                detail = "Takes it out of lessons and reviews. You can undo this here.",
                chip = "Mark",
                onClick = { onSetKnown(true) }
            )
        }
    }
}

@Composable
private fun MemoryAction(title: String, detail: String, chip: String, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        EditorialChip(chip, emphasis = true)
    }
}

private fun nextReviewText(next: Instant): String {
    val hours = (next - Clock.System.now()).inWholeHours
    return when {
        hours < 0 -> "review is due"
        hours < 20 -> "next review today"
        hours < 44 -> "next review tomorrow"
        else -> "next review in ${(hours + 12) / 24} days"
    }
}
