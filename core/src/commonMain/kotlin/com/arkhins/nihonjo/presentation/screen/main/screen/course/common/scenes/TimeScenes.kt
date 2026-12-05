package com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * When things happen: a time line left to right with blocks for the events. The grammar's block is
 * amber, others are grey; "now" is a tick on the line, a deadline a flag; the grammar's tile rides
 * over the moment it names.
 *
 * Beats: 0 the line (and now), 1 the first event, 2 the second (the landing), 3–4.5 the sentence.
 */
internal val TimelineScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 150.dp,
    caption = { timelinePlan(it.param("relation") ?: "sequence").caption }
) { time, input ->
    val plan = timelinePlan(input.param("relation") ?: "sequence")
    val amber = SceneTint.color
    val grey = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    val line = MaterialTheme.colorScheme.outlineVariant
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 26.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.centerAt(plan.tileAt)) {
            SceneTile(
                text = short(input.grammarLabel, 8),
                tint = SceneTint,
                filled = true,
                fontSize = 15,
                modifier = Modifier.pop(time.eased(plan.grammarBeat)).pulsing(time.beat(2))
            )
        }
        Canvas(Modifier.fillMaxWidth().height(52.dp)) {
            val axis = size.height - 8.dp.toPx()
            val lane = 16.dp.toPx()
            val gap = 4.dp.toPx()
            val reach = time.eased(0)
            // The time line, drawn in from the left, with an arrow head for the future.
            drawLine(line, Offset(0f, axis), Offset(size.width * reach, axis), 3.dp.toPx(), StrokeCap.Round)
            if (reach >= 1f) arrowHead(Offset(size.width, axis), 0f, line, 3.dp.toPx())
            plan.now?.let { now ->
                val x = size.width * now
                drawLine(ink.copy(alpha = reach), Offset(x, axis - 30.dp.toPx()), Offset(x, axis + 6.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
            }
            plan.flag?.let { at ->
                val x = size.width * at
                val top = axis - 34.dp.toPx()
                drawLine(ink.copy(alpha = reach), Offset(x, top), Offset(x, axis), 2.dp.toPx())
                val pennant = Path().apply {
                    moveTo(x, top)
                    lineTo(x + 14.dp.toPx(), top + 6.dp.toPx())
                    lineTo(x, top + 12.dp.toPx())
                    close()
                }
                drawPath(pennant, amber.copy(alpha = reach))
            }
            plan.spans.forEach { span ->
                val grow = time.eased(span.beat)
                if (grow <= 0f) return@forEach
                val left = size.width * span.from
                val width = size.width * (span.to - span.from) * grow
                val top = axis - gap - lane * (span.lane + 1) - gap * span.lane
                val color = if (span.grammar) amber else grey
                if (span.dashed) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, top),
                        size = Size(width, lane),
                        cornerRadius = CornerRadius(lane / 2, lane / 2),
                        style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                    )
                } else {
                    drawRoundRect(color, Offset(left, top), Size(width, lane), CornerRadius(lane / 2, lane / 2))
                }
            }
        }
        // The example's own events under their blocks: 手を洗う / wash hands, then 食べる / eat.
        Box(Modifier.fillMaxWidth().graphicsLayer { alpha = time.eased(1) }) {
            input.label("a")?.let { SceneLabel(it, Modifier.centerAt(plan.aAt), strong = true) }
            input.label("b")?.let { SceneLabel(it, Modifier.centerAt(plan.bAt).graphicsLayer { alpha = time.eased(2) }) }
            plan.now?.let { now ->
                if (input.label("a") == null || abs(now - plan.aAt) > 0.25f) {
                    SceneCaption("now", Modifier.centerAt(now))
                }
            }
        }
    }
}

/** An event on the time line: from and to as fractions of its width, on lane 0 (on the line) or 1. */
private class Span(
    val from: Float,
    val to: Float,
    val lane: Int = 0,
    val beat: Int = 1,
    val grammar: Boolean = false,
    val dashed: Boolean = false
)

private class TimelinePlan(
    val spans: List<Span>,
    val tileAt: Float,
    val caption: String,
    val now: Float? = null,
    val flag: Float? = null,
    val grammarBeat: Int = 1
) {
    /** Where the grammar's event is labelled: under its block (the upper lane's middle for two lanes). */
    val aAt: Float = spans.firstOrNull { it.grammar }?.let { if (twoLanes) 0.27f else (it.from + it.to) / 2 } ?: tileAt
    /** Where the other event is labelled. */
    val bAt: Float = spans.firstOrNull { !it.grammar }?.let { if (twoLanes) 0.73f else (it.from + it.to) / 2 } ?: 0.75f
    private val twoLanes: Boolean get() = spans.any { it.lane > 0 }
}

