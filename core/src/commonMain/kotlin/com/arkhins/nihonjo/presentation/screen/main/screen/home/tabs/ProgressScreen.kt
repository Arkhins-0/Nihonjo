package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.onStart
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.course.CourseDashboard
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.LevelProgress
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.ui.WideLayout
import com.arkhins.nihonjo.presentation.common.editorial.EditorialProgressBar
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.StatsScreen

/** How far the course has come, then the study history. */
@Composable
fun ProgressScreen() {
    val courseManager = koinInject<CourseManager>()
    // Recounted after every practice; it used to load once and then show old numbers.
    val dashboard by produceState<CourseDashboard?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect { value = courseManager.dashboard() }
    }

    WideLayout { wide ->
        if (wide) {
            // Desktop: the course as level cards on the left, the study history on the right.
            Column(Modifier.fillMaxSize()) {
                EditorialHeader(title = "Progress", glyph = "歩", eyebrow = "Your study so far")
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(start = EditorialMargin, bottom = 24.dp)
                    ) {
                        val course = dashboard
                        if (course != null) {
                            EditorialSection("JLPT ${course.target.label} course", "級", margin = 0.dp)
                            course.levels.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.padding(bottom = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    pair.forEach { level ->
                                        LevelBlock(
                                            progress = level,
                                            isCurrent = level.level == course.currentLevel,
                                            card = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    Box(Modifier.width(HistoryPaneWidth).fillMaxHeight()) {
                        StatsScreen(
                            header = {
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    EditorialSection("History", "記録", margin = 4.dp)
                                }
                            }
                        )
                    }
                }
            }
        } else {
            StatsScreen(
                header = {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        EditorialHeader(title = "Progress", glyph = "歩", eyebrow = "Your study so far", margin = 4.dp)
                    }
                    val course = dashboard
                    if (course != null) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            EditorialSection("JLPT ${course.target.label} course", "級", margin = 4.dp)
                        }
                        course.levels.forEach { level ->
                            item(span = StaggeredGridItemSpan.FullLine) {
                                LevelBlock(level, isCurrent = level.level == course.currentLevel)
                            }
                        }
                        item(span = StaggeredGridItemSpan.FullLine) {
                            EditorialSection("History", "記録", margin = 4.dp)
                        }
                    }
                }
            )
        }
    }
}

/** The history pane beside the level cards: room for the month calendar and two cards a row. */
private val HistoryPaneWidth = 480.dp

@Composable
private fun LevelBlock(
    progress: LevelProgress,
    isCurrent: Boolean,
    modifier: Modifier = Modifier,
    card: Boolean = false
) {
    Column(
        modifier = if (card) {
            // On a soft card, rimmed in rose for the level being learned.
            modifier.clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .then(
                    if (isCurrent) Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    else Modifier
                )
                .padding(18.dp)
        } else {
            modifier.padding(start = 4.dp, end = 4.dp, bottom = 18.dp)
        },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = progress.level.label,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (isCurrent) {
                Text(
                    text = "Learning now",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Bar("Kanji", progress.kanjiStarted, progress.kanjiTotal)
        Bar("Words", progress.vocabStarted, progress.vocabTotal)
        Bar("Grammar", progress.grammarLearned, progress.grammarTotal)
        Bar("Reading", progress.readingDone, progress.readingTotal)
    }
}

@Composable
private fun Bar(label: String, done: Int, total: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                text = "$done / $total",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        EditorialProgressBar(if (total == 0) 0f else done.toFloat() / total)
    }
    Spacer(Modifier.height(2.dp))
}
