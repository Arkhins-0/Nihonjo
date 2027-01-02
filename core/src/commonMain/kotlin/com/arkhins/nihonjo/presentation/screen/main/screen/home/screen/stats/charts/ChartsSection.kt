package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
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
import androidx.compose.ui.graphics.Color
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
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.PartRow
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.SideGroup
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.cardSide
import org.koin.compose.koinInject

internal val Months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
internal fun LocalDate.short(): String = "$dayOfMonth ${Months[monthNumber - 1]}"

internal val ChartPart.tint: StudyTint
    get() = when (this) {
        ChartPart.Kanji -> StudyTint.Kanji
        ChartPart.Words -> StudyTint.Words
        ChartPart.Grammar -> StudyTint.Grammar
    }

internal val MemoryBand.tint: StudyTint
    get() = when (this) {
        MemoryBand.Strong -> StudyTint.Sentences
        MemoryBand.Good -> StudyTint.Words
        MemoryBand.Fading -> StudyTint.Grammar
        MemoryBand.Weak -> StudyTint.Kanji
    }

/**
 * "図表 Charts" on the Progress tab: reviews coming up, memory, what is completed, growth,
 * strength per part, your week, study time and test scores, each on its own card with a share button. Reloaded after
 * every practice, as the rest of the tab is.
 */
@Composable
fun ChartsSection(
    course: CourseDashboard,
    margin: Dp,
    onOpenAll: (() -> Unit)? = null,
    /** Opens the Memory page, at a band or (null) at every item. */
    onOpenMemory: ((MemoryBand?) -> Unit)? = null,
    /** Opens Reviews ahead: what comes back on each day. */
    onOpenReviews: (() -> Unit)? = null
) {
    val loader = koinInject<ProgressCharts>()
    val courseManager = koinInject<CourseManager>()
    val data by produceState<ProgressChartsData?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect { value = loader.load() }
    }
    Column {
        EditorialSection("Charts", "図表", margin = margin)
        val side = cardSide(margin)
        data?.let { loaded ->
            Column(
                Modifier.padding(horizontal = side),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                chartSpecs(loaded, course, onOpenMemory, onOpenReviews).forEach { ChartCard(it) }
            }
        }
        // Closing the cards: the one way in to the Charts page, where growth, reviews ahead, your week
        // and study time can be stretched over the whole record or any range. Shown while the cards load too.
        if (onOpenAll != null) {
            SideGroup(side, Modifier.padding(top = if (data == null) 0.dp else 12.dp)) {
                ListRow(
                    glyph = "全",
                    title = "All charts",
                    detail = "Growth, reviews ahead, your week and study time over any range",
                    color = StudyTint.Words.block,
                    onClick = onOpenAll
                )
            }
        }
    }
}

@Composable
private fun chartSpecs(
    data: ProgressChartsData,
    course: CourseDashboard,
    onOpenMemory: ((MemoryBand?) -> Unit)?,
    onOpenReviews: (() -> Unit)?
): List<ChartSpec> = buildList {
    // What comes back first, then how well it is held, how far the course is, and the habits.
    add(upcomingSpec(data, onOpenReviews))
    add(memorySpec(data, onOpenMemory))
    add(completedSpec(course))
    add(growthSpec(data, course))
    add(strengthSpec(data))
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

/** The short range of a band, as on its tile. */
internal val MemoryBand.range: String
    get() = when (this) {
        MemoryBand.Strong -> "90%+"
        MemoryBand.Good -> "75–89%"
        MemoryBand.Fading -> "50–74%"
        MemoryBand.Weak -> "below 50%"
    }

/**
 * One memory band as a solid tile in its colour: count, name and range. It opens the Memory page at
 * that band where [onClick] is given; [selected] rings it, on the Memory page.
 */
@Composable
internal fun MemoryBandTile(
    band: MemoryBand,
    count: Int,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val haptic = rememberHaptic()
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.clip(shape)
            .background(band.tint.block)
            // The ring only marks the chosen band, on the Memory page.
            .then(if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable { haptic(Haptic.Tick); onClick() } else Modifier)
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Text(
            count.toString(),
            fontSize = 26.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            color = Color.White,
            maxLines = 1
        )
        Text(band.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
        Text(band.range, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.86f), maxLines = 1)
    }
}

