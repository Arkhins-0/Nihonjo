package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.ui.rememberReducedMotion
import kotlinx.coroutines.flow.first
import kotlinx.datetime.plus
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** 0 to 1 as the chart first shows: bars grow, rings sweep, lines draw. At once with reduced motion. */
@Composable
internal fun rememberGrow(key: Any?): Float {
    val reduced = rememberReducedMotion()
    val grow = remember(key) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(key) {
        if (!reduced) grow.animateTo(1f, tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }
    return grow.value
}

/** One slice of a donut or one bar, with its colour. */
data class ChartValue(val label: String, val value: Float, val color: Color)

/** The colour dot, name and figure of each slice, beside or under a donut. */
@Composable
fun ChartLegend(values: List<ChartValue>, modifier: Modifier = Modifier, suffix: (ChartValue) -> String = { it.value.toInt().toString() }) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { value ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(value.color))
                Text(
                    value.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 8.dp).weight(1f)
                )
                Text(
                    suffix(value),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = value.color
                )
            }
        }
    }
}

/** One line on an area chart. */
data class ChartLine(val label: String, val values: List<Int>, val color: Color)

/**
 * Lines drawn as smooth curves with their area softly filled under them, first and last day
 * named under the chart. Used for the items started over the last weeks, one line per part.
 */
@Composable
fun AreaChart(
    lines: List<ChartLine>,
    startLabel: String,
    endLabel: String,
    modifier: Modifier = Modifier,
    height: Dp = 170.dp,
    guide: Int? = null,
    guideColor: Color = MaterialTheme.colorScheme.outline,
    dots: Boolean = false,
    /** When set, the top and middle lines are named with the value they stand for. */
    valueLabel: ((Int) -> String)? = null,
    /** The value at the foot of the chart, and at its top (else the highest value). */
    floor: Int = 0,
    ceiling: Int? = null
) {
    val grow = rememberGrow(lines.map { it.values })
    val web = MaterialTheme.colorScheme.outlineVariant
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val count = lines.maxOfOrNull { it.values.size } ?: 0
    val max = (ceiling ?: max(1, lines.maxOfOrNull { it.values.maxOrNull() ?: 0 } ?: 0).let { if (guide != null) max(it, guide) else it })
        .coerceAtLeast(floor + 1)
    fun share(v: Int): Float = (v - floor).toFloat() / (max - floor)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val top = if (valueLabel != null) 18.dp.toPx() else 8.dp.toPx()
            val chartHeight = size.height - top
            listOf(0f, 0.5f, 1f).forEach { f ->
                val y = top + chartHeight * (1 - f)
                drawLine(web, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = if (f > 0f) PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) else null)
                if (valueLabel != null && f > 0f) {
                    val name = measurer.measure(valueLabel(floor + ((max - floor) * f).roundToInt()), labelStyle)
                    drawText(name, topLeft = Offset(0f, y - name.size.height - 2.dp.toPx()))
                }
            }
            if (count < 2) return@Canvas
            if (guide != null) {
                val y = top + chartHeight * (1 - share(guide))
                drawLine(guideColor, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            }
            val step = size.width / (count - 1)
            // Drawn up to where the growing animation has reached.
            val reach = (count - 1) * grow
            lines.forEach { line ->
                val points = line.values.mapIndexed { i, v -> Offset(step * i, top + chartHeight * (1 - share(v))) }
                    .filterIndexed { i, _ -> i <= reach.toInt() + 1 }
                if (points.size < 2) return@forEach
                val curve = Path().apply {
                    moveTo(points[0].x, points[0].y)
                    for (i in 1 until points.size) {
                        val a = points[i - 1]
                        val b = points[i]
                        val midX = (a.x + b.x) / 2
                        cubicTo(midX, a.y, midX, b.y, b.x, b.y)
                    }
                }
                val area = Path().apply {
                    addPath(curve)
                    lineTo(points.last().x, top + chartHeight)
                    lineTo(points.first().x, top + chartHeight)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(line.color.copy(alpha = 0.28f), line.color.copy(alpha = 0.02f)), startY = top, endY = top + chartHeight))
                drawPath(curve, line.color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                if (dots) points.forEach { drawCircle(line.color, 3.5.dp.toPx(), it) }
                else {
                    drawCircle(line.color.copy(alpha = 0.18f), 10.dp.toPx(), points.last())
                    drawCircle(line.color, 4.5.dp.toPx(), points.last())
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(startLabel, style = labelStyle)
            Spacer(Modifier.weight(1f))
            Text(endLabel, style = labelStyle)
        }
    }
}

