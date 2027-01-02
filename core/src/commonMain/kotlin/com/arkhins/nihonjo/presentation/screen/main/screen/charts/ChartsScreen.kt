package com.arkhins.nihonjo.presentation.screen.main.screen.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.koin.compose.koinInject
import kotlin.math.roundToInt
import com.arkhins.nihonjo.core.course.CourseDashboard
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.srs.ChartPart
import com.arkhins.nihonjo.core.srs.ChartTimeline
import com.arkhins.nihonjo.core.srs.ProgressCharts
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialTabs
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.AreaChart
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.ChartCard
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.ChartLegend
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.ChartLine
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.ChartSpec
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.ChartValue
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.HeatCalendar
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.RadialWeekChart
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.WaveChart
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.EmptyChart
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.Months
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.courseTotals
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.minutesLabel
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.percentLabel
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.short
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.tint

private val Weekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** "9 Dec 2026". */
private fun LocalDate.full(): String = "$dayOfMonth ${Months[monthNumber - 1]} $year"

private fun LocalDate.plusDays(days: Int): LocalDate = plus(days, DateTimeUnit.DAY)

/**
 * The Progress charts that run over time, opened from the Progress tab: growth, reviews coming up,
 * your week and study time. Each can show the whole record or any range picked with a slider.
 *
 * Two range controls drive them, because time runs two ways: one over everything from the first
 * day to today (growth, your week and study time share it, so they always describe the same days),
 * and one over everything due from today to the last review waiting (coming up).
 */
@Composable
fun ChartsScreen(mainNavigationState: MainNavigationState) {
    val loader = koinInject<ProgressCharts>()
    val courseManager = koinInject<CourseManager>()
    val timeline by produceState<ChartTimeline?>(null) { value = loader.loadTimeline() }
    val course by produceState<CourseDashboard?>(null) { value = courseManager.dashboard() }
    val loaded = timeline

    EditorialPage(
        title = "Charts",
        glyph = "図",
        eyebrow = loaded?.firstDay?.let { "Since ${it.full()}" } ?: "Progress",
        onBack = { mainNavigationState.navigateBack() }
    ) {
        Text(
            "Pick the whole record or any stretch of it. Long ranges are grouped by week or month.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = EditorialMargin)
        )
        if (loaded == null) return@EditorialPage
        val firstDay = loaded.firstDay
        if (firstDay == null) {
            Text(
                "Your charts start with your first review.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = EditorialMargin)
            )
            return@EditorialPage
        }
        val cards = Modifier.padding(horizontal = EditorialMargin - 8.dp)

        // ---- Looking back: the first day to today
        val backSpan = firstDay.daysUntil(loaded.today) + 1
        var back by remember(backSpan) { mutableStateOf(defaultRange(backSpan, fromEnd = true, days = 30)) }
        val backFrom = firstDay.plusDays(back.first)
        val backTo = firstDay.plusDays(back.last)

        // The key numbers of the range picked below, on one block.
        val rangeReviews = remember(loaded, back) {
            (0..backFrom.daysUntil(backTo)).sumOf { loaded.reviews[backFrom.plusDays(it)] ?: 0 }
        }
        val rangeMillis = remember(loaded, back) {
            (0..backFrom.daysUntil(backTo)).sumOf { loaded.millis[backFrom.plusDays(it)] ?: 0L }
        }
        val backDays = back.last - back.first + 1
        Spacer(Modifier.height(16.dp))
        HeroBlock(
            color = StudyTint.Skill.block,
            modifier = cards,
            art = "図"
        ) {
            BlockEyebrow("Looking back")
            Row(
                modifier = Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = rangeReviews.toString(),
                    fontSize = 64.sp,
                    lineHeight = 68.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2).sp,
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = if (rangeReviews == 1) "review" else "reviews",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                Figure(
                    minutesLabel(((rangeMillis + 30_000) / 60_000).toInt()), "Study time",
                    color = Color.White, labelColor = Color.White.copy(alpha = 0.86f)
                )
                Figure(
                    backDays.toString(), if (backDays == 1) "Day" else "Days",
                    color = Color.White, labelColor = Color.White.copy(alpha = 0.86f)
                )
            }
        }

        EditorialSection("Looking back", "過去")
        RangeControl(
            span = backSpan,
            range = back,
            dateAt = { firstDay.plusDays(it) },
            fromEnd = true,
            onChange = { back = it },
            modifier = cards
        )
        Spacer(Modifier.height(12.dp))
        Column(cards, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            course?.let { dashboard ->
                val growth = remember(loaded, dashboard, back) { growthSpec(loaded, backFrom, backTo, dashboard) }
                ChartCard(growth)
            }
            val week = remember(loaded, back) { weekSpec(loaded, backFrom, backTo) }
            ChartCard(week)
            val time = remember(loaded, back) { studyTimeSpec(loaded, backFrom, backTo) }
            ChartCard(time)
        }

        // ---- Looking ahead: today to the last review waiting
        val aheadSpan = loaded.today.daysUntil(loaded.lastDueDay) + 1
        var ahead by remember(aheadSpan) { mutableStateOf(defaultRange(aheadSpan, fromEnd = false, days = 14)) }
        val aheadFrom = loaded.today.plusDays(ahead.first)
        val aheadTo = loaded.today.plusDays(ahead.last)

        EditorialSection("Looking ahead", "先")
        if (aheadSpan > 1) {
            RangeControl(
                span = aheadSpan,
                range = ahead,
                dateAt = { loaded.today.plusDays(it) },
                fromEnd = false,
                onChange = { ahead = it },
                modifier = cards
            )
            Spacer(Modifier.height(12.dp))
        }
        Column(cards) {
            val upcoming = remember(loaded, ahead) { upcomingSpec(loaded, aheadFrom, aheadTo) }
            ChartCard(upcoming)
        }

        Spacer(Modifier.height(32.dp))
    }
}

