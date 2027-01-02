package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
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
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.grammarKeys
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list.GrammarListScreenContract.GrammarListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list.GrammarListScreenContract.ScreenState

private enum class GrammarFilter(val label: String) { All("All"), ToLearn("To learn"), Started("Started") }

@Composable
fun GrammarListScreenUI(
    level: JlptLevel,
    state: State<ScreenState>,
    navigateBack: () -> Unit,
    onPointClick: (GrammarListItem) -> Unit
) {
    val loaded = state.value as? ScreenState.Loaded
    var filter by remember { mutableStateOf(GrammarFilter.All) }

    CoursePage(
        title = "${level.label} grammar",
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
                val total = loaded.items.size
                val started = loaded.startedCount
                val next = loaded.items.firstOrNull { !it.started }
                item {
                    HeroBlock(
                        color = StudyTint.Grammar.block,
                        art = "文",
                        modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                BlockEyebrow(if (next == null) "${level.label} grammar" else "${level.label} grammar · next up")
                                Text(
                                    text = next?.pattern ?: "All started",
                                    fontSize = 28.sp,
                                    lineHeight = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.6).sp,
                                    color = Color.White,
                                    maxLines = 2,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                if (next != null) {
                                    Text(
                                        text = next.meaning,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White.copy(alpha = 0.86f),
                                        maxLines = 2
                                    )
                                }
                            }
                            ProgressRing(
                                fraction = started.toFloat() / total,
                                color = Color.White,
                                track = Color.White.copy(alpha = 0.25f),
                                size = 84.dp
                            ) {
                                Text(
                                    text = "${started * 100 / total}%",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                        Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                            Figure("$started", "started", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f))
                            Figure("${total - started}", "to learn", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f))
                            Figure("$total", "in all", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f))
                        }
                        if (next != null) {
                            HeroPill("Study next", Modifier.padding(top = 18.dp)) { onPointClick(next) }
                        }
                    }
                }
                item {
                    Column {
                        Spacer(Modifier.height(16.dp))
                        EditorialTabs(
                            options = GrammarFilter.entries,
                            selected = filter,
                            label = { it.label },
                            onSelect = { filter = it }
                        )
                        Text(
                            text = "The course brings new points in this order. Open one to read ahead.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = EditorialMargin, end = EditorialMargin, top = 10.dp, bottom = 10.dp)
                        )
                    }
                }
                val shown = when (filter) {
                    GrammarFilter.All -> loaded.items
                    GrammarFilter.ToLearn -> loaded.items.filter { !it.started }
                    GrammarFilter.Started -> loaded.items.filter { it.started }
                }
                if (shown.isEmpty()) {
                    item {
                        Text(
                            text = if (filter == GrammarFilter.Started) "Nothing started yet." else "Every point is started.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 8.dp)
                        )
                    }
                }
                // Groups of eight keep the list lazy while each group reads as one card.
                items(shown.chunked(8), key = { group -> group.first().id }) { group ->
                    ListGroup(Modifier.padding(bottom = 10.dp)) {
                        group.forEach { point ->
                            ListRow(
                                // The point's own words on an amber tile: は for 〜は〜です.
                                glyph = grammarKeys(point.pattern).lastOrNull()?.let(::tileGlyph) ?: "文",
                                title = point.pattern,
                                detail = point.meaning,
                                color = StudyTint.Grammar.block,
                                state = if (point.started) TileState.Done else TileState.Open,
                                onClick = { onPointClick(point) },
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        // New or Updated after a lesson download, until opened.
                                        ContentBadgeChip(point.id)
                                        if (point.started) DoneStamp(StudyTint.Grammar.block, size = 26.dp)
                                        else Icon(
                                            Icons.Rounded.ChevronRight, null, Modifier.size(22.dp),
                                            MaterialTheme.colorScheme.outline
                                        )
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

/**
 * What a point's tile shows: a word of up to two letters whole (は, どれ), else its first sound,
 * with the small kana that belongs to it (じゃ of じゃありません, で of でした), never a cut word.
 */
private fun tileGlyph(key: String): String = when {
    key.length <= 2 -> key
    key[1] in "ゃゅょぁぃぅぇぉャュョァィゥェォ" -> key.take(2)
    else -> key.take(1)
}
