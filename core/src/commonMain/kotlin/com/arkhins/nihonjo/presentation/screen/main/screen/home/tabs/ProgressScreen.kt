package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import com.arkhins.nihonjo.presentation.common.editorial.ColorBlock
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.ProgressRing
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.SideGroup
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.cardSide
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
import com.arkhins.nihonjo.core.course.WaitingWords
import com.arkhins.nihonjo.presentation.screen.main.screen.memory.WaitingWordsEntryRow
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.league.LeagueEntryRow
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.courseFormat
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.StatsScreen

/** The streak, how far the course has come, the charts (what comes back first), the weeks, the league and the stamps, then the study history. */
@Composable
fun ProgressScreen(mainNavigationState: MainNavigationState) {
    val openLeague = { mainNavigationState.navigate(MainDestination.League) }
    val openCharts = { mainNavigationState.navigate(MainDestination.Charts) }
    val openMemory = { band: MemoryBand? -> mainNavigationState.navigate(MainDestination.Memory(band?.name)) }
    val openReviews = { mainNavigationState.navigate(MainDestination.ReviewsAhead) }
    val openWaiting = { mainNavigationState.navigate(MainDestination.WaitingWords) }
    val courseManager = koinInject<CourseManager>()
    // The words learned in kana that wait for a kanji, and how many kanji: a row while there are any.
    val waitingWords = koinInject<WaitingWords>()
    val waiting by produceState<Pair<Int, Int>?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect { value = waitingWords.count() }
    }
    // Recounted after every practice; it used to load once and then show old numbers.
    val dashboard by produceState<CourseDashboard?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect { value = courseManager.dashboard() }
    }

    WideLayout { wide ->
        if (wide) {
            // Desktop: the course on the left, the streak and study history on the right.
            Column(Modifier.fillMaxSize()) {
                EditorialHeader(title = "Progress", glyph = "進歩", eyebrow = "Your study so far")
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(start = EditorialMargin, bottom = 24.dp)
                    ) {
                        val course = dashboard
                        if (course != null) {
                            CurrentLevel(course, margin = 0.dp)
                            OtherLevels(course, margin = 0.dp)
                            // What comes next and how it is going, then the week, then what was earned.
                            ChartsSection(course, margin = 0.dp, onOpenAll = openCharts, onOpenMemory = openMemory, onOpenReviews = openReviews)
                            waiting?.takeIf { it.first > 0 }?.let { (words, kanji) -> WaitingWordsEntryRow(words, kanji, margin = 0.dp, onClick = openWaiting) }
                            WeeksSection(margin = 0.dp)
                            LeagueEntryRow(margin = 0.dp, onClick = openLeague)
                            StampsSection(course, margin = 0.dp)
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
                    EditorialHeader(title = "Progress", glyph = "進歩", eyebrow = "Your study so far", margin = PhoneMargin)
                },
                header = {
                    val course = dashboard
                    if (course != null) {
                        CurrentLevel(course, margin = PhoneMargin)
                        OtherLevels(course, margin = PhoneMargin)
                        // What comes next and how it is going, then the week, then what was earned.
                        ChartsSection(course, margin = PhoneMargin, onOpenAll = openCharts, onOpenMemory = openMemory, onOpenReviews = openReviews)
                        waiting?.takeIf { it.first > 0 }?.let { (words, kanji) -> WaitingWordsEntryRow(words, kanji, margin = PhoneMargin, onClick = openWaiting) }
                        WeeksSection(margin = PhoneMargin)
                        LeagueEntryRow(margin = PhoneMargin, onClick = openLeague)
                        StampsSection(course, margin = PhoneMargin)
                    }
                }
            )
        }
    }
}

/** The text margin on a phone, inside the history grid's own 12 dp side space: 24 dp from the edge. */
private val PhoneMargin = 12.dp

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
 * The level being learned: a card with a ring holding its percentage and its total, then its four
 * parts as colour blocks in their colours (kanji red, words blue, grammar amber, reading green),
 * each with how many are done big.
 */
