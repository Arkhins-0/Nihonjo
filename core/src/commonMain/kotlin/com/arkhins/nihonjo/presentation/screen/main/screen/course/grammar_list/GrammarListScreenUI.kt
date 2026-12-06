package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import com.arkhins.nihonjo.presentation.common.ui.ContentBadgeChip
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.grammarKeys
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePage
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseRow
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list.GrammarListScreenContract.GrammarListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list.GrammarListScreenContract.ScreenState

@Composable
fun GrammarListScreenUI(
    level: JlptLevel,
    state: State<ScreenState>,
    navigateBack: () -> Unit,
    onPointClick: (GrammarListItem) -> Unit
) {
    val loaded = state.value as? ScreenState.Loaded

    CoursePage(
        title = "${level.label} grammar",
        subtitle = loaded?.let { "${it.startedCount} of ${it.items.size} started" },
        glyph = "文",
        onBack = navigateBack
    ) {
        when {
            loaded == null -> item { CourseLoading(Modifier.padding(top = 48.dp)) }

            loaded.items.isEmpty() -> item {
                Text(
                    text = "No grammar for ${level.label} in this version yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp)
                )
            }

            else -> {
                item {
                    Text(
                        text = "The course brings new points in this order. Open one to read ahead.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 32.dp, end = 32.dp, bottom = 8.dp)
                    )
                }
                items(loaded.items, key = { it.id }) { point ->
                    CourseRow(
                        title = point.pattern,
                        description = point.meaning,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        // The point's own words on an amber tile: は for 〜は〜です.
                        glyph = remember(point.pattern) { grammarKeys(point.pattern).lastOrNull()?.let(::tileGlyph) ?: "文" },
                        tint = StudyTint.Grammar,
                        onClick = { onPointClick(point) },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                // New or Updated after a lesson download, until opened.
                                ContentBadgeChip(point.id)
                                Icon(
                                    imageVector = if (point.started) Icons.Rounded.Check else Icons.Rounded.ChevronRight,
                                    contentDescription = if (point.started) "Started" else null,
                                    modifier = Modifier.size(24.dp),
                                    tint = StudyTint.Grammar.color
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

/**
 * What a point's tile shows: a word of up to two letters whole (は, どれ), else its first sound,
 * with the small kana that belongs to it (じゃ of じゃありません, で of でした), never a cut word.
 */
private fun tileGlyph(key: String): String = when {
    key.length <= 2 -> key
    key[1] in "ゃゅょぁぃぅぇぉャュョァィゥェォ" -> key.take(2)
    else -> key.take(1)
}
