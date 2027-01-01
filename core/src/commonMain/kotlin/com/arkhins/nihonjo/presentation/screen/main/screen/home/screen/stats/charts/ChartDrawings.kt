package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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

/** Degrees of the line between two slices of a donut, and the least a slice is drawn. */
private const val DonutGap = 2.5f
private const val DonutMinSweep = 4f

/**
 * A ring cut into slices with a thin line between each, so it reads as one whole; a slice of only a
 * few items still shows as a sliver. The total sits inside.
 */
@Composable
fun DonutChart(
    values: List<ChartValue>,
    centre: String,
    centreLabel: String,
    modifier: Modifier = Modifier,
    size: Dp = 168.dp
) {
    val grow = rememberGrow(values)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = 20.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            val shown = values.filter { it.value > 0f }
            val total = shown.sumOf { it.value.toDouble() }.toFloat()
            if (total <= 0f) return@Canvas
            // Slices meet with a thin line between them and flat ends, so the ring stays whole: round
            // ends took a wide bite out of it at every join, and turned a small slice into a lone dot.
            // Every slice gets at least a sliver, so a band of a few items still shows.
            val gap = if (shown.size > 1) DonutGap else 0f
            val free = 360f - gap * shown.size
            val wanted = shown.map { maxOf(free * it.value / total, DonutMinSweep) }
            val scale = free / wanted.sum()
            // While it grows in, the whole ring opens from the top: each slice and its place scale together.
            var along = gap / 2
            shown.forEachIndexed { index, slice ->
                val sweep = wanted[index] * scale
                drawArc(slice.color, -90f + along * grow, sweep * grow, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                along += sweep + gap
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centre, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, color = MaterialTheme.colorScheme.onSurface)
            Text(
                centreLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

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

/**
 * A spider web with one spoke per part, each 0 to 100, so parts measured on different scales
 * (memory, test scores) can sit side by side, as Arkhime's normalised genre chart does. A part
 * with nothing to measure shows "–" and pulls its corner to the middle.
 */
@Composable
fun RadarChart(
    labels: List<String>,
    values: List<Int?>,
    color: Color,
    modifier: Modifier = Modifier
) {
    val grow = rememberGrow(values)
    val measurer = rememberTextMeasurer()
    val web = MaterialTheme.colorScheme.outlineVariant
    val text = MaterialTheme.colorScheme.onSurface
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = text, fontWeight = FontWeight.Bold)
    val valueStyle = MaterialTheme.typography.labelSmall.copy(color = quiet)
    Canvas(modifier.fillMaxWidth().aspectRatio(if (labels.size == 3) 1.35f else 1.15f)) {
        val n = labels.size
        if (n < 3) return@Canvas
        // Fit the web's real outline (a triangle reaches higher than it reaches down), not a circle.
        val sines = (0 until n).map { sin(-PI / 2 + 2 * PI * it / n).toFloat() }
        val cosines = (0 until n).map { cos(-PI / 2 + 2 * PI * it / n).toFloat() }
        val margin = 52.dp.toPx()
        val radius = minOf(
            (size.width - 2 * margin) / (cosines.max() - cosines.min()),
            (size.height - 2 * margin) / (sines.max() - sines.min())
        )
        val centre = Offset(
            size.width / 2 - radius * (cosines.max() + cosines.min()) / 2,
            size.height / 2 - radius * (sines.max() + sines.min()) / 2
        )
        fun point(i: Int, fraction: Float): Offset {
            val angle = -PI / 2 + 2 * PI * i / n
            return Offset(centre.x + (radius * fraction * cos(angle)).toFloat(), centre.y + (radius * fraction * sin(angle)).toFloat())
        }
        // The web: rings at 25, 50, 75 and 100, and the spokes.
        listOf(0.25f, 0.5f, 0.75f, 1f).forEach { ring ->
            val path = Path().apply {
                (0 until n).forEach { i -> point(i, ring).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
                close()
            }
            drawPath(
                path, web,
                style = Stroke(1.dp.toPx(), pathEffect = if (ring < 1f) PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) else null)
            )
        }
        (0 until n).forEach { i -> drawLine(web, centre, point(i, 1f), 1.dp.toPx()) }
        // The shape.
        val shape = Path().apply {
            (0 until n).forEach { i ->
                val p = point(i, ((values[i] ?: 0) / 100f) * grow)
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        drawPath(shape, color.copy(alpha = 0.22f))
        drawPath(shape, color, style = Stroke(2.5.dp.toPx(), join = StrokeJoin.Round))
        (0 until n).forEach { i ->
            if (values[i] != null) drawCircle(color, 4.dp.toPx(), point(i, (values[i]!! / 100f) * grow))
        }
        // The names and figures outside the web.
        (0 until n).forEach { i ->
            val name = measurer.measure(labels[i], labelStyle)
            val figure = measurer.measure(values[i]?.let { "$it%" } ?: "–", valueStyle)
            // Each label sits just outside its corner and leans away from the web, so it never covers a dot.
            val angle = -PI / 2 + 2 * PI * i / n
            val anchor = point(i, 1f + 10.dp.toPx() / radius)
            val blockWidth = maxOf(name.size.width, figure.size.width)
            val blockHeight = name.size.height + figure.size.height
            val centreX = (anchor.x + cos(angle).toFloat() * blockWidth / 2f)
                .coerceIn(blockWidth / 2f, size.width - blockWidth / 2f)
            val top = (anchor.y - blockHeight / 2f + sin(angle).toFloat() * blockHeight / 2f)
                .coerceIn(0f, size.height - blockHeight)
            drawText(name, topLeft = Offset(centreX - name.size.width / 2f, top))
            drawText(figure, topLeft = Offset(centreX - figure.size.width / 2f, top + name.size.height))
        }
    }
}

/**
 * Rounded columns with their names under them, the tallest marked with its figure. With more
 * columns than fit (24 hours), the chart scrolls sideways instead of squeezing them, as
 * Arkhime's long charts do.
 */
@Composable
fun ColumnChart(
    labels: List<String>,
    values: List<Int>,
    color: Color,
    modifier: Modifier = Modifier,
    columnWidth: Dp = 0.dp,
    height: Dp = 150.dp,
    highlight: Int? = values.indices.maxByOrNull { values[it] }?.takeIf { values[it] > 0 },
    /** A sideways-scrolling chart opens at its right end, so the newest days are the ones in sight. */
    startAtEnd: Boolean = false
) {
    val grow = rememberGrow(values)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
    val peakStyle = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = FontWeight.Bold)
    val max = max(1, values.maxOrNull() ?: 0)
    val scrolling = columnWidth > 0.dp
    val canvasModifier = if (scrolling) Modifier.width(columnWidth * values.size).height(height) else Modifier.fillMaxWidth().height(height)
    val scroll = rememberScrollState()
    if (scrolling && startAtEnd) {
        LaunchedEffect(values.size) {
            // The width is only known after the first layout, so wait for it.
            snapshotFlow { scroll.maxValue }.first { it > 0 }.let { scroll.scrollTo(it) }
        }
    }
    Box(modifier.then(if (scrolling) Modifier.horizontalScroll(scroll) else Modifier)) {
        Canvas(canvasModifier) {
            val labelSpace = 20.dp.toPx()
            val peakSpace = 16.dp.toPx()
            val slot = size.width / values.size
            val barWidth = (slot * 0.62f).coerceAtMost(28.dp.toPx())
            val chartHeight = size.height - labelSpace - peakSpace
            values.forEachIndexed { i, value ->
                val x = slot * i + (slot - barWidth) / 2
                val radius = CornerRadius(barWidth / 2.6f)
                drawRoundRect(track, Offset(x, peakSpace), Size(barWidth, chartHeight), radius)
                val h = chartHeight * value / max * grow
                if (h > 0f) {
                    drawRoundRect(
                        if (i == highlight) color else color.copy(alpha = 0.55f),
                        Offset(x, peakSpace + chartHeight - h), Size(barWidth, h), radius
                    )
                }
                val label = measurer.measure(labels[i], labelStyle)
                drawText(label, topLeft = Offset(slot * i + (slot - label.size.width) / 2, size.height - label.size.height))
                if (i == highlight) {
                    val peak = measurer.measure(value.toString(), peakStyle)
                    drawText(peak, topLeft = Offset(slot * i + (slot - peak.size.width) / 2, peakSpace + chartHeight - h - peak.size.height))
                }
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
    valueLabel: ((Int) -> String)? = null
) {
    val grow = rememberGrow(lines.map { it.values })
    val web = MaterialTheme.colorScheme.outlineVariant
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val count = lines.maxOfOrNull { it.values.size } ?: 0
    val max = max(1, lines.maxOfOrNull { it.values.maxOrNull() ?: 0 } ?: 0).let { if (guide != null) max(it, guide) else it }
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val top = if (valueLabel != null) 18.dp.toPx() else 8.dp.toPx()
            val chartHeight = size.height - top
            listOf(0f, 0.5f, 1f).forEach { f ->
                val y = top + chartHeight * (1 - f)
                drawLine(web, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = if (f > 0f) PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) else null)
                if (valueLabel != null && f > 0f) {
                    val name = measurer.measure(valueLabel((max * f).roundToInt()), labelStyle)
                    drawText(name, topLeft = Offset(0f, y - name.size.height - 2.dp.toPx()))
                }
            }
            if (count < 2) return@Canvas
            if (guide != null) {
                val y = top + chartHeight * (1 - guide.toFloat() / max)
                drawLine(guideColor, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            }
            val step = size.width / (count - 1)
            // Drawn up to where the growing animation has reached.
            val reach = (count - 1) * grow
            lines.forEach { line ->
                val points = line.values.mapIndexed { i, v -> Offset(step * i, top + chartHeight * (1 - v.toFloat() / max)) }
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
                else drawCircle(line.color, 4.dp.toPx(), points.last())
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
