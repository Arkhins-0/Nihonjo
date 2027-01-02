package com.arkhins.nihonjo.presentation.screen.main.screen.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.srs.ArchiveMilestone
import com.arkhins.nihonjo.core.srs.ChartPart
import com.arkhins.nihonjo.core.srs.MilestoneKind
import com.arkhins.nihonjo.core.srs.ProgressArchive
import com.arkhins.nihonjo.core.srs.ProgressArchiveData
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.ChartCard
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.ChartSpec
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.Months
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.ProgressRowBar
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.minutesLabel

private fun LocalDate.long(): String = "$dayOfMonth ${Months[monthNumber - 1]} $year"

private val WeekdayShort = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** A count with thousands split: 12,480. */
private fun Int.grouped(): String = toString().reversed().chunked(3).joinToString(",").reversed()

private val MilestoneKind.tint: StudyTint
    get() = when (this) {
        MilestoneKind.Kanji -> StudyTint.Kanji
        MilestoneKind.Words -> StudyTint.Words
        MilestoneKind.Grammar -> StudyTint.Grammar
        MilestoneKind.Reviews -> StudyTint.Skill
        MilestoneKind.Days -> StudyTint.Sentences
    }

/**
 * Your history, opened from You > Data and account: everything studied since the first day,
 * like a profile's stats page. An overview, a square for every day, each month, records and
 * milestones, each on a card that can be shared as a picture. The Progress tab keeps to the
 * recent weeks; this page is the whole story.
 */
@Composable
fun HistoryScreen(mainNavigationState: MainNavigationState) {
    val loader = koinInject<ProgressArchive>()
    val data by produceState<ProgressArchiveData?>(null) { value = loader.load() }
    val loaded = data

    EditorialPage(
        title = "Your history",
        glyph = "歴",
        eyebrow = loaded?.firstDay?.let { "Since ${it.long()}" } ?: "Data and account",
        onBack = { mainNavigationState.navigateBack() }
    ) {
        Text(
            "Everything you have studied since your first day, kept on this device and in your backups. " +
                    "Share any card as a picture.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = EditorialMargin)
        )
        if (loaded == null) return@EditorialPage
        if (loaded.firstDay == null) {
            Text(
                "Your history starts with your first review.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = EditorialMargin)
            )
            return@EditorialPage
        }
        val cards = Modifier.padding(horizontal = EditorialMargin - 8.dp)

        EditorialSection("All time", "総計")
        ChartCard(overviewSpec(loaded), cards)

        EditorialSection("Every day", "毎日")
        ChartCard(activitySpec(loaded), cards)

        EditorialSection("Month by month", "月別")
        ChartCard(monthsSpec(loaded), cards)

        EditorialSection("Records", "記録")
        ChartCard(recordsSpec(loaded), cards)

        EditorialSection("Milestones", "節目")
        ChartCard(milestonesSpec(loaded), cards)

        Spacer(Modifier.height(32.dp))
    }
}

private fun historySpec(
    title: String,
    glyph: String,
    tint: StudyTint,
    summary: String,
    fileName: String,
    figure: String? = null,
    chart: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) = ChartSpec(
    title = title,
    glyph = glyph,
    tint = tint,
    figure = figure,
    summary = summary,
    fileName = fileName,
    eyebrow = "History",
    eyebrowJapanese = "歴",
    chart = chart
)

// ---- Overview

