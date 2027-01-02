package com.arkhins.nihonjo.presentation.screen.main.screen.info.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import com.arkhins.nihonjo.core.srs.MemoryState
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.ProgressRing
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic

/**
 * How well a kanji or word is remembered, from its reviews: the strength as a ring with its
 * percentage, what it means under it, and the way to set the item aside as already known.
 * Shown only for items that are in a deck.
 */
@Composable
fun InfoMemorySection(memory: MemoryState, onSetKnown: (Boolean) -> Unit) {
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
            .plainCard()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ProgressRing(
                fraction = when {
                    memory.known -> 1f
                    strength == null -> 0f
                    else -> strength / 100f
                },
                color = tint.color,
                track = MaterialTheme.colorScheme.surfaceContainerHighest,
                size = 72.dp,
                stroke = 8.dp
            ) {
                Text(
                    text = when {
                        memory.known -> "済"
                        strength == null -> "–"
                        else -> "$strength%"
                    },
                    fontSize = if (!memory.known && strength != null) 18.sp else 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = tint.color,
                    maxLines = 1
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Your memory",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = when {
                        memory.known -> "Known"
                        strength == null -> "Not studied yet"
                        else -> memory.label ?: "$strength%"
                    },
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        memory.known -> "Left out of lessons and reviews. Its review history is kept."
                        strength == null -> "Memory strength shows after the first review."
                        else -> listOfNotNull(
                            if (memory.reviews == 1) "1 review" else "${memory.reviews} reviews",
                            memory.nextReview?.let(::nextReviewText)
                        ).joinToString(" · ")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
