package com.arkhins.nihonjo.core.handwriting

import com.arkhins.nihonjo.core.PointF
import com.arkhins.nihonjo.core.svg.SvgCommand
import com.arkhins.nihonjo.core.svg.SvgCommandParser
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * One stroke as [KanjiHandwriting.SamplePoints] points spaced evenly along it, in the 109-unit
 * kanji box (the KanjiVG box the writer and the stroke data use).
 */
class StrokeShape(val xs: FloatArray, val ys: FloatArray) {
    val size: Int get() = xs.size
}

/** A kanji to match drawings against: its strokes in order, and its newspaper rank when known (1 is the most common). */
class HandwritingReference(
    val character: String,
    val strokes: List<StrokeShape>,
    val frequency: Int?
)

/**
 * Finds the kanji a finger drew, offline, from the app's own stroke data.
 *
 * Drawn strokes are compared in order with each candidate's strokes: every stroke is resampled to
 * the same number of points, both drawings are scaled to their own box (so a small or off-centre
 * drawing still matches) and the points, the start-to-end direction and the place in the box are
 * compared. Kanji with the same stroke count come first; one or two strokes more or fewer cost a
 * little, and a stroke written one place early or late is forgiven for a little too.
 */
object KanjiHandwriting {

    const val SamplePoints = 10
    const val DefaultLimit = 12

    /** Kanji with this many strokes more or fewer than drawn are also looked at. */
    const val StrokeCountTolerance = 2

    private const val BoxSize = 109f

    private const val StrokeCountPenalty = 0.12f
    private const val OrderSwapPenalty = 0.15f
    private const val DirectionWeight = 0.5f
    private const val NormalisedWeight = 0.7f
    private const val RawWeight = 0.3f
    private const val RarityWeight = 0.06f
    private const val RarityRankScale = 2500f

    /** A drawing smaller than this part of the box is treated as this big, so a lone dot is not blown up. */
    private const val MinCharacterSide = BoxSize * 0.12f

    /** A stroke shorter than this has no direction worth comparing (a dot or a tap). */
    private const val MinDirectionLength = BoxSize * 0.04f

    /** The stroke counts to load for a drawing of [drawnCount] strokes, the exact count first. */
    fun strokeCountsToLook(drawnCount: Int): List<Int> {
        if (drawnCount <= 0) return emptyList()
        val counts = mutableListOf(drawnCount)
        for (delta in 1..StrokeCountTolerance) {
            counts += drawnCount + delta
            if (drawnCount - delta >= 1) counts += drawnCount - delta
        }
        return counts
    }

    /** The best [limit] kanji for [drawn] among [references], best first. */
    fun rank(
        drawn: List<StrokeShape>,
        references: List<HandwritingReference>,
        limit: Int = DefaultLimit
    ): List<String> {
        if (drawn.isEmpty()) return emptyList()
        return references.asSequence()
            .filter { abs(it.strokes.size - drawn.size) <= StrokeCountTolerance && it.strokes.isNotEmpty() }
            .map { it to cost(drawn, it) }
            .sortedBy { it.second }
            .map { it.first.character }
            .distinct()
            .take(limit)
            .toList()
    }

    /** How far [drawn] is from [reference]: 0 is the same drawing, lower is closer. */
    fun cost(drawn: List<StrokeShape>, reference: HandwritingReference): Float {
        val refStrokes = reference.strokes
        val compared = min(drawn.size, refStrokes.size)
        if (compared == 0) return Float.MAX_VALUE

        val drawnPart = drawn.subList(0, compared)
        val refPart = refStrokes.subList(0, compared)
        val drawnBox = Box.of(drawnPart)
        val refBox = Box.of(refPart)

        var total = 0f
        for (i in 0 until compared) {
            var best = strokeCost(drawnPart[i], drawnBox, refPart[i], refBox)
            // Two neighbouring strokes written the other way round still match, for a little more.
            if (i > 0) {
                best = min(best, strokeCost(drawnPart[i], drawnBox, refPart[i - 1], refBox) + OrderSwapPenalty)
            }
            if (i < compared - 1) {
                best = min(best, strokeCost(drawnPart[i], drawnBox, refPart[i + 1], refBox) + OrderSwapPenalty)
            }
            total += best
        }

        val countDifference = abs(drawn.size - refStrokes.size)
        val rarity = reference.frequency?.let { (it / RarityRankScale).coerceIn(0f, 1f) } ?: 1f
        return total / compared + StrokeCountPenalty * countDifference + RarityWeight * rarity
    }