private fun memorySpec(data: ProgressChartsData, onOpen: ((MemoryBand?) -> Unit)?): ChartSpec {
    val total = data.memoryTotal
    val bands = MemoryBand.entries.associateWith { band -> data.memory.values.sumOf { it[band] ?: 0 } }
    val held = (bands[MemoryBand.Strong] ?: 0) + (bands[MemoryBand.Good] ?: 0)
    return ChartSpec(
        title = "Memory",
        glyph = "記",
        tint = StudyTint.Skill,
        figure = if (total == 0) null else "${held * 100 / total}%",
        summary = if (total == 0) "How much would stay with you a month from now"
        else "${held * 100 / total}% of $total items would still be held in a month",
        fileName = "nihonjo-memory"
    ) {
        if (total == 0) {
            EmptyChart("Review a few cards and your memory shows here.")
            return@ChartSpec
        }
        // Every item as a dot, the strongest first: the whole of what you know at a glance.
        MemoryField(data.memoryItems.asReversed().map { (_, percent) -> MemoryBand.of(percent).tint.color })
        val open = onOpen?.takeIf { LocalChartInteractive.current }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MemoryBand.entries.forEach { band ->
                MemoryBandTile(
                    band, bands[band] ?: 0,
                    modifier = Modifier.weight(1f),
                    onClick = open?.let { { it(band) } }
                )
            }
        }

        // The forgetting curve: what would be left, day by day, with no more reviews.
        val lines = ChartPart.entries.mapNotNull { part ->
            data.memoryCurve[part]?.let { ChartLine(part.label, it, part.tint.color) }
        }
        if (lines.isNotEmpty()) {
            Text(
                "If you stopped reviewing today",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 18.dp)
            )
            Text(
                "How much you would still remember on each of the next 30 days",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            // The curve is kept in tenths of a percent, so it falls smoothly rather than in steps.
            val low = lines.minOf { it.values.minOrNull() ?: 0 } / 10
            AreaChart(
                lines,
                startLabel = "Today",
                endLabel = "In a month",
                height = 140.dp,
                valueLabel = { "${(it + 5) / 10}%" },
                floor = ((low - 10) / 10 * 10).coerceIn(0, 80) * 10,
                ceiling = 1000
            )
            Spacer(Modifier.height(10.dp))
            ChartLegend(
                lines.map { ChartValue(it.label, (it.values.lastOrNull() ?: 0).toFloat(), it.color) },
                suffix = { value ->
                    val line = lines.first { it.label == value.label }.values
                    "${(line.getOrElse(7) { line.last() } + 5) / 10}% in a week · ${(line.last() + 5) / 10}% in a month"
                }
            )
        }
        Text(
            "The chance you would still remember each item a month from now if you stopped reviewing. " +
                    "Every review you get right pushes it up.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp)
        )
        if (open != null) {
            PartRow(
                glyph = "覧",
                title = "See every kanji and word",
                detail = "Sorted by how firmly each is held, with the weakest ready to review",
                tint = StudyTint.Skill,
                modifier = Modifier.padding(top = 14.dp),
                onClick = { open(null) }
            )
        }
    }
}

// ---- Strength per part

private fun strengthTint(label: String): StudyTint = when (label) {
    "Kanji" -> StudyTint.Kanji
    "Words" -> StudyTint.Words
    "Grammar" -> StudyTint.Grammar
    "Reading" -> StudyTint.Sentences
    else -> StudyTint.Dialogue
}

