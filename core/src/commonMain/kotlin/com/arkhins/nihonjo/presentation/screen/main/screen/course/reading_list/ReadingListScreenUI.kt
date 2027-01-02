package com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.DoneStamp
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialTabs
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.ProgressRing
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.ui.ContentBadgeChip
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePage
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.readingKindLabel
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list.ReadingListScreenContract.ReadingListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list.ReadingListScreenContract.ScreenState

private enum class ReadingFilter(val label: String) { All("All"), ToRead("To read"), Read("Read"), Locked("Locked") }

@Composable
fun ReadingListScreenUI(
    level: JlptLevel,
    state: State<ScreenState>,
    navigateBack: () -> Unit,
    onPassageClick: (ReadingListItem) -> Unit
) {
    val loaded = state.value as? ScreenState.Loaded
    var filter by remember { mutableStateOf(ReadingFilter.All) }

    CoursePage(
        title = "${level.label} reading",
        glyph = "読",
        onBack = navigateBack
    ) {
        when {
            loaded == null -> item { CourseLoading(Modifier.padding(top = 48.dp)) }

            loaded.items.isEmpty() -> item {
                Text(
                    text = "No reading passages for ${level.label} in this version yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp)
                )
            }

            else -> {
                val total = loaded.items.size
                val read = loaded.readCount
                val lockedCount = loaded.items.count { it.locked != null }
                val next = loaded.items.firstOrNull { it.locked == null && it.bestScore == null }
                item {
                    HeroBlock(
                        color = StudyTint.Sentences.block,
                        art = "読",
                        modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                BlockEyebrow(if (next == null) "${level.label} reading" else "${level.label} reading · next up")
                                Text(
                                    text = next?.title ?: "Nothing left to read now",
                                    fontSize = 26.sp,
                                    lineHeight = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp,
                                    color = Color.White,
                                    maxLines = 2,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                Text(
                                    text = if (lockedCount > 0) "$lockedCount open as you learn their kanji"
                                    else "Unread first, fewest new words on top",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.86f),
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            ProgressRing(
                                fraction = read.toFloat() / total,
                                color = Color.White,
                                track = Color.White.copy(alpha = 0.25f),
                                size = 84.dp
                            ) {
                                Text(
                                    text = "${read * 100 / total}%",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                        Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                            Figure("$read", "read", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f))
                            Figure("$total", "passages", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f))
                            if (lockedCount > 0) {
                                Figure("$lockedCount", "locked", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f))
                            }
                        }
                        if (next != null) {
                            HeroPill("Read next", Modifier.padding(top = 18.dp)) { onPassageClick(next) }
                        }
                    }
                }
                item {
                    Column {
                        Spacer(Modifier.height(16.dp))
                        EditorialTabs(
                            options = ReadingFilter.entries,
                            selected = filter,
                            label = { it.label },
                            onSelect = { filter = it }
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
                val shown = when (filter) {
                    ReadingFilter.All -> loaded.items
                    ReadingFilter.ToRead -> loaded.items.filter { it.locked == null && it.bestScore == null }
                    ReadingFilter.Read -> loaded.items.filter { it.bestScore != null }
                    ReadingFilter.Locked -> loaded.items.filter { it.locked != null }
                }
                if (shown.isEmpty()) {
                    item {
                        Text(
                            text = "Nothing here.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 8.dp)
                        )
                    }
                }
                // Groups of eight keep the list lazy while each group reads as one card.
                items(shown.chunked(8), key = { group -> group.first().id }) { group ->
                    ListGroup(Modifier.padding(bottom = 10.dp)) {
                        group.forEach { passage ->
                            val locked = passage.locked
                            ListRow(
                                // Reading is the sentences green: a 読 tile, or 知 for a notice to search.
                                glyph = if (passage.kind == "notice") "知" else "読",
                                title = passage.title,
                                // A passage the course hasn't opened says what it waits for, and stays shut:
                                // its questions are the test of the kanji still to come.
                                detail = locked ?: (readingKindLabel(passage.kind) + when (passage.newWords) {
                                    null -> ""
                                    0 -> " · every word studied"
                                    1 -> " · 1 new word"
                                    else -> " · ${passage.newWords} new words"
                                }),
                                color = StudyTint.Sentences.block,
                                value = if (locked == null && passage.bestScore != null) "${passage.bestScore}/${passage.questions}" else null,
                                state = when {
                                    locked != null -> TileState.Locked
                                    passage.bestScore != null -> TileState.Done
                                    else -> TileState.Open
                                },
                                onClick = if (locked != null) null else ({ onPassageClick(passage) }),
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (locked != null) {
                                            Icon(
                                                Icons.Rounded.Lock, "Locked", Modifier.size(18.dp),
                                                MaterialTheme.colorScheme.outline
                                            )
                                        } else {
                                            // New or Updated after a lesson download, until opened.
                                            ContentBadgeChip(passage.id)
                                            if (passage.bestScore != null) DoneStamp(StudyTint.Sentences.block, size = 26.dp)
                                            else Icon(
                                                Icons.Rounded.ChevronRight, null, Modifier.size(22.dp),
                                                MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