    private fun strokeCost(drawn: StrokeShape, drawnBox: Box, ref: StrokeShape, refBox: Box): Float {
        val points = min(drawn.size, ref.size)
        if (points == 0) return 1f

        var normalised = 0f
        var raw = 0f
        for (p in 0 until points) {
            normalised += distance(
                drawnBox.normX(drawn.xs[p]), drawnBox.normY(drawn.ys[p]),
                refBox.normX(ref.xs[p]), refBox.normY(ref.ys[p])
            )
            raw += distance(
                drawn.xs[p] / BoxSize, drawn.ys[p] / BoxSize,
                ref.xs[p] / BoxSize, ref.ys[p] / BoxSize
            )
        }
        val position = NormalisedWeight * normalised / points + RawWeight * raw / points
        return position + DirectionWeight * directionDifference(drawn, ref)
    }

    /** 0 when both strokes go the same way from start to end, 1 when they go opposite ways. */
    private fun directionDifference(a: StrokeShape, b: StrokeShape): Float {
        val adx = a.xs.last() - a.xs.first()
        val ady = a.ys.last() - a.ys.first()
        val bdx = b.xs.last() - b.xs.first()
        val bdy = b.ys.last() - b.ys.first()
        val aLength = sqrt(adx * adx + ady * ady)
        val bLength = sqrt(bdx * bdx + bdy * bdy)
        // A dot has no direction to compare; it neither helps nor hurts much.
        if (aLength < MinDirectionLength || bLength < MinDirectionLength) return 0.25f
        var angle = abs(atan2(ady, adx) - atan2(bdy, bdx))
        if (angle > PI) angle = (2 * PI - angle).toFloat()
        return (angle / PI).toFloat()
    }