/** A thin bar split by parts of a whole: how much of a level's kanji, words, grammar and reading is done. */
@Composable
fun ProgressRowBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val grow = rememberGrow(fraction)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        val w = size.width * fraction.coerceIn(0f, 1f) * grow
        if (w > 0f) drawRoundRect(color, size = Size(max(w, size.height), size.height), cornerRadius = r)
    }
}

/** The shapes used by the charts' cards. */
internal val ChartCardShape = RoundedCornerShape(22.dp)

// ---- Newer chart shapes: rings, dials, fields and waves. None of them scrolls, so a shared
// picture always holds the whole chart.

/** One ring of a [RingsChart]: how full it is (0 to 1) and its colour. */
data class RingValue(val label: String, val fraction: Float, val color: Color)

/**
 * Rings inside each other, one per part, each filled round from the top as far as its share:
 * the outer ring first. [centre] and [centreLabel] sit in the middle.
 */
@Composable
fun RingsChart(
    rings: List<RingValue>,
    modifier: Modifier = Modifier,
    centre: String? = null,
    centreLabel: String? = null,
    centreColor: Color = MaterialTheme.colorScheme.onSurface,
    centreSize: androidx.compose.ui.unit.TextUnit = 26.sp,
    maxStroke: Dp = 14.dp
) {
    val grow = rememberGrow(rings.map { it.fraction })
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        // The space inside the innermost ring, worked out as the canvas does, so the figure in the
        // middle is sized to fit it and never touches a ring.
        val n = rings.size.coerceAtLeast(1)
        val outer = minOf(maxWidth, maxHeight) / 2
        val ringStroke = minOf(maxStroke, outer * 0.62f / (n * 1.35f))
        val inner = (outer - ringStroke * 1.35f * n).coerceAtLeast(0.dp)
        // Wide enough for its letters across two thirds of the inner circle, and short enough to sit in it.
        val letters = (centre?.length ?: 1).coerceAtLeast(2)
        val fitted = minOf(centreSize.value, inner.value * 2 * 0.66f / (letters * 0.62f), inner.value * 0.9f).sp
        val labelSize = minOf(11f, inner.value * 0.34f).sp
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
            val n = rings.size.coerceAtLeast(1)
            val radius = size.minDimension / 2
            // The rings and the gaps between them share the outer half of the radius.
            val stroke = minOf(maxStroke.toPx(), radius * 0.62f / (n * 1.35f))
            val gap = stroke * 0.35f
            rings.forEachIndexed { i, ring ->
                val r = radius - stroke / 2 - i * (stroke + gap)
                if (r <= stroke / 2) return@forEachIndexed
                val topLeft = Offset(center.x - r, center.y - r)
                val arc = Size(r * 2, r * 2)
                drawArc(ring.color.copy(alpha = 0.16f), 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
                val sweep = 360f * ring.fraction.coerceIn(0f, 1f) * grow
                if (sweep > 0f) drawArc(ring.color, -90f, sweep, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        if (centre != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(centre, fontSize = fitted, lineHeight = fitted * 1.1f, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, color = centreColor, maxLines = 1)
                if (centreLabel != null) {
                    Text(
                        centreLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = labelSize,
                        lineHeight = labelSize * 1.2f,
                        letterSpacing = 0.6.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * A dial of seven wedges, Monday at the top and on round the clock, each reaching out as far as
 * that day's share of the busiest day. The busiest day is solid, the rest lighter; its name sits
 * in the middle.
 */
@Composable
fun RadialWeekChart(
    labels: List<String>,
    values: List<Int>,
    color: Color,
    modifier: Modifier = Modifier,
    centre: String? = null,
    centreLabel: String? = null
) {
    val grow = rememberGrow(values)
    val track = color.copy(alpha = 0.12f)
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
    val best = values.indices.maxByOrNull { values[it] }?.takeIf { values[it] > 0 }
    val max = max(1, values.maxOrNull() ?: 0)
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
            val n = values.size
            if (n == 0) return@Canvas
            val labelSpace = 22.dp.toPx()
            val outer = size.minDimension / 2 - labelSpace
            val inner = outer * 0.36f
            val slice = 360f / n
            val gap = 5f
            values.forEachIndexed { i, value ->
                val start = -90f + i * slice - slice / 2 + gap / 2
                val sweep = slice - gap
                fun band(from: Float, to: Float, c: Color) {
                    val r = (from + to) / 2
                    drawArc(
                        c, start, sweep, false,
                        Offset(center.x - r, center.y - r), Size(r * 2, r * 2),
                        style = Stroke(to - from, cap = StrokeCap.Butt)
                    )
                }
                band(inner, outer, track)
                val reach = (outer - inner) * value / max * grow
                if (reach > 0f) band(inner, inner + reach, if (i == best) color else color.copy(alpha = 0.5f))
                val angle = (-90.0 + i * slice) * PI / 180
                val label = measurer.measure(labels[i], labelStyle.copy(color = if (i == best) color else labelStyle.color))
                val at = Offset(
                    center.x + ((outer + labelSpace / 2) * cos(angle)).toFloat(),
                    center.y + ((outer + labelSpace / 2) * sin(angle)).toFloat()
                )
                drawText(label, topLeft = Offset(at.x - label.size.width / 2f, at.y - label.size.height / 2f))
            }
        }
        if (centre != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(centre, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
                if (centreLabel != null) {
                    Text(centreLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

/**
 * One dot per item, the strongest first, each in the colour of how firmly it is held, so the
 * whole of what you know shows at a glance. With more items than fit, a dot stands for a few
 * ([itemsPerDot]), taking the colour of the middle one.
 */
@Composable
fun MemoryField(
    colors: List<Color>,
    modifier: Modifier = Modifier,
    maxDots: Int = MemoryFieldMaxDots
) {
    val grow = rememberGrow(colors.size)
    val per = itemsPerDot(colors.size, maxDots)
    val dots = colors.chunked(per).map { it[it.size / 2] }
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth()) {
        val slot = 12.dp
        val columns = (maxWidth / slot).toInt().coerceAtLeast(1)
        val rows = (dots.size + columns - 1) / columns
        Canvas(Modifier.fillMaxWidth().height(slot * rows.coerceAtLeast(1))) {
            val step = size.width / columns
            val radius = step * 0.34f
            val shown = dots.size * grow
            dots.forEachIndexed { i, c ->
                val alpha = (shown - i).coerceIn(0f, 1f)
                if (alpha <= 0f) return@forEachIndexed
                val x = step * (i % columns) + step / 2
                val y = step * (i / columns) + step / 2
                drawCircle(c.copy(alpha = c.alpha * alpha), radius, Offset(x, y))
            }
        }
    }
}

const val MemoryFieldMaxDots = 300

/** How many items each dot of a [MemoryField] stands for. */
fun itemsPerDot(items: Int, maxDots: Int = MemoryFieldMaxDots): Int = ((items + maxDots - 1) / maxDots).coerceAtLeast(1)

/**
 * Days as a small calendar: a row of seven from [start], each day a rounded square filled deeper
 * the more is on it, with its count. [today] gets a ring. Used for the reviews coming up.
 */
@Composable
fun HeatCalendar(
    start: kotlinx.datetime.LocalDate,
    values: List<Int>,
    color: Color,
    modifier: Modifier = Modifier,
    today: kotlinx.datetime.LocalDate? = null
) {
    val grow = rememberGrow(values)
    val max = max(1, values.maxOrNull() ?: 0)
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val weekdayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (0 until 7).forEach { i ->
                Text(
                    weekdayNames[start.plus(i, kotlinx.datetime.DateTimeUnit.DAY).dayOfWeek.ordinal],
                    style = MaterialTheme.typography.labelSmall,
                    color = quiet,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        values.chunked(7).forEachIndexed { week, days ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0 until 7).forEach { d ->
                    val index = week * 7 + d
                    val value = days.getOrNull(d)
                    Box(Modifier.weight(1f).aspectRatio(1f)) {
                        if (value == null) return@Box
                        val date = start.plus(index, kotlinx.datetime.DateTimeUnit.DAY)
                        val depth = if (value == 0) 0f else (0.2f + 0.8f * value / max) * grow
                        val fill = if (value == 0) empty else color.copy(alpha = depth.coerceAtLeast(0.08f))
                        val shape = RoundedCornerShape(10.dp)
                        Box(
                            Modifier.fillMaxSize().clip(shape).background(fill)
                                .then(if (date == today) Modifier.border(1.5.dp, ink.copy(alpha = 0.7f), shape) else Modifier),
                        ) {
                            val onFill = if (depth > 0.55f) Color.White else ink
                            Text(
                                date.dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = onFill.copy(alpha = 0.75f),
                                modifier = Modifier.padding(start = 5.dp, top = 3.dp)
                            )
                            if (value > 0) {
                                Text(
                                    value.toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = onFill,
                                    maxLines = 1,
                                    modifier = Modifier.align(Alignment.Center).padding(top = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        // The scale, lightest to deepest.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Text("Fewer", style = MaterialTheme.typography.labelSmall, color = quiet)
            listOf(0.2f, 0.45f, 0.7f, 1f).forEach { a ->
                Box(Modifier.padding(start = 4.dp).size(10.dp).clip(RoundedCornerShape(3.dp)).background(color.copy(alpha = a)))
            }
            Text("More", style = MaterialTheme.typography.labelSmall, color = quiet, modifier = Modifier.padding(start = 4.dp))
        }
    }
}

/**
 * A smooth line through each day (or week, or month) with its area softly filled, a small ring
 * on every point while they are few, and the highest point lit with its figure. All points fit
 * the width, however many there are: names under it are thinned out so they never touch.
 */
@Composable
fun WaveChart(
    labels: List<String>,
    values: List<Int>,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
    highlight: Int? = values.indices.maxByOrNull { values[it] }?.takeIf { values[it] > 0 },
    valueLabel: (Int) -> String = { it.toString() }
) {
    val grow = rememberGrow(values)
    val web = MaterialTheme.colorScheme.outlineVariant
    val page = plainCardColor()
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val peakStyle = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.Bold)
    val max = max(1, values.maxOrNull() ?: 0)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val n = values.size
        if (n == 0) return@Canvas
        val top = 30.dp.toPx()
        val bottom = 20.dp.toPx()
        val side = 10.dp.toPx()
        val chartHeight = size.height - top - bottom
        val baseY = top + chartHeight
        listOf(0.5f, 1f).forEach { f ->
            val y = top + chartHeight * (1 - f)
            drawLine(web.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
        }
        drawLine(web, Offset(0f, baseY), Offset(size.width, baseY), 1.dp.toPx())
        val step = if (n == 1) 0f else (size.width - 2 * side) / (n - 1)
        val points = values.mapIndexed { i, v ->
            Offset(if (n == 1) size.width / 2 else side + step * i, top + chartHeight * (1 - v.toFloat() / max * grow))
        }
        val curve = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) {
                val a = points[i - 1]
                val b = points[i]
                val midX = (a.x + b.x) / 2
                cubicTo(midX, a.y, midX, b.y, b.x, b.y)
            }
        }
        val area = Path().apply {
            addPath(curve)
            lineTo(points.last().x, baseY)
            lineTo(points.first().x, baseY)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.34f), color.copy(alpha = 0.02f)), startY = top, endY = baseY))
        drawPath(curve, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (n <= 31) points.forEachIndexed { i, p ->
            if (i == highlight) return@forEachIndexed
            drawCircle(color, 3.5.dp.toPx(), p)
            drawCircle(page, 1.6.dp.toPx(), p)
        }
        highlight?.let { i ->
            val p = points[i]
            drawCircle(color.copy(alpha = 0.18f), 11.dp.toPx(), p)
            drawCircle(color, 5.dp.toPx(), p)
            drawCircle(Color.White, 2.dp.toPx(), p)
            val text = measurer.measure(valueLabel(values[i]), peakStyle)
            val padX = 7.dp.toPx()
            val w = text.size.width + padX * 2
            val h = text.size.height + 4.dp.toPx()
            val x = (p.x - w / 2).coerceIn(0f, size.width - w)
            val y = (p.y - h - 10.dp.toPx()).coerceAtLeast(0f)
            drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(h / 2))
            drawText(text, topLeft = Offset(x + padX, y + 2.dp.toPx()))
        }
        // Names under the line, thinned so they never touch; the last one always shows.
        val measured = labels.map { measurer.measure(it, labelStyle) }
        val widest = measured.maxOfOrNull { it.size.width } ?: 0
        val every = if (n <= 1 || step <= 0f) 1 else kotlin.math.ceil((widest + 8.dp.toPx()) / step).toInt().coerceAtLeast(1)
        var lastRight = -1f
        val shownIndices = (0 until n).filter { it % every == 0 }.toMutableList()
        if ((n - 1) !in shownIndices) {
            shownIndices.removeLastOrNull()?.let { if (n - 1 - it < every / 2 && shownIndices.isNotEmpty()) Unit else shownIndices += it }
            shownIndices += n - 1
        }
        shownIndices.forEach { i ->
            val label = measured.getOrNull(i) ?: return@forEach
            val x = (points[i].x - label.size.width / 2f).coerceIn(0f, size.width - label.size.width)
            if (x < lastRight + 4.dp.toPx()) return@forEach
            drawText(label, topLeft = Offset(x, size.height - label.size.height))
            lastRight = x + label.size.width
        }
    }
}
