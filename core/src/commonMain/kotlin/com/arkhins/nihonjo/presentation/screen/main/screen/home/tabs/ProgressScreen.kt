package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import com.arkhins.nihonjo.core.srs.MemoryBand
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.ChartsSection

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.onStart
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.course.CourseDashboard
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.LevelProgress
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.WideLayout
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.league.LeagueEntryRow
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.courseFormat
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.StatsScreen

/** The streak, how far the course has come, the stamps collected, the weeks and the league, then the study history. */
@Composable
fun ProgressScreen(mainNavigationState: MainNavigationState) {
    val openLeague = { mainNavigationState.navigate(MainDestination.League) }
    val openCharts = { mainNavigationState.navigate(MainDestination.Charts) }
    val openMemory = { band: MemoryBand? -> mainNavigationState.navigate(MainDestination.Memory(band?.name)) }
    val courseManager = koinInject<CourseManager>()
    // Recounted after every practice; it used to load once and then show old numbers.
    val dashboard by produceState<CourseDashboard?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect { value = courseManager.dashboard() }
    }

    WideLayout { wide ->
        if (wide) {
            // Desktop: the course on the left, the streak and study history on the right.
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
                            CurrentLevel(course, margin = 0.dp)
                            val others = course.levels.filter { it.level != course.currentLevel }
                            if (others.isNotEmpty()) {
                                EditorialSection("JLPT ${course.target.label} course", "級", margin = 0.dp)
                                others.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.padding(bottom = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        pair.forEach { level -> LevelRow(level, Modifier.weight(1f)) }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                            StampsSection(course, margin = 0.dp)
                            ChartsSection(course, margin = 0.dp, onOpenAll = openCharts, onOpenMemory = openMemory, onOpenReviews = { mainNavigationState.navigate(MainDestination.ReviewsAhead) })
                            WeeksSection(margin = 0.dp)
                            LeagueEntryRow(margin = 0.dp, onClick = openLeague)
                        }
                    }
                    Box(Modifier.width(HistoryPaneWidth).fillMaxHeight()) {
                        StatsScreen()
                    }
                }
            }
        } else {
            StatsScreen(
                title = {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        EditorialHeader(title = "Progress", glyph = "歩", eyebrow = "Your study so far", margin = 4.dp)
                    }
                },
                header = {
                    val course = dashboard
                    if (course != null) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            CurrentLevel(course, margin = 4.dp)
                        }
                        val others = course.levels.filter { it.level != course.currentLevel }
                        if (others.isNotEmpty()) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                EditorialSection("JLPT ${course.target.label} course", "級", margin = 4.dp)
                            }
                            others.forEach { level ->
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    LevelRow(level, Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp))
                                }
                            }
                        }
                        item(span = StaggeredGridItemSpan.FullLine) {
                            StampsSection(course, margin = 4.dp)
                        }
                        item(span = StaggeredGridItemSpan.FullLine) {
                            ChartsSection(course, margin = 4.dp, onOpenAll = openCharts, onOpenMemory = openMemory, onOpenReviews = { mainNavigationState.navigate(MainDestination.ReviewsAhead) })
                        }
                        item(span = StaggeredGridItemSpan.FullLine) {
                            WeeksSection(margin = 4.dp)
                        }
                        item(span = StaggeredGridItemSpan.FullLine) {
                            LeagueEntryRow(margin = 4.dp, onClick = openLeague)
                        }
                    }
                }
            )
        }
    }
}

/** The history pane beside the course: room for the month calendar and two cards a row. */
private val HistoryPaneWidth = 480.dp

/** How much of a level is done, 0 to 100, over its four parts. */
private fun LevelProgress.percent(): Int {
    val done = kanjiStarted + vocabStarted + grammarLearned + readingDone
    val total = kanjiTotal + vocabTotal + grammarTotal + readingTotal
    return if (total == 0) 0 else (done * 100 / total)
}

/** "At this pace N4 is learned by 12 May 2027.", or null when there is no date to give. */
private fun CourseDashboard.paceLine(): String? = when {
    plan.ownPace -> "At your own pace, about ${plan.daysLeft} ${if (plan.daysLeft == 1) "day" else "days"} to go."
    plan.allStarted -> null
    else -> plan.finishDate?.let { "At this pace ${target.label} is learned by ${it.courseFormat()}." }
}

/**
 * The level being learned: its name and percentage, then its four parts as soft tiles in
 * their colours (kanji red, words blue, grammar amber, reading green), then the pace.
 */
@Composable
private fun CurrentLevel(course: CourseDashboard, margin: Dp) {
    val progress = course.levels.firstOrNull { it.level == course.currentLevel } ?: return
    Column {
        EditorialSection(
            english = "${progress.level.label} · ${progress.percent()}%",
            japanese = "級",
            margin = margin,
            trailing = {
                Text(
                    text = "Learning now",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = levelTint(progress.level.label).color
                )
            }
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = margin),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PartTile("字", "Kanji", progress.kanjiStarted, progress.kanjiTotal, StudyTint.Kanji, Modifier.weight(1f))
                PartTile("語", "Words", progress.vocabStarted, progress.vocabTotal, StudyTint.Words, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PartTile("法", "Grammar", progress.grammarLearned, progress.grammarTotal, StudyTint.Grammar, Modifier.weight(1f))
                PartTile("読", "Reading", progress.readingDone, progress.readingTotal, StudyTint.Sentences, Modifier.weight(1f))
            }
            course.paceLine()?.let { pace ->
                Text(
                    text = pace,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

/** One part of the level on a soft tile of its colour: kanji, done of total, and a bar. */
@Composable
private fun PartTile(
    glyph: String,
    label: String,
    done: Int,
    total: Int,
    tint: StudyTint,
    modifier: Modifier = Modifier
) {
    val color = tint.color
    Column(
        modifier = modifier.clip(RoundedCornerShape(16.dp))
            .background(tint.soft)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = glyph,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = color
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Text(
            text = "$done / $total",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        TintBar(if (total == 0) 0f else done.toFloat() / total, tint, Modifier.padding(top = 4.dp))
    }
}

/** A thin bar in a part's colour on a faint track of the same colour. */
@Composable
private fun TintBar(fraction: Float, tint: StudyTint, modifier: Modifier = Modifier) {
    val color = tint.color
    Box(
        modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(color.copy(alpha = 0.18f))
    ) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(4.dp).clip(CircleShape).background(color))
    }
}

/** Any other level, compact: its name in its colour, the parts in one line, and a bar. */
@Composable
private fun LevelRow(progress: LevelProgress, modifier: Modifier = Modifier) {
    val tint = levelTint(progress.level.label)
    val shape = RoundedCornerShape(18.dp)
    val percent = progress.percent()
    Row(
        modifier = modifier.fillMaxWidth()
            .clip(shape)
            .background(tint.soft)
            .border(1.dp, tint.color.copy(alpha = 0.22f), shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(tint.color),
            contentAlignment = Alignment.Center
        ) {
            Text(progress.level.label, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Kanji ${progress.kanjiStarted}/${progress.kanjiTotal} · " +
                        "Words ${progress.vocabStarted}/${progress.vocabTotal} · " +
                        "Grammar ${progress.grammarLearned}/${progress.grammarTotal} · " +
                        "Reading ${progress.readingDone}/${progress.readingTotal}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            TintBar(percent / 100f, tint)
        }
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (percent > 0) tint.color else MaterialTheme.colorScheme.outline
        )
    }
}