private fun overviewSpec(data: ProgressArchiveData): ChartSpec = historySpec(
    title = "All time",
    glyph = "総",
    tint = StudyTint.Dialogue,
    summary = "Since ${data.firstDay!!.long()} · ${data.studiedDays.size} days studied",
    fileName = "nihonjo-all-time",
    figure = data.totalReviews.grouped()
) {
    // The totals as solid colour tiles: the two biggest first, then days and streak, then what was started.
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(data.totalReviews.grouped(), "Reviews", StudyTint.Dialogue, Modifier.weight(1f), big = true)
            StatTile(minutesLabel(data.totalMinutes), "Time studied", StudyTint.Skill, Modifier.weight(1f), big = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(data.studiedDays.size.grouped(), "Days studied", StudyTint.Sentences, Modifier.weight(1f))
            StatTile("${data.longestStreak?.length ?: 0}", "Longest streak", StudyTint.Neutral, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(data.started[ChartPart.Kanji]?.grouped() ?: "0", "Kanji", StudyTint.Kanji, Modifier.weight(1f))
            StatTile(data.started[ChartPart.Words]?.grouped() ?: "0", "Words", StudyTint.Words, Modifier.weight(1f))
            StatTile(data.started[ChartPart.Grammar]?.grouped() ?: "0", "Grammar", StudyTint.Grammar, Modifier.weight(1f))
        }
    }
    Text(
        "Kanji, words and grammar count everything you have started. Time counts each review for up to a minute.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp)
    )
}

/** A figure on a solid tile in its study colour: a big white number over its name. [big] sets it larger. */
@Composable
private fun StatTile(value: String, label: String, tint: StudyTint, modifier: Modifier = Modifier, big: Boolean = false) {
    Column(
        modifier.clip(RoundedCornerShape(22.dp))
            .background(tint.block)
            .padding(horizontal = 14.dp, vertical = if (big) 16.dp else 12.dp)
    ) {
        Text(
            value,
            fontSize = if (big) 32.sp else 24.sp,
            lineHeight = if (big) 36.sp else 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.86f),
            maxLines = 1
        )
    }
}

// ---- Every day

/** Weeks in one row of squares. */
private const val WeeksPerBlock = 26