private fun timelinePlan(relation: String): TimelinePlan = when (relation) {
    "past" -> TimelinePlan(listOf(Span(0.1f, 0.42f, grammar = true)), tileAt = 0.26f, caption = "before now", now = 0.75f)
    "future" -> TimelinePlan(listOf(Span(0.6f, 0.9f, grammar = true)), tileAt = 0.75f, caption = "after now", now = 0.35f)
    "sequence" -> TimelinePlan(
        listOf(Span(0.05f, 0.4f, grammar = true), Span(0.56f, 0.92f, beat = 2)),
        tileAt = 0.48f, caption = "first this, then that"
    )
    "after" -> TimelinePlan(
        listOf(Span(0.05f, 0.4f, grammar = true), Span(0.56f, 0.92f, beat = 2)),
        tileAt = 0.48f, caption = "once this is done, that"
    )
    "before" -> TimelinePlan(
        listOf(Span(0.05f, 0.4f), Span(0.56f, 0.92f, beat = 2, grammar = true)),
        tileAt = 0.48f, caption = "that comes first", grammarBeat = 2
    )
    "while" -> TimelinePlan(
        listOf(Span(0.12f, 0.88f, lane = 1, grammar = true), Span(0.12f, 0.88f, beat = 2)),
        tileAt = 0.5f, caption = "at the same time"
    )
    "during" -> TimelinePlan(
        listOf(Span(0.05f, 0.95f, lane = 1, grammar = true), Span(0.3f, 0.7f, beat = 2)),
        tileAt = 0.5f, caption = "all through that time"
    )
    "moment" -> TimelinePlan(
        listOf(Span(0.05f, 0.95f, lane = 1, grammar = true), Span(0.42f, 0.56f, beat = 2)),
        tileAt = 0.5f, caption = "at some point within it"
    )
    "still" -> TimelinePlan(
        listOf(Span(0.05f, 0.95f, lane = 1, grammar = true), Span(0.45f, 0.8f, beat = 2)),
        tileAt = 0.3f, caption = "left as it was"
    )
    "in-the-middle" -> TimelinePlan(
        listOf(Span(0.15f, 0.6f, grammar = true), Span(0.6f, 0.92f, beat = 2, grammar = true, dashed = true)),
        tileAt = 0.4f, caption = "going on now", now = 0.6f
    )
    "not-yet" -> TimelinePlan(
        listOf(Span(0.62f, 0.9f, grammar = true, dashed = true)),
        tileAt = 0.76f, caption = "hasn't happened yet", now = 0.5f
    )
    "already" -> TimelinePlan(listOf(Span(0.12f, 0.4f, grammar = true)), tileAt = 0.26f, caption = "done already", now = 0.6f)
    "just-did" -> TimelinePlan(listOf(Span(0.32f, 0.58f, grammar = true)), tileAt = 0.45f, caption = "only just now", now = 0.62f)
    "about-to" -> TimelinePlan(
        listOf(Span(0.64f, 0.9f, grammar = true, dashed = true)),
        tileAt = 0.77f, caption = "just about to", now = 0.6f
    )
    "by" -> TimelinePlan(listOf(Span(0.2f, 0.5f, grammar = true)), tileAt = 0.72f, caption = "some time before the deadline", flag = 0.72f)
    "until" -> TimelinePlan(listOf(Span(0.06f, 0.72f, grammar = true)), tileAt = 0.72f, caption = "all the way up to then", flag = 0.72f)
    "since" -> TimelinePlan(listOf(Span(0.3f, 0.8f, grammar = true)), tileAt = 0.3f, caption = "from then until now", flag = 0.3f, now = 0.8f)
    "habit", "sometimes" -> TimelinePlan(
        listOf(Span(0.08f, 0.2f, grammar = true), Span(0.44f, 0.56f, grammar = true, beat = 2), Span(0.8f, 0.92f, grammar = true, beat = 2)),
        tileAt = 0.5f, caption = "now and then"
    )
    "every-time" -> TimelinePlan(
        listOf(
            Span(0.06f, 0.16f, lane = 1, grammar = true), Span(0.18f, 0.28f, beat = 2),
            Span(0.4f, 0.5f, lane = 1, grammar = true), Span(0.52f, 0.62f, beat = 2),
            Span(0.74f, 0.84f, lane = 1, grammar = true), Span(0.86f, 0.96f, beat = 2)
        ),
        tileAt = 0.45f, caption = "each time, every time"
    )
    "experience" -> TimelinePlan(listOf(Span(0.16f, 0.3f, grammar = true)), tileAt = 0.23f, caption = "once, some time before now", now = 0.8f)
    else -> TimelinePlan(
        listOf(Span(0.05f, 0.4f, grammar = true), Span(0.56f, 0.92f, beat = 2)),
        tileAt = 0.48f, caption = "one after the other"
    )
}
