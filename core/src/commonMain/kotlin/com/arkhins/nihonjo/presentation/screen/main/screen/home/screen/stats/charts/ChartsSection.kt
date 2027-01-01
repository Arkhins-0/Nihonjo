package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.onStart
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import com.arkhins.nihonjo.core.course.CourseDashboard
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.srs.ChartPart
import com.arkhins.nihonjo.core.srs.MemoryBand
import com.arkhins.nihonjo.core.srs.ProgressCharts
import com.arkhins.nihonjo.core.srs.ProgressChartsData
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.PartRow
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import org.koin.compose.koinInject

internal val Months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
internal fun LocalDate.short(): String = "$dayOfMonth ${Months[monthNumber - 1]}"

internal val ChartPart.tint: StudyTint
    get() = when (this) {
        ChartPart.Kanji -> StudyTint.Kanji
        ChartPart.Words -> StudyTint.Words
        ChartPart.Grammar -> StudyTint.Grammar
    }

private val MemoryBand.tint: StudyTint
    get() = when (this) {
        MemoryBand.Strong -> StudyTint.Sentences
        MemoryBand.Good -> StudyTint.Words
        MemoryBand.Fading -> StudyTint.Grammar
        MemoryBand.Weak -> StudyTint.Kanji
    }

/**
 * "図表 Charts" on the Progress tab: memory, strength per part, what is completed, growth,
 * reviews coming up, your week, study time and test scores, each on its own card with a share button. Reloaded after
 * every practice, as the rest of the tab is.
 */
@Composable
fun ChartsSection(course: CourseDashboard, margin: Dp, onOpenAll: (() -> Unit)? = null) {
    val loader = koinInject<ProgressCharts>()
    val courseManager = koinInject<CourseManager>()
    val data by produceState<ProgressChartsData?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect { value = loader.load() }
    }
    Column {
        EditorialSection("Charts", "図表", margin = margin)
        // One way in to the Charts page, where growth, reviews ahead, your week and study time can be
        // stretched over the whole record or any range.
        if (onOpenAll != null) {
            PartRow(
                glyph = "全",
                title = "See every day",
                detail = "Growth, reviews ahead, your week and study time over any range",
                tint = StudyTint.Words,
                modifier = Modifier.padding(start = (margin - 4.dp).coerceAtLeast(0.dp), end = (margin - 4.dp).coerceAtLeast(0.dp), bottom = 12.dp),
                onClick = onOpenAll
            )
        }
        val loaded = data ?: return@Column
        Column(
            Modifier.padding(horizontal = (margin - 4.dp).coerceAtLeast(0.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            chartSpecs(loaded, course).forEach { ChartCard(it) }
        }
    }
}

@Composable
private fun chartSpecs(data: ProgressChartsData, course: CourseDashboard): List<ChartSpec> = buildList {
    add(memorySpec(data))
    add(strengthSpec(data))
    add(completedSpec(course))
    add(growthSpec(data, course))
    add(upcomingSpec(data))
    add(weekdaySpec(data))
    add(studyTimeSpec(data))
    if (data.exams.isNotEmpty()) add(examSpec(data))
}

/** The line shown in place of a chart that has nothing to draw yet. */
@Composable
internal fun EmptyChart(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
    )
}

// ---- Memory

