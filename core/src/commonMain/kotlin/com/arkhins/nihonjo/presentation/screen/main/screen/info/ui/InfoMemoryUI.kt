package com.arkhins.nihonjo.presentation.screen.main.screen.info.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import com.arkhins.nihonjo.core.srs.MemoryState
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialProgressBar
import com.arkhins.nihonjo.presentation.common.editorial.EditorialRow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.TileState

/**
 * How well a kanji or word is remembered, from its reviews, and the way to set it aside
 * as already known. Shown only for items that are in a deck.
 */
@Composable
fun InfoMemorySection(memory: MemoryState, onSetKnown: (Boolean) -> Unit) {
    Column {
        EditorialSection("Your memory", "憶")
        if (memory.known) {
            EditorialRow(
                glyph = "済",
                title = "Marked as known",
                detail = "Left out of lessons and reviews. Its review history is kept.",
                state = TileState.Done,
                onClick = { onSetKnown(false) },
                trailing = { EditorialChip("Undo") }
            )
            return@Column
        }
        val strength = memory.strength
        if (strength == null) {
            EditorialRow(glyph = "憶", title = "Not studied yet", detail = "Memory strength shows after the first review.")
        } else {
            EditorialRow(
                glyph = "憶",
                title = "Memory strength · $strength%",
                detail = listOfNotNull(
                    memory.label,
                    if (memory.reviews == 1) "1 review" else "${memory.reviews} reviews",
                    memory.nextReview?.let(::nextReviewText)
                ).joinToString(" · ")
            )
            EditorialProgressBar(
                fraction = strength / 100f,
                modifier = Modifier.padding(horizontal = EditorialMargin).padding(bottom = 8.dp)
            )
        }
        EditorialRow(
            glyph = "知",
            title = "I know this already",
            detail = "Takes it out of lessons and reviews. You can undo this here.",
            onClick = { onSetKnown(true) },
            trailing = { EditorialChip("Mark") }
        )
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