/** The range shown first: the last [days] days (back) or the next [days] days (ahead), or all of it if shorter. */
private fun defaultRange(span: Int, fromEnd: Boolean, days: Int): IntRange = when {
    span <= days -> 0..(span - 1)
    fromEnd -> (span - days)..(span - 1)
    else -> 0..(days - 1)
}

// ---- Range control

/**
 * Quick choices (7, 30 and 90 days, and all) and a two-thumb slider over the whole span. The range
 * is taken on release, so the charts redraw once instead of on every step of a drag.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangeControl(
    span: Int,
    range: IntRange,
    dateAt: (Int) -> LocalDate,
    fromEnd: Boolean,
    onChange: (IntRange) -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = StudyTint.Skill
    val haptic = rememberHaptic()
    var drag by remember(range, span) { mutableStateOf<IntRange?>(null) }
    val shown = drag ?: range

    fun quick(days: Int): IntRange = if (fromEnd) (span - days)..(span - 1) else 0..(days - 1)
    val choices = buildList<Pair<String, IntRange>> {
        listOf(7, 30, 90).filter { it < span }.forEach { add("$it days" to quick(it)) }
        add("All" to (0..(span - 1)))
    }

    Column(Modifier.fillMaxWidth()) {
    // The quick choices as pill tabs; none is picked while the slider holds another range.
    EditorialTabs(
        options = choices.indices.toList(),
        selected = choices.indexOfFirst { it.second == shown },
        label = { choices[it].first },
        onSelect = { onChange(choices[it].second) }
    )
    Spacer(Modifier.height(8.dp))
    Column(modifier.fillMaxWidth().plainCard(RoundedCornerShape(26.dp)).padding(16.dp)) {
        val count = shown.last - shown.first + 1
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${dateAt(shown.first).full()} to ${dateAt(shown.last).full()}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Figure(count.toString(), if (count == 1) "day" else "days", color = tint.color, size = 28.sp)
        }
        if (span > 1) {
            RangeSlider(
                value = shown.first.toFloat()..shown.last.toFloat(),
                onValueChange = { value ->
                    val start = value.start.roundToInt().coerceIn(0, span - 1)
                    val end = value.endInclusive.roundToInt().coerceIn(0, span - 1)
                    drag = start..end
                },
                onValueChangeFinished = {
                    drag?.let { if (it != range) onChange(it) }
                    drag = null
                },
                valueRange = 0f..(span - 1).toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = tint.color,
                    activeTrackColor = tint.color,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            )
            Row(Modifier.fillMaxWidth()) {
                Text(
                    dateAt(0).full(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    dateAt(span - 1).full(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    }
}

// ---- Grouping

private enum class Grain(val noun: String) { Day("day"), Week("week"), Month("month") }

/** A run of days drawn as one bar or one step of a line. */
private class Bucket(val label: String, val from: LocalDate, val to: LocalDate) {
    fun days(): List<LocalDate> = (0..from.daysUntil(to)).map { from.plusDays(it) }
}

/**
 * Up to a month a bar is a day, up to about half a year a week (counted from the first day of the
 * range), and beyond that a calendar month, so a whole record of years stays readable.
 */