private fun memorySpec(data: ProgressChartsData): ChartSpec {
    val total = data.memoryTotal
    val bands = MemoryBand.entries.associateWith { band -> data.memory.values.sumOf { it[band] ?: 0 } }
    val held = (bands[MemoryBand.Strong] ?: 0) + (bands[MemoryBand.Good] ?: 0)
    return ChartSpec(
        title = "Memory",
        glyph = "記",
        tint = StudyTint.Skill,
        summary = if (total == 0) "How much would stay with you a month from now"
        else "${held * 100 / total}% of $total items would still be held in a month",
        fileName = "nihonjo-memory"
    ) {
        if (total == 0) {
            EmptyChart("Review a few cards and your memory shows here.")
            return@ChartSpec
        }
        val values = MemoryBand.entries.map { ChartValue(it.label, (bands[it] ?: 0).toFloat(), it.tint.color) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            DonutChart(values, centre = total.toString(), centreLabel = "items", size = 150.dp)
            Spacer(Modifier.width(18.dp))
            ChartLegend(values, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        // Each part as one bar split by bands.
        ChartPart.entries.forEach { part ->
            val counts = data.memory[part].orEmpty()
            val partTotal = counts.values.sum()
            if (partTotal == 0) return@forEach
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    part.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(80.dp)
                )
                Row(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp))) {
                    MemoryBand.entries.forEach { band ->
                        val n = counts[band] ?: 0
                        if (n > 0) Box(Modifier.weight(n.toFloat()).height(10.dp).background(band.tint.color))
                    }
                }
                Text(
                    partTotal.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = part.tint.color,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(44.dp)
                )
            }
        }
        Text(
            "The chance you would still remember each item a month from now if you stopped reviewing. " +
                    "Every review you get right pushes it up.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

// ---- Strength per part

private fun strengthSpec(data: ProgressChartsData): ChartSpec {
    val measured = data.strength.filter { it.percent != null }
    val best = measured.maxByOrNull { it.percent!! }
    val worst = measured.minByOrNull { it.percent!! }
    return ChartSpec(
        title = "Strength by part",
        glyph = "力",
        tint = StudyTint.Dialogue,
        summary = when {
            measured.size < 2 -> "Kanji and words from your memory; the rest from your tests"
            else -> "Strongest in ${best!!.label.lowercase()}, weakest in ${worst!!.label.lowercase()}"
        },
        fileName = "nihonjo-strength"
    ) {
        if (measured.isEmpty()) {
            EmptyChart("Study some cards or take a test to see your strengths.")
            return@ChartSpec
        }
        if (measured.size >= 3) {
            // Only parts with a figure go on the web, so a missing part never pulls the shape to the centre.
            RadarChart(
                labels = measured.map { it.label },
                values = measured.map { it.percent },
                color = StudyTint.Dialogue.color
            )
        } else {
            measured.forEach { part ->
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        part.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(80.dp)
                    )
                    ProgressRowBar(part.percent!! / 100f, StudyTint.Dialogue.color, Modifier.weight(1f))
                    Text(
                        "${part.percent}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = StudyTint.Dialogue.color,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(48.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        val missing = data.strength.filter { it.percent == null }.map { it.label.lowercase() }
        Text(
            buildString {
                append("Kanji: how much you would still remember in a month. Words: that, with your mock test scores. ")
                val fromTests = listOf("grammar", "reading", "listening").filter { it !in missing }
                if (fromTests.isNotEmpty()) append("${fromTests.joinToString(" and ").replaceFirstChar { it.uppercase() }}: your last mock tests. ")
                if (missing.isNotEmpty()) {
                    append(missing.joinToString(" and ").replaceFirstChar { it.uppercase() })
                    append(if (missing.size == 1) " shows" else " show")
                    append(" here after you take a mock test.")
                }
            }.trim(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---- Completed

private fun completedSpec(course: CourseDashboard): ChartSpec {
    val done = course.levels.sumOf { it.kanjiStarted.coerceAtMost(it.kanjiTotal) + it.vocabStarted.coerceAtMost(it.vocabTotal) + it.grammarLearned + it.readingDone }
    val total = course.levels.sumOf { it.kanjiTotal + it.vocabTotal + it.grammarTotal + it.readingTotal }
    return ChartSpec(
        title = "Completed",
        glyph = "完",
        tint = StudyTint.Sentences,
        summary = if (total == 0) "What you have covered of each level" else "${done * 100 / total}% of the ${course.target.label} course · $done of $total",
        fileName = "nihonjo-completed"
    ) {
        course.levels.forEachIndexed { index, level ->
            if (index > 0) Spacer(Modifier.height(14.dp))
            val parts = listOf(
                Triple("Kanji", level.kanjiStarted.coerceAtMost(level.kanjiTotal) to level.kanjiTotal, StudyTint.Kanji),
                Triple("Words", level.vocabStarted.coerceAtMost(level.vocabTotal) to level.vocabTotal, StudyTint.Words),
                Triple("Grammar", level.grammarLearned to level.grammarTotal, StudyTint.Grammar),
                Triple("Reading", level.readingDone to level.readingTotal, StudyTint.Sentences)
            )
            val levelDone = parts.sumOf { it.second.first }
            val levelTotal = parts.sumOf { it.second.second }
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphTile(level.level.label, levelTint(level.level.label).color, 30.dp)
                Text(
                    level.level.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 10.dp).weight(1f)
                )
                Text(
                    if (levelTotal == 0) "–" else "${levelDone * 100 / levelTotal}%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = levelTint(level.level.label).color
                )
            }
            parts.forEach { (name, counts, tint) ->
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(64.dp))
                    ProgressRowBar(if (counts.second == 0) 0f else counts.first.toFloat() / counts.second, tint.color, Modifier.weight(1f))
                    Text(
                        "${counts.first}/${counts.second}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(72.dp)
                    )
                }
            }
        }
    }
}

// ---- Growth

/** Each part's size in the course, so parts of very different sizes share one chart as a share of their own. */
internal fun courseTotals(course: CourseDashboard): Map<ChartPart, Int> = mapOf(
    ChartPart.Kanji to course.levels.sumOf { it.kanjiTotal },
    ChartPart.Words to course.levels.sumOf { it.vocabTotal },
    ChartPart.Grammar to course.levels.sumOf { it.grammarTotal }
)

private fun growthSpec(data: ProgressChartsData, course: CourseDashboard): ChartSpec {
    val totals = courseTotals(course)
    val started = data.growthByPart.values.sumOf { (it.lastOrNull() ?: 0) - (it.firstOrNull() ?: 0) }
    val total = data.growthByPart.values.sumOf { it.lastOrNull() ?: 0 }
    return ChartSpec(
        title = "Growth",
        glyph = "伸",
        tint = StudyTint.Words,
        summary = if (total == 0) "How much of each part of your course you have started"
        else "+$started started in ${data.growth.size} days · share of your ${course.target.label} course",
        fileName = "nihonjo-growth"
    ) {
        if (total == 0) {
            EmptyChart("Start a few kanji or words and your growth draws here.")
            return@ChartSpec
        }
        // Tenths of a percent, so a small part still draws a smooth line.
        val lines = ChartPart.entries.mapNotNull { part ->
            val size = totals[part]?.takeIf { it > 0 } ?: return@mapNotNull null
            data.growthByPart[part]?.takeIf { (it.lastOrNull() ?: 0) > 0 }?.let { counts ->
                ChartLine(part.label, counts.map { (it.coerceAtMost(size) * 1000L / size).toInt() }, part.tint.color)
            }
        }
        AreaChart(
            lines,
            startLabel = data.growth.first().short(),
            endLabel = "Today",
            valueLabel = { tenths -> percentLabel(tenths) }
        )
        Spacer(Modifier.height(12.dp))
        ChartLegend(
            lines.map { line ->
                val part = ChartPart.entries.first { it.label == line.label }
                ChartValue(line.label, (data.growthByPart[part]?.lastOrNull() ?: 0).toFloat(), line.color)
            },
            suffix = { value ->
                val part = ChartPart.entries.first { it.label == value.label }
                val size = totals[part] ?: 0
                "${value.value.toInt()} of $size · ${percentLabel(if (size == 0) 0 else (value.value.toInt().coerceAtMost(size) * 1000 / size))}"
            }
        )
    }
}

/** Tenths of a percent as "4.8%", or "12%" from ten up. */
internal fun percentLabel(tenths: Int): String =
    if (tenths >= 100 || tenths % 10 == 0) "${tenths / 10}%" else "${tenths / 10}.${tenths % 10}%"

// ---- Coming up

private fun upcomingSpec(data: ProgressChartsData): ChartSpec {
    val perDay = (0 until ProgressCharts.AheadDays).map { day -> data.upcoming.values.sumOf { it.getOrElse(day) { 0 } } }
    val today = perDay.firstOrNull() ?: 0
    val all = perDay.sum()
    val busiest = perDay.indices.drop(1).maxByOrNull { perDay[it] }?.takeIf { perDay[it] > 0 }
    return ChartSpec(
        title = "Coming up",
        glyph = "先",
        tint = StudyTint.Sentences,
        summary = if (all == 0) "Reviews due over the next two weeks"
        else "$today due today · $all in the next two weeks",
        fileName = "nihonjo-coming-up"
    ) {
        if (all == 0) {
            EmptyChart("Study a few kanji or words and their reviews show here.")
            return@ChartSpec
        }
        val start = data.growth.last()
        val labels = (0 until ProgressCharts.AheadDays).map { day ->
            "${start.plus(day, DateTimeUnit.DAY).dayOfMonth}"
        }
        // All two weeks fit across, so the busiest day is always in sight (and in a shared picture).
        ColumnChart(labels, perDay, StudyTint.Sentences.color, highlight = busiest ?: 0)
        Spacer(Modifier.height(12.dp))
        ChartLegend(
            ChartPart.entries.mapNotNull { part ->
                val n = data.upcoming[part]?.sum() ?: 0
                if (n == 0) null else ChartValue(part.label, n.toFloat(), part.tint.color)
            }
        )
        Text(
            busiest?.let { "Busiest day ahead: ${start.plus(it, DateTimeUnit.DAY).short()}, with ${perDay[it]} reviews. Anything overdue counts as today." }
                ?: "Anything overdue counts as today.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp)
        )
    }
}

// ---- Habits

private val WeekdayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val WeekdayFull = listOf("Mondays", "Tuesdays", "Wednesdays", "Thursdays", "Fridays", "Saturdays", "Sundays")

private fun weekdaySpec(data: ProgressChartsData): ChartSpec {
    val best = data.weekdays.indices.maxByOrNull { data.weekdays[it] }?.takeIf { data.weekdays[it] > 0 }
    return ChartSpec(
        title = "Your week",
        glyph = "週",
        tint = StudyTint.Grammar,
        summary = best?.let { "You review most on ${WeekdayFull[it]}" } ?: "Reviews on each day of the week",
        fileName = "nihonjo-week"
    ) {
        if (best == null) {
            EmptyChart("Your study days show here after a few reviews.")
            return@ChartSpec
        }
        ColumnChart(WeekdayNames, data.weekdays, StudyTint.Grammar.color)
    }
}

/** Minutes as "45 min", "2 h" or "1 h 20 min". */
internal fun minutesLabel(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

private fun studyTimeSpec(data: ProgressChartsData): ChartSpec {
    val minutes = data.studyMinutes
    val total = minutes.sum()
    val week = minutes.takeLast(7).sum()
    val average = (total + minutes.size / 2) / minutes.size.coerceAtLeast(1)
    return ChartSpec(
        title = "Study time",
        glyph = "時",
        tint = StudyTint.Skill,
        summary = if (total == 0) "Minutes studied each day"
        else "${minutesLabel(average)} a day on average · ${minutesLabel(week)} this week",
        fileName = "nihonjo-study-time"
    ) {
        if (total == 0) {
            EmptyChart("Your study time shows here after a few reviews.")
            return@ChartSpec
        }
        val today = data.growth.last()
        val labels = minutes.indices.map { i ->
            "${today.minus(minutes.size - 1 - i, DateTimeUnit.DAY).dayOfMonth}"
        }
        ColumnChart(labels, minutes, StudyTint.Skill.color)
        val best = minutes.indices.maxByOrNull { minutes[it] }!!
        Text(
            "Your longest day in the last two weeks: ${today.minus(minutes.size - 1 - best, DateTimeUnit.DAY).short()}, " +
                    "${minutesLabel(minutes[best])}. Each review counts for up to a minute.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp)
        )
    }
}

// ---- Tests

private fun examSpec(data: ProgressChartsData): ChartSpec {
    val last = data.exams.last()
    val passed = data.exams.count { it.passed }
    return ChartSpec(
        title = "Test scores",
        glyph = "試",
        tint = StudyTint.Kanji,
        summary = "Last ${last.levelLabel} test ${last.percent}%${if (last.passed) ", passed" else ""} · passed $passed of ${data.exams.size}",
        fileName = "nihonjo-tests"
    ) {
        AreaChart(
            lines = listOf(ChartLine("Score", data.exams.map { it.percent }, StudyTint.Kanji.color)),
            startLabel = data.exams.first().date.short(),
            endLabel = last.date.short(),
            guide = 100,
            dots = true
        )
        Text(
            "Each dot is one test, oldest on the left. The line at the top is 100%.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}