private fun strengthSpec(data: ProgressChartsData): ChartSpec {
    val measured = data.strength.filter { it.percent != null }
    val best = measured.maxByOrNull { it.percent!! }
    val worst = measured.minByOrNull { it.percent!! }
    return ChartSpec(
        title = "Strength by part",
        glyph = "力",
        tint = StudyTint.Dialogue,
        figure = measured.takeIf { it.isNotEmpty() }?.let { list -> "${list.sumOf { it.percent!! } / list.size}%" },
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
        // One ring per part, the outer one first: a full ring is 100 %.
        val average = measured.sumOf { it.percent!! } / measured.size
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingsChart(
                rings = measured.map { RingValue(it.label, it.percent!! / 100f, strengthTint(it.label).color) },
                modifier = Modifier.width(150.dp),
                centre = "$average%",
                centreLabel = "overall"
            )
            Spacer(Modifier.width(18.dp))
            ChartLegend(
                measured.map { ChartValue(it.label, it.percent!!.toFloat(), strengthTint(it.label).color) },
                Modifier.weight(1f),
                suffix = { "${it.value.toInt()}%" }
            )
        }
        Spacer(Modifier.height(12.dp))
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
        figure = if (total == 0) null else "${done * 100 / total}%",
        summary = if (total == 0) "What you have covered of each level" else "${done * 100 / total}% of the ${course.target.label} course · $done of $total",
        fileName = "nihonjo-completed"
    ) {
        fun partsOf(level: com.arkhins.nihonjo.core.course.LevelProgress) = listOf(
            Triple("Kanji", level.kanjiStarted.coerceAtMost(level.kanjiTotal) to level.kanjiTotal, StudyTint.Kanji),
            Triple("Words", level.vocabStarted.coerceAtMost(level.vocabTotal) to level.vocabTotal, StudyTint.Words),
            Triple("Grammar", level.grammarLearned to level.grammarTotal, StudyTint.Grammar),
            Triple("Reading", level.readingDone to level.readingTotal, StudyTint.Sentences)
        )
        // A dial per level: four rings, kanji outside to reading inside, the level in the middle.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            course.levels.forEach { level ->
                val parts = partsOf(level)
                val levelDone = parts.sumOf { it.second.first }
                val levelTotal = parts.sumOf { it.second.second }
                val levelColor = levelTint(level.level.label).color
                Column(Modifier.weight(1f).widthIn(max = 110.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    RingsChart(
                        rings = parts.map { (name, counts, tint) ->
                            RingValue(name, if (counts.second == 0) 0f else counts.first.toFloat() / counts.second, tint.color)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        centre = level.level.label,
                        centreColor = levelColor,
                        centreSize = 15.sp,
                        maxStroke = 7.dp
                    )
                    Text(
                        if (levelTotal == 0) "–" else "${levelDone * 100 / levelTotal}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = levelColor,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
        // Each level's own counts: a row per part, a column per level, done over the level's total.
        Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(72.dp))
                course.levels.forEach { level ->
                    Text(
                        level.level.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = levelTint(level.level.label).color,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            listOf("Kanji" to StudyTint.Kanji, "Words" to StudyTint.Words, "Grammar" to StudyTint.Grammar, "Reading" to StudyTint.Sentences)
                .forEachIndexed { row, (name, tint) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.width(72.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(tint.color))
                            Text(
                                name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                        course.levels.forEach { level ->
                            val (done, of) = partsOf(level)[row].second
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    done.toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (of > 0 && done >= of) tint.color else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    "of $of",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
        }
        Text(
            "Each dial is a level: kanji on the outer ring, then words, grammar and reading. Under them, what is done of each level.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp)
        )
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
        figure = if (total == 0) null else "+$started",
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

private fun upcomingSpec(data: ProgressChartsData, onOpen: (() -> Unit)?): ChartSpec {
    val perDay = (0 until ProgressCharts.AheadDays).map { day -> data.upcoming.values.sumOf { it.getOrElse(day) { 0 } } }
    val today = perDay.firstOrNull() ?: 0
    val all = perDay.sum()
    val busiest = perDay.indices.drop(1).maxByOrNull { perDay[it] }?.takeIf { perDay[it] > 0 }
    return ChartSpec(
        title = "Coming up",
        glyph = "先",
        tint = StudyTint.Sentences,
        figure = if (all == 0) null else "$today",
        summary = if (all == 0) "Reviews due over the next two weeks"
        else "$today due today · $all in the next two weeks",
        fileName = "nihonjo-coming-up"
    ) {
        if (all == 0) {
            EmptyChart("Study a few kanji or words and their reviews show here.")
            return@ChartSpec
        }
        val start = data.growth.last()
        // Two weeks as a small calendar, each day filled deeper the more is due.
        HeatCalendar(start = start, values = perDay, color = StudyTint.Sentences.color, today = start)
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
        if (onOpen != null && LocalChartInteractive.current) {
            PartRow(
                glyph = "暦",
                title = "See each day",
                detail = "Every kanji and word that comes back on a day you pick",
                tint = StudyTint.Sentences,
                modifier = Modifier.padding(top = 14.dp),
                onClick = onOpen
            )
        }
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
        figure = best?.let { WeekdayNames[it] },
        summary = best?.let { "You review most on ${WeekdayFull[it]}" } ?: "Reviews on each day of the week",
        fileName = "nihonjo-week"
    ) {
        if (best == null) {
            EmptyChart("Your study days show here after a few reviews.")
            return@ChartSpec
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            RadialWeekChart(
                WeekdayNames, data.weekdays, StudyTint.Grammar.color,
                modifier = Modifier.fillMaxWidth(0.8f).widthIn(max = 280.dp),
                centre = WeekdayNames[best],
                centreLabel = "${data.weekdays[best]} reviews"
            )
        }
        Text(
            "Reviews on each day of the week over the last ${ProgressCharts.HabitDays} days. The busiest day is solid.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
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
        figure = if (total == 0) null else minutesLabel(average),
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
        WaveChart(labels, minutes, StudyTint.Skill.color, valueLabel = ::minutesLabel)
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
        figure = "${last.percent}%",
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