private fun activitySpec(data: ProgressArchiveData): ChartSpec {
    val thisMonth = data.days.filterKeys { it.year == data.today.year && it.monthNumber == data.today.monthNumber }
    return historySpec(
        title = "Every day",
        glyph = "日",
        tint = StudyTint.Sentences,
        summary = "${data.studiedDays.size} days studied · ${data.currentStreak}-day streak now",
        fileName = "nihonjo-every-day",
        figure = data.studiedDays.size.grouped()
    ) {
        var selected by remember { mutableStateOf(data.today) }
        ActivityGrid(data, selected, onSelect = { selected = it })
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val day = data.days[selected]
            Text(
                buildString {
                    append("${WeekdayShort[selected.dayOfWeek.ordinal]} ${selected.long()} · ")
                    when {
                        day != null -> append("${day.reviews} reviews, ${minutesLabel(day.minutes)}")
                        selected in data.studiedDays -> append("studied")
                        else -> append("no study")
                    }
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            GridLegend(StudyTint.Sentences.color)
        }
        Text(
            "Each square is a day, darker for more reviews. Tap one to see it. " +
                    "This month: ${thisMonth.values.sumOf { it.reviews }.grouped()} reviews.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

/** How dark a day's square is: 0 for none, then 1 to 4 by its share of the busiest day. */
private fun level(reviews: Int, max: Int): Int = when {
    reviews <= 0 -> 0
    reviews * 4 <= max -> 1
    reviews * 2 <= max -> 2
    reviews * 4 <= max * 3 -> 3
    else -> 4
}

private val LevelAlpha = listOf(0f, 0.3f, 0.5f, 0.75f, 1f)

/**
 * A square for every day since the first, a column per week (Monday at the top), in rows of
 * half a year, newest row first. Everything fits the width, so a shared picture shows it all.
 */
@Composable
private fun ActivityGrid(data: ProgressArchiveData, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val haptic = rememberHaptic()
    val color = StudyTint.Sentences.color
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val primary = MaterialTheme.colorScheme.onSurface
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val first = data.firstDay ?: data.today
    // Monday of this week, and of the first week; at least one full row.
    val lastMonday = data.today.minus(data.today.dayOfWeek.ordinal, DateTimeUnit.DAY)
    val firstMonday = first.minus(first.dayOfWeek.ordinal, DateTimeUnit.DAY)
    val weeks = ((lastMonday.toEpochDays() - firstMonday.toEpochDays()) / 7 + 1)
    val blocks = (weeks + WeeksPerBlock - 1) / WeeksPerBlock
    val max = data.days.values.maxOfOrNull { it.reviews } ?: 1

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val step = maxWidth / WeeksPerBlock
        val labelSpace = 16.dp
        val blockGap = 12.dp
        val blockHeight = labelSpace + step * 7
        val height = blockHeight * blocks + blockGap * (blocks - 1)

        // The Monday at the top of [column] in [block], newest block first and newest week on the right.
        fun mondayOf(block: Int, column: Int): LocalDate =
            lastMonday.minus((block * WeeksPerBlock + (WeeksPerBlock - 1 - column)) * 7, DateTimeUnit.DAY)

        Canvas(
            Modifier.fillMaxWidth().height(height).pointerInput(data) {
                detectTapGestures { offset ->
                    val stepPx = step.toPx()
                    val blockPx = (blockHeight + blockGap).toPx()
                    val block = (offset.y / blockPx).toInt()
                    val inBlock = offset.y - block * blockPx - labelSpace.toPx()
                    if (block !in 0 until blocks || inBlock < 0) return@detectTapGestures
                    val column = (offset.x / stepPx).toInt().coerceIn(0, WeeksPerBlock - 1)
                    val row = (inBlock / stepPx).toInt().coerceIn(0, 6)
                    val day = mondayOf(block, column).plus(row, DateTimeUnit.DAY)
                    if (day >= first && day <= data.today) {
                        haptic(Haptic.Tick)
                        onSelect(day)
                    }
                }
            }
        ) {
            val stepPx = step.toPx()
            val cell = stepPx * 0.8f
            val radius = CornerRadius(cell * 0.25f)
            val blockPx = (blockHeight + blockGap).toPx()
            for (block in 0 until blocks) {
                val top = block * blockPx
                var lastMonth = -1
                for (column in 0 until WeeksPerBlock) {
                    val monday = mondayOf(block, column)
                    // The month's name over the week its first day falls in (or the block's first week).
                    val monthStart = (0..6).map { monday.plus(it, DateTimeUnit.DAY) }.firstOrNull { it.dayOfMonth == 1 }
                    // The first week is named only when no month starts in the next two, so names never crowd.
                    val startsSoon = (1..2).any { ahead ->
                        (0..6).any { mondayOf(block, column + ahead).plus(it, DateTimeUnit.DAY).dayOfMonth == 1 }
                    }
                    val labelMonth = monthStart?.monthNumber ?: if (column == 0 && !startsSoon) monday.monthNumber else null
                    if (labelMonth != null && labelMonth != lastMonth && column <= WeeksPerBlock - 2) {
                        val name = measurer.measure(Months[labelMonth - 1], labelStyle)
                        drawText(name, topLeft = Offset(column * stepPx, top))
                        lastMonth = labelMonth
                    }
                    for (row in 0..6) {
                        val day = monday.plus(row, DateTimeUnit.DAY)
                        // Days before the first are drawn empty, so the grid always reads as a calendar.
                        if (day > data.today) continue
                        val reviews = data.days[day]?.reviews ?: 0
                        val studied = reviews > 0 || day in data.studiedDays
                        val shade = level(if (reviews == 0 && studied) 1 else reviews, max)
                        val origin = Offset(column * stepPx, top + labelSpace.toPx() + row * stepPx)
                        drawRoundRect(
                            if (shade == 0) track else color.copy(alpha = LevelAlpha[shade]),
                            origin, Size(cell, cell), radius
                        )
                        if (day == selected) {
                            drawRoundRect(
                                primary, origin, Size(cell, cell), radius,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx())
                            )
                        }
                    }
                }
            }
        }
    }
}

/** "Less" to "More" with the four shades between. */
@Composable
private fun GridLegend(color: Color) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LevelAlpha.forEachIndexed { i, alpha ->
            Box(
                Modifier.size(10.dp).clip(RoundedCornerShape(2.5.dp))
                    .background(if (i == 0) track else color.copy(alpha = alpha))
            )
        }
        Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---- Month by month

private fun monthsSpec(data: ProgressArchiveData): ChartSpec {
    val best = data.months.maxByOrNull { it.reviews }
    return historySpec(
        title = "Month by month",
        glyph = "月",
        tint = StudyTint.Words,
        summary = best?.let { "Best month: ${Months[it.month - 1]} ${it.year}, ${it.reviews.grouped()} reviews" }
            ?: "Reviews and time in each month",
        fileName = "nihonjo-months",
        figure = best?.reviews?.grouped()
    ) {
        val max = (data.months.maxOfOrNull { it.reviews } ?: 0).coerceAtLeast(1)
        data.months.forEachIndexed { index, month ->
            if (index > 0) Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${Months[month.month - 1]} ${month.year}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${month.reviews.grouped()} reviews",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = StudyTint.Words.color
                )
            }
            Spacer(Modifier.height(6.dp))
            ProgressRowBar(month.reviews.toFloat() / max, StudyTint.Words.color)
            Text(
                "${month.days} ${if (month.days == 1) "day" else "days"} · ${minutesLabel(month.minutes)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

// ---- Records

private fun recordsSpec(data: ProgressArchiveData): ChartSpec = historySpec(
    title = "Records",
    glyph = "記",
    tint = StudyTint.Grammar,
    summary = "Your best so far",
    fileName = "nihonjo-records",
    figure = data.bestDay?.value?.grouped()
) {
    val streak = data.longestStreak
    val rows = buildList {
        add(Triple("First day", data.firstDay!!.long(), null))
        data.bestDay?.let { add(Triple("Most reviews in a day", "${it.value.grouped()}", it.date.long())) }
        data.bestWeek?.let { add(Triple("Most reviews in a week", "${it.value.grouped()}", "Week of ${it.date.long()}")) }
        data.longestDay?.let { add(Triple("Longest day", minutesLabel(it.value), it.date.long())) }
        streak?.let {
            add(Triple("Longest streak", "${it.length} ${if (it.length == 1) "day" else "days"}", "${it.start.long()} to ${it.end.long()}"))
        }
        add(Triple("Streak now", "${data.currentStreak} ${if (data.currentStreak == 1) "day" else "days"}", null))
    }
    rows.forEachIndexed { index, (label, value, detail) ->
        if (index > 0) Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                if (detail != null) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = StudyTint.Grammar.color,
                textAlign = TextAlign.End,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}

// ---- Milestones

private fun ArchiveMilestone.title(): String = "${target.grouped()} ${kind.noun}"

private fun milestonesSpec(data: ProgressArchiveData): ChartSpec = historySpec(
    title = "Milestones",
    glyph = "節",
    tint = StudyTint.Kanji,
    summary = when (val n = data.milestones.size) {
        0 -> "Counts you reach as you study"
        1 -> "1 reached · the next ones below"
        else -> "$n reached · the next ones below"
    },
    fileName = "nihonjo-milestones",
    figure = data.milestones.size.toString()
) {
    data.milestones.forEachIndexed { index, milestone ->
        if (index > 0) Spacer(Modifier.height(10.dp))
        MilestoneRow(milestone)
    }
    if (data.nextMilestones.isNotEmpty()) {
        Text(
            "NEXT",
            style = MaterialTheme.typography.labelMedium,
            letterSpacing = 1.4.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = if (data.milestones.isEmpty()) 0.dp else 18.dp, bottom = 10.dp)
        )
        data.nextMilestones.forEachIndexed { index, milestone ->
            if (index > 0) Spacer(Modifier.height(10.dp))
            MilestoneRow(milestone)
        }
    }
}

@Composable
private fun MilestoneRow(milestone: ArchiveMilestone) {
    val tint = milestone.kind.tint
    val reached = milestone.reachedOn != null
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlyphTile(milestone.kind.japanese, tint.block, 40.dp, locked = !reached)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(milestone.title(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            if (!reached) {
                Spacer(Modifier.height(4.dp))
                ProgressRowBar(milestone.current.toFloat() / milestone.target, tint.color, Modifier.width(140.dp))
            }
        }
        Text(
            milestone.reachedOn?.long() ?: "${(milestone.target - milestone.current).grouped()} to go",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (reached) FontWeight.Bold else FontWeight.SemiBold,
            color = if (reached) tint.color else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