private fun bucketsOf(from: LocalDate, to: LocalDate): Pair<Grain, List<Bucket>> {
    val n = from.daysUntil(to) + 1
    if (n <= 31) {
        return Grain.Day to (0 until n).map { i ->
            val day = from.plusDays(i)
            Bucket(day.dayOfMonth.toString(), day, day)
        }
    }
    if (n <= 180) {
        return Grain.Week to (0 until (n + 6) / 7).map { w ->
            val start = from.plusDays(w * 7)
            val end = start.plusDays(6).let { if (it > to) to else it }
            Bucket(start.short(), start, end)
        }
    }
    val manyYears = from.year != to.year
    val months = mutableListOf<Bucket>()
    var cursor = from
    while (cursor <= to) {
        val monthEnd = LocalDate(cursor.year, cursor.monthNumber, 1).plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
        val end = if (monthEnd > to) to else monthEnd
        val name = Months[cursor.monthNumber - 1]
        months += Bucket(if (manyYears) "$name ${cursor.year % 100}" else name, cursor, end)
        cursor = end.plusDays(1)
    }
    return Grain.Month to months
}

/** Every point of a range fits the width, so the whole range is in sight and in a shared picture. */
private fun grainNote(grain: Grain): String = "Each point is one ${grain.noun}."

private fun LocalDate.endLabel(today: LocalDate): String = if (this == today) "Today" else full()

private fun List<Bucket>.sumOver(count: (LocalDate) -> Int): List<Int> = map { bucket -> bucket.days().sumOf(count) }

private val notePadding = Modifier.padding(top = 10.dp)

@Composable
private fun QuietNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = notePadding
    )
}

// ---- Growth

private fun growthSpec(t: ChartTimeline, from: LocalDate, to: LocalDate, course: CourseDashboard): ChartSpec {
    val (_, buckets) = bucketsOf(from, to)
    val totals = courseTotals(course)
    // Items already started before the range open the line, so it starts where you stood, not at nothing.
    val counts = ChartPart.entries.associateWith { part ->
        val perDay = t.started[part].orEmpty()
        var running = perDay.entries.sumOf { if (it.key < from) it.value else 0 }
        val points = mutableListOf(running)
        buckets.forEach { bucket ->
            running += bucket.days().sumOf { perDay[it] ?: 0 }
            points += running
        }
        points.toList()
    }
    val total = counts.values.sumOf { it.last() }
    val started = counts.values.sumOf { it.last() - it.first() }
    return ChartSpec(
        title = "Growth",
        glyph = "伸",
        tint = StudyTint.Words,
        figure = if (total == 0) null else "+$started",
        summary = if (total == 0) "How much of each part of your course you have started"
        else "+$started started in this range · share of your ${course.target.label} course",
        fileName = "nihonjo-growth-range"
    ) {
        if (total == 0) {
            EmptyChart("Start a few kanji or words and your growth draws here.")
            return@ChartSpec
        }
        // Tenths of a percent, so a small part still draws a smooth line.
        val lines = ChartPart.entries.mapNotNull { part ->
            val size = totals[part]?.takeIf { it > 0 } ?: return@mapNotNull null
            counts.getValue(part).takeIf { it.last() > 0 }?.let { points ->
                ChartLine(part.label, points.map { (it.coerceAtMost(size) * 1000L / size).toInt() }, part.tint.color)
            }
        }
        AreaChart(
            lines,
            startLabel = from.full(),
            endLabel = to.endLabel(t.today),
            valueLabel = { tenths -> percentLabel(tenths) }
        )
        Spacer(Modifier.height(12.dp))
        ChartLegend(
            lines.map { line ->
                val part = ChartPart.entries.first { it.label == line.label }
                ChartValue(line.label, counts.getValue(part).last().toFloat(), line.color)
            },
            suffix = { value ->
                val part = ChartPart.entries.first { it.label == value.label }
                val size = totals[part] ?: 0
                "${value.value.toInt()} of $size · ${percentLabel(if (size == 0) 0 else (value.value.toInt().coerceAtMost(size) * 1000 / size))}"
            }
        )
        QuietNote("Started means reviewed at least once. The line ends where the range ends.")
    }
}

// ---- Your week