    private fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x1 - x2
        val dy = y1 - y2
        return sqrt(dx * dx + dy * dy)
    }

    /** The drawing's box: points are moved to its centre and scaled by its longer side, so it fills -0.5..0.5. */
    private class Box(val centerX: Float, val centerY: Float, val side: Float) {

        fun normX(x: Float) = (x - centerX) / side
        fun normY(y: Float) = (y - centerY) / side

        companion object {
            fun of(strokes: List<StrokeShape>): Box {
                var minX = Float.MAX_VALUE
                var minY = Float.MAX_VALUE
                var maxX = -Float.MAX_VALUE
                var maxY = -Float.MAX_VALUE
                strokes.forEach { stroke ->
                    for (i in 0 until stroke.size) {
                        minX = min(minX, stroke.xs[i]); maxX = max(maxX, stroke.xs[i])
                        minY = min(minY, stroke.ys[i]); maxY = max(maxY, stroke.ys[i])
                    }
                }
                if (minX > maxX) return Box(BoxSize / 2, BoxSize / 2, BoxSize)
                val side = max(max(maxX - minX, maxY - minY), MinCharacterSide)
                return Box((minX + maxX) / 2, (minY + maxY) / 2, side)
            }
        }
    }

    // region Strokes from points and from the stroke data

    /** [points] (in the 109 box) resampled evenly along their length; null when there are none. */
    fun shapeOf(points: List<PointF>, count: Int = SamplePoints): StrokeShape? {
        if (points.isEmpty()) return null
        val lengths = FloatArray(points.size)
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            lengths[i] = lengths[i - 1] + distance(a.x, a.y, b.x, b.y)
        }
        val total = lengths.last()
        val xs = FloatArray(count)
        val ys = FloatArray(count)
        if (total <= 0f || points.size == 1) {
            xs.fill(points[0].x)
            ys.fill(points[0].y)
            return StrokeShape(xs, ys)
        }
        var segment = 1
        for (i in 0 until count) {
            val target = total * i / (count - 1)
            while (segment < points.size - 1 && lengths[segment] < target) segment++
            val start = lengths[segment - 1]
            val span = lengths[segment] - start
            val t = if (span > 0f) ((target - start) / span).coerceIn(0f, 1f) else 0f
            val a = points[segment - 1]
            val b = points[segment]
            xs[i] = a.x + (b.x - a.x) * t
            ys[i] = a.y + (b.y - a.y) * t
        }
        return StrokeShape(xs, ys)
    }

    /** A stroke of the stroke data (an SVG path of M, C and S, KanjiVG style) as a shape; null if it can't be read. */
    fun shapeOfSvg(path: String, count: Int = SamplePoints): StrokeShape? {
        val commands = runCatching { SvgCommandParser.parse(path) }.getOrNull() ?: return null
        return shapeOf(polylineOf(commands), count)
    }

    /** The path's curves as short straight pieces. */
    fun polylineOf(commands: List<SvgCommand>, piecesPerCurve: Int = 8): List<PointF> {
        val points = mutableListOf<PointF>()
        var x = 0f
        var y = 0f
        // The second control point of the last curve, for an S curve that follows it.
        var lastControlX: Float? = null
        var lastControlY: Float? = null

        commands.forEach { command ->
            when (command) {
                is SvgCommand.MoveTo -> {
                    if (command.isAbsoluteCoordinates) {
                        x = command.point.x; y = command.point.y
                    } else {
                        x += command.point.x; y += command.point.y
                    }
                    points += PointF(x, y)
                    lastControlX = null; lastControlY = null
                }

                is SvgCommand.CubicBezierCurve -> {
                    val ox = if (command.isAbsoluteCoordinates) 0f else x
                    val oy = if (command.isAbsoluteCoordinates) 0f else y
                    val c1x = ox + command.point1.x
                    val c1y = oy + command.point1.y
                    val c2x = ox + command.point2.x
                    val c2y = oy + command.point2.y
                    val ex = ox + command.point3.x
                    val ey = oy + command.point3.y
                    addCubic(points, x, y, c1x, c1y, c2x, c2y, ex, ey, piecesPerCurve)
                    x = ex; y = ey
                    lastControlX = c2x; lastControlY = c2y
                }

                // The parser reads an S (smooth cubic) into this: its control point, then its end.
                is SvgCommand.QuadraticBezierCurve -> {
                    val ox = if (command.isAbsoluteCoordinates) 0f else x
                    val oy = if (command.isAbsoluteCoordinates) 0f else y
                    val c1x = lastControlX?.let { 2 * x - it } ?: x
                    val c1y = lastControlY?.let { 2 * y - it } ?: y
                    val c2x = ox + command.point1.x
                    val c2y = oy + command.point1.y
                    val ex = ox + command.point2.x
                    val ey = oy + command.point2.y
                    addCubic(points, x, y, c1x, c1y, c2x, c2y, ex, ey, piecesPerCurve)
                    x = ex; y = ey
                    lastControlX = c2x; lastControlY = c2y
                }
            }
        }
        return points
    }

    private fun addCubic(
        points: MutableList<PointF>,
        x0: Float, y0: Float,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
        pieces: Int
    ) {
        if (points.isEmpty()) points += PointF(x0, y0)
        for (i in 1..pieces) {
            val t = i.toFloat() / pieces
            val u = 1 - t
            val a = u * u * u
            val b = 3 * u * u * t
            val c = 3 * u * t * t
            val d = t * t * t
            points += PointF(
                a * x0 + b * x1 + c * x2 + d * x3,
                a * y0 + b * y1 + c * y2 + d * y3
            )
        }
    }

    // endregion

}