@Composable
private fun CurrentLevel(course: CourseDashboard, margin: Dp) {
    val progress = course.levels.firstOrNull { it.level == course.currentLevel } ?: return
    val side = cardSide(margin)
    val tint = levelTint(progress.level.label)
    val percent = progress.percent()
    val done = progress.kanjiStarted + progress.vocabStarted + progress.grammarLearned + progress.readingDone
    val total = progress.kanjiTotal + progress.vocabTotal + progress.grammarTotal + progress.readingTotal
    Column {
        EditorialSection(
            english = "${progress.level.label} · ${percent}%",
            japanese = "級",
            margin = margin,
            trailing = {
                Text(
                    text = "Learning now",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tint.color
                )
            }
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = side),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().plainCard(RoundedCornerShape(28.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ProgressRing(
                    fraction = if (total == 0) 0f else done.toFloat() / total,
                    color = tint.color,
                    track = MaterialTheme.colorScheme.surfaceContainerHighest,
                    size = 84.dp,
                    stroke = 10.dp
                ) {
                    Text(
                        text = "$percent%",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "$done of $total",
                        fontSize = 26.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "${progress.level.label} kanji, words, grammar and reading",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    course.paceLine()?.let { pace ->
                        Text(
                            text = pace,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PartBlock("字", "Kanji", progress.kanjiStarted, progress.kanjiTotal, StudyTint.Kanji, Modifier.weight(1f))
                PartBlock("語", "Words", progress.vocabStarted, progress.vocabTotal, StudyTint.Words, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PartBlock("法", "Grammar", progress.grammarLearned, progress.grammarTotal, StudyTint.Grammar, Modifier.weight(1f))
                PartBlock("読", "Reading", progress.readingDone, progress.readingTotal, StudyTint.Sentences, Modifier.weight(1f))
            }
        }
    }
}

/** One part of the level as a colour block: its kanji, how many are done big, and of how many. */
@Composable
private fun PartBlock(
    glyph: String,
    label: String,
    done: Int,
    total: Int,
    tint: StudyTint,
    modifier: Modifier = Modifier
) {
    ColorBlock(
        glyph = glyph,
        title = label,
        detail = "of $total",
        color = tint.block,
        modifier = modifier,
        figure = done.toString(),
        minHeight = 132.dp
    )
}

/** The other levels of the course as rows in one card: name, the parts in a line, the percent and a ring. */
@Composable
private fun OtherLevels(course: CourseDashboard, margin: Dp) {
    val others = course.levels.filter { it.level != course.currentLevel }
    if (others.isEmpty()) return
    Column {
        EditorialSection("JLPT ${course.target.label} course", "級", margin = margin)
        SideGroup(cardSide(margin)) {
            others.forEach { level -> LevelRow(level) }
        }
    }
}

/** Any other level: its name on a tile in its colour, the parts in one line, the percent and a ring. */
@Composable
private fun LevelRow(progress: LevelProgress) {
    val tint = levelTint(progress.level.label)
    val percent = progress.percent()
    ListRow(
        glyph = progress.level.label,
        title = "JLPT ${progress.level.label}",
        detail = "Kanji ${progress.kanjiStarted}/${progress.kanjiTotal} · " +
                "Words ${progress.vocabStarted}/${progress.vocabTotal} · " +
                "Grammar ${progress.grammarLearned}/${progress.grammarTotal} · " +
                "Reading ${progress.readingDone}/${progress.readingTotal}",
        color = tint.block,
        value = "$percent%",
        trailing = {
            ProgressRing(
                fraction = percent / 100f,
                color = tint.color,
                track = MaterialTheme.colorScheme.surfaceContainerHighest,
                size = 28.dp,
                stroke = 4.dp
            )
        }
    )
}