private fun weekSpec(t: ChartTimeline, from: LocalDate, to: LocalDate): ChartSpec {
    val perWeekday = IntArray(7)
    (0..from.daysUntil(to)).forEach { i ->
        val day = from.plusDays(i)
        perWeekday[day.dayOfWeek.ordinal] += t.reviews[day] ?: 0
    }
    val values = perWeekday.toList()
    val best = values.indices.maxByOrNull { values[it] }?.takeIf { values[it] > 0 }
    val names = listOf("Mondays", "Tuesdays", "Wednesdays", "Thursdays", "Fridays", "Saturdays", "Sundays")
    return ChartSpec(
        title = "Your week",
        glyph = "週",
        tint = StudyTint.Grammar,
        figure = best?.let { Weekdays[it] },
        summary = best?.let { "You review most on ${names[it]} in this range" } ?: "Reviews on each day of the week",
        fileName = "nihonjo-week-range"
    ) {
        if (best == null) {
            EmptyChart("No reviews in this range. Pick a wider one.")
            return@ChartSpec
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            RadialWeekChart(
                Weekdays, values, StudyTint.Grammar.color,
                modifier = Modifier.fillMaxWidth(0.8f).widthIn(max = 280.dp),
                centre = Weekdays[best],
                centreLabel = "${values[best]} reviews"
            )
        }
        QuietNote("${values.sum()} reviews from ${from.full()} to ${to.full()}.")
    }
}

// ---- Study time

private fun studyTimeSpec(t: ChartTimeline, from: LocalDate, to: LocalDate): ChartSpec {
    val (grain, buckets) = bucketsOf(from, to)
    val millis = buckets.map { bucket -> bucket.days().sumOf { t.millis[it] ?: 0L } }
    val minutes = millis.map { ((it + 30_000) / 60_000).toInt() }
    val totalMillis = millis.sum()
    val totalMinutes = ((totalMillis + 30_000) / 60_000).toInt()
    val dayCount = from.daysUntil(to) + 1
    val average = ((totalMillis / dayCount + 30_000) / 60_000).toInt()
    return ChartSpec(
        title = "Study time",
        glyph = "時",
        tint = StudyTint.Skill,
        figure = if (totalMinutes == 0) null else minutesLabel(totalMinutes),
        summary = if (totalMinutes == 0) "Minutes studied in this range"
        else "${minutesLabel(average)} a day on average · ${minutesLabel(totalMinutes)} in all",
        fileName = "nihonjo-study-time-range"
    ) {
        if (totalMinutes == 0) {
            EmptyChart("No study time in this range. Pick a wider one.")
            return@ChartSpec
        }
        WaveChart(buckets.map { it.label }, minutes, StudyTint.Skill.color, valueLabel = ::minutesLabel)
        QuietNote("${grainNote(grain)} The highest is marked. Each review counts for up to a minute.")
    }
}

// ---- Coming up

private fun upcomingSpec(t: ChartTimeline, from: LocalDate, to: LocalDate): ChartSpec {
    val (grain, buckets) = bucketsOf(from, to)
    val perBucket = buckets.sumOver { day -> ChartPart.entries.sumOf { part -> t.due[part]?.get(day) ?: 0 } }
    val all = perBucket.sum()
    val busiest = perBucket.indices.maxByOrNull { perBucket[it] }?.takeIf { perBucket[it] > 0 }
    val days = from.daysUntil(to) + 1
    return ChartSpec(
        title = "Coming up",
        glyph = "先",
        tint = StudyTint.Sentences,
        figure = if (all == 0) null else "$all",
        summary = if (all == 0) "Reviews due in this range"
        else "$all reviews due in ${if (days == 1) "this day" else "these $days days"}",
        fileName = "nihonjo-coming-up-range"
    ) {
        if (all == 0) {
            EmptyChart("Nothing is due in this range.")
            return@ChartSpec
        }
        // Up to five weeks a day at a time, as a small calendar; longer ranges as a line.
        if (grain == Grain.Day) {
            HeatCalendar(start = from, values = perBucket, color = StudyTint.Sentences.color, today = t.today)
        } else {
            WaveChart(buckets.map { it.label }, perBucket, StudyTint.Sentences.color, highlight = busiest)
        }
        Spacer(Modifier.height(12.dp))
        ChartLegend(
            ChartPart.entries.mapNotNull { part ->
                val n = buckets.sumOf { b -> b.days().sumOf { t.due[part]?.get(it) ?: 0 } }
                if (n == 0) null else ChartValue(part.label, n.toFloat(), part.tint.color)
            }
        )
        QuietNote(
            buildString {
                busiest?.let { append("Busiest ${grain.noun}: ${buckets[it].from.short()}, with ${perBucket[it]} reviews. ") }
                if (grain != Grain.Day) append(grainNote(grain))
                if (from == t.today) append(" Anything overdue counts as today.")
            }
        )
    }
}
