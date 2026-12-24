package com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import com.arkhins.nihonjo.presentation.common.ui.ContentBadgeChip
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePage
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseRow
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.readingKindLabel
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list.ReadingListScreenContract.ReadingListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list.ReadingListScreenContract.ScreenState

@Composable
fun ReadingListScreenUI(
    level: JlptLevel,
    state: State<ScreenState>,
    navigateBack: () -> Unit,
    onPassageClick: (ReadingListItem) -> Unit
) {
    val loaded = state.value as? ScreenState.Loaded

    CoursePage(
        title = "${level.label} reading",
        subtitle = loaded?.let { state ->
            val locked = state.items.count { it.locked != null }
            "${state.readCount} of ${state.items.size} read" +
                    if (locked > 0) " · $locked open as you learn their kanji" else " · unread first, fewest new words on top"
        },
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

            else -> items(loaded.items, key = { it.id }) { passage ->
                val locked = passage.locked
                CourseRow(
                    title = passage.title,
                    // A passage the course hasn't opened says what it waits for, and stays shut:
                    // its questions are the test of the kanji still to come.
                    description = locked ?: (readingKindLabel(passage.kind) + when (passage.newWords) {
                        null -> ""
                        0 -> " · every word studied"
                        1 -> " · 1 new word"
                        else -> " · ${passage.newWords} new words"
                    }),
                    modifier = Modifier.padding(horizontal = 16.dp).alpha(if (locked != null) 0.55f else 1f),
                    // Reading is the sentences green: a 読 tile, or 知 for a notice to search.
                    glyph = if (passage.kind == "notice") "知" else "読",
                    tint = StudyTint.Sentences,
                    onClick = if (locked != null) null else ({ onPassageClick(passage) }),
                    trailing = {
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        // New or Updated after a lesson download, until opened.
                        if (locked == null) ContentBadgeChip(passage.id)
                        if (locked != null) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Locked",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.outline
                            )
                        } else if (passage.bestScore != null) {
                            Text(
                                text = "${passage.bestScore} / ${passage.questions}",
                                style = MaterialTheme.typography.titleSmall,
                                color = StudyTint.Sentences.color
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = StudyTint.Sentences.color
                            )
                        }
                      }
                    }
                )
            }
        }
    }
}
