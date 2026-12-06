package com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.WrongRed

// region Meter: how far, how much

/** Where the gauge starts and how much of the width it takes, leaving room to spill over. */
private const val GaugeLeft = 0.06f
private const val GaugeSpan = 0.8f

/**
 * A gauge fills to show how far: ほど and くらい stop at a mark, すぎる spills over the end, も
 * (一時間も) runs far past the usual mark, せめて stops at a minimum with more still open, ぎみ fills
 * only a little, かろうじて just reaches the line. ば〜ほど shows two gauges rising together, につれて
 * one rising as the other falls.
 *
 * Beats: 0 the empty gauge, 1–2 it fills (lands at 2), 3–4.5 the sentence.
 */
internal val MeterScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 130.dp,
    caption = { input -> meterCaption(input.param("mode") ?: "extent") }
) { time, input ->
    val mode = input.param("mode") ?: "extent"
    if (mode == "more-more" || mode == "opposite") {
        TwoGauges(time, input, falling = mode == "opposite")
        return@SceneSpec
    }
    val plan = meterPlan(mode)
    val amber = SceneTint.color
    val track = MaterialTheme.colorScheme.outlineVariant
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val stopAt = GaugeLeft + GaugeSpan * minOf(plan.stop, 1.08f)
    Column(
        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 22.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.centerAt(stopAt)) {
            SceneTile(short(input.grammarLabel, 8), SceneTint, filled = true, fontSize = 15, modifier = Modifier.pop(time.eased(1)).pulsing(time.beat(2)))
        }
        Canvas(Modifier.fillMaxWidth().height(36.dp)) {
            val left = size.width * GaugeLeft
            val span = size.width * GaugeSpan
            val y = size.height / 2
            val h = 18.dp.toPx()
            val round = CornerRadius(h / 2)
            val shown = time.eased(0)
            drawRoundRect(track.copy(alpha = shown), Offset(left, y - h / 2), Size(span, h), round, style = Stroke(2.dp.toPx()))
            // The mark the grammar measures against: dashed across the gauge.
            plan.mark?.let { mark ->
                val x = left + span * mark
                drawLine(
                    color = ink.copy(alpha = shown),
                    start = Offset(x, y - h),
                    end = Offset(x, y + h),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                )
            }
            val reach = plan.stop * FastOutSlowInEasing.transform(time.span(1f, 2f))
            if (plan.more && time.now >= 2f) {
                // At least this much, and more is fine: the rest of the way dashed.
                drawRoundRect(
                    color = amber.copy(alpha = 0.6f * time.eased(2)),
                    topLeft = Offset(left, y - h / 2),
                    size = Size(span * minOf(plan.stop + 0.35f, 1f), h),
                    cornerRadius = round,
                    style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                )
            }
            val inside = minOf(reach, 1f)
            if (inside > 0f) drawRoundRect(amber, Offset(left, y - h / 2), Size(span * inside, h), round)
            if (reach > 1f) {
                // Too much: it spills past the end, and drips.
                drawRoundRect(WrongRed, Offset(left + span - h / 2, y - h / 2), Size(span * (reach - 1f) + h / 2, h), round)
                val drip = time.span(2f, 3f)
                if (drip > 0f) for (i in 0..2) {
                    val x = left + span + span * (reach - 1f) * (0.3f + 0.3f * i)
                    drawCircle(WrongRed.copy(alpha = 1f - drip), 3.dp.toPx(), Offset(x, y + h / 2 + drip * (8 + 6 * i).dp.toPx()))
                }
            }
        }
        // The word the grammar measures: 泣きたい (ほど), 飲み (すぎる), 十分 (ぐらい).
        Box(Modifier.fillMaxWidth()) {
            input.sideA()?.let { SceneLabel(it, Modifier.centerAt(stopAt).graphicsLayer { alpha = time.eased(2) }, strong = true) }
        }
    }
}

/** Where the fill stops (1 is full, past 1 spills over), the mark it is measured against, and whether more is open. */
private class MeterPlan(val stop: Float, val mark: Float?, val more: Boolean = false)

private fun meterPlan(mode: String): MeterPlan = when (mode) {
    "too-much" -> MeterPlan(1.14f, 1f)
    "extreme" -> MeterPlan(0.97f, 0.45f)
    "at-least" -> MeterPlan(0.35f, 0.35f, more = true)
    "barely" -> MeterPlan(0.9f, 0.9f)
    "slight" -> MeterPlan(0.2f, null)
    "falls-short" -> MeterPlan(0.55f, 0.85f)
    else -> MeterPlan(0.6f, 0.6f)
}

/** The clause after the grammar's last piece: 面白くなる in 勉強すればするほど面白くなる. */
private fun SceneInput.afterLastMarked(): SceneWord? {
    val last = pieces.indices.lastOrNull { pieces[it].marked } ?: return null
    return clauseAfter(last)?.let { SceneWord(it, null) }
}

@Composable
private fun BoxScope.TwoGauges(time: SceneTime, input: SceneInput, falling: Boolean) {
    val amber = SceneTint.color
    val second = if (falling) StudyTint.Words.color else amber
    val track = MaterialTheme.colorScheme.outlineVariant
    val rise = FastOutSlowInEasing.transform(time.span(1f, 2f))
    Column(
        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 22.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.centerAt(0.62f)) {
            SceneTile(short(input.grammarLabel, 8), SceneTint, filled = true, fontSize = 15, modifier = Modifier.pop(time.eased(1)).pulsing(time.beat(2)))
        }
        GaugeRow(input.sideA(), 0.15f + 0.8f * rise, amber, track, time.eased(0))
        GaugeRow(input.label("b") ?: input.afterLastMarked(), if (falling) 0.95f - 0.75f * rise else 0.15f + 0.8f * rise, second, track, time.eased(0))
    }
}

/** A word and its gauge in one row, filled to [level]. */
@Composable
private fun GaugeRow(word: SceneWord?, level: Float, color: Color, track: Color, shown: Float) {
    Row(
        modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = shown },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.width(96.dp), contentAlignment = Alignment.CenterEnd) {
            if (word != null) SceneLabel(word)
        }
        Canvas(Modifier.weight(1f).height(16.dp)) {
            val h = size.height
            drawRoundRect(track, Offset.Zero, Size(size.width, h), CornerRadius(h / 2), style = Stroke(2.dp.toPx()))
            drawRoundRect(color, Offset.Zero, Size(size.width * level.coerceIn(0f, 1f), h), CornerRadius(h / 2))
        }
    }
}

private fun meterCaption(mode: String): String = when (mode) {
    "more-more" -> "the more this, the more that"
    "opposite" -> "as one goes up, the other goes down"
    "too-much" -> "too much, past the limit"
    "at-least" -> "at least this much"
    "extreme" -> "that much, far more than usual"
    "barely" -> "only just made it"
    "slight" -> "a little, a touch of it"
    "falls-short" -> "not enough, it falls short"
    else -> "to about this point"
}

// endregion

// region Stack: and on top of that

/**
 * Adding one thing to another: the first block sits on the ground, the grammar comes beside it
 * and the second block drops on top (だけでなく, 上に, し). For ばかりか the top block is the big,
 * surprising one.
 *
 * Beats: 0 the first block, 1 the grammar, 2 the second drops on (the landing), 3–4.5 the sentence.
 */
internal val StackScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 140.dp,
    caption = { input -> stackCaption(input.param("kind") ?: "on-top") }
) { time, input ->
    val kind = input.param("kind") ?: "on-top"
    val surprise = kind == "even-more"
    val top = if (surprise) StudyTint.Kanji.color else SceneTint.color
    val ground = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ClauseCard(
                word = input.sideB(),
                color = top,
                modifier = Modifier.appear(time.eased(2), rise = -40f).pulsing(time.beat(2)),
                fontSize = if (surprise) 18 else 15
            )
            ClauseCard(input.sideA(), MaterialTheme.colorScheme.outline, Modifier.pop(time.eased(0)))
            Canvas(Modifier.width(130.dp).height(4.dp)) {
                drawLine(ground, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 3.dp.toPx(), StrokeCap.Round)
            }
        }
        SideColumn(if (surprise) "and even" else "and also", time.eased(1)) {
            SceneTile(short(input.grammarLabel, 7), SceneTint, filled = true, fontSize = 15, modifier = Modifier.pop(time.eased(1)))
        }
    }
}

private fun stackCaption(kind: String): String = when (kind) {
    "not-only" -> "not only this, that too"
    "even-more" -> "and, worse still, even that"
    else -> "this, and on top of it, that"
}

// endregion

// region Pick: one of a set

/** Where the five things of the set sit across the stage. */
private val PickSlots = listOf(0.14f, 0.32f, 0.5f, 0.68f, 0.86f)

/**
 * A set of five things and what the grammar does with them: picks one and fades the rest (だけ;
 * しか crosses them out), picks the edge one to stand for all (さえ, でも), lights them all (誰でも,
 * どの〜も), empties them (誰も), picks two as samples among more (や, たり), swaps between two (か),
 * leaves one out (を除いて), gives each one its share (につき).
 *
 * Beats: 0 the set, 1 the pick, 2 the rest answer to it (the landing), 3–4.5 the sentence.
 */
internal val PickScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 130.dp,
    caption = { input -> pickCaption(input.param("kind") ?: "only", input.grammarLabel) }
) { time, input ->
    val kind = input.param("kind") ?: "only"
    val label = input.grammarLabel
    val strikeOthers = input.variant == "shika" || label.startsWith("しか")
    val at = input.markedIndex
    val before = input.label("a") ?: (if (at >= 0) input.wordBefore(at) else null)?.let { SceneWord(it, null) }
    val after = input.label("b") ?: (if (at >= 0) input.wordAfter(input.markedEnd) else null)?.let { SceneWord(it, null) }
    val tileAt = pickTileAt(kind)
    val amber = SceneTint.color
    val ring = MaterialTheme.colorScheme.outline
    Column(
        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 22.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.centerAt(tileAt)) {
            SceneTile(short(label, 8), SceneTint, filled = true, fontSize = 15, modifier = Modifier.pop(time.eased(1)).pulsing(time.beat(2)))
        }
        Canvas(Modifier.fillMaxWidth().height(46.dp)) {
            val r = 14.dp.toPx()
            val stroke = 2.5.dp.toPx()
            val y = size.height - r - 4.dp.toPx()
            val land = time.eased(2)
            // A bracket round the whole set: all of them.
            if (kind in setOf("every", "complete-list", "even") && land > 0f) {
                val pad = 6.dp.toPx()
                drawRoundRect(
                    color = amber.copy(alpha = land),
                    topLeft = Offset(size.width * PickSlots.first() - r - pad, y - r - pad),
                    size = Size(size.width * (PickSlots.last() - PickSlots.first()) + 2 * (r + pad), 2 * (r + pad)),
                    cornerRadius = CornerRadius(r + pad),
                    style = Stroke(2.dp.toPx())
                )
            }
            PickSlots.forEachIndexed { i, x ->
                val c = Offset(size.width * x, y)
                val shown = time.span(i * 0.15f, 0.4f + i * 0.15f)
                val look = pickLook(kind, i, time, strikeOthers)
                val alpha = shown * look.alpha
                drawCircle(
                    color = ring.copy(alpha = alpha),
                    radius = r,
                    center = c,
                    style = Stroke(stroke, pathEffect = if (look.dashed) PathEffect.dashPathEffect(floatArrayOf(7f, 6f)) else null)
                )
                if (look.lit > 0f) drawCircle(amber.copy(alpha = alpha), r * (0.45f + 0.55f * look.lit) * pulse(if (look.lit >= 1f) time.beat(2) else 0f), c)
                if (look.struck > 0f) {
                    val from = Offset(c.x - r, c.y + r)
                    drawLine(WrongRed, from, from + Offset(2 * r, -2 * r) * look.struck, 3.dp.toPx(), StrokeCap.Round)
                }
                // につき: one share for each.
                if (kind == "per" && land > 0f) drawCircle(amber.copy(alpha = land), 4.dp.toPx(), Offset(c.x, c.y - r - 7.dp.toPx() * land))
            }
        }
        // The example's own words under the things they name.
        Box(Modifier.fillMaxWidth().graphicsLayer { alpha = time.eased(1) }) {
            pickLabels(kind, before, after).forEach { (word, slot) ->
                SceneLabel(SceneWord(short(word.ja, 6), word.en), Modifier.centerAt(slot), strong = true)
            }
        }
    }
}

/** How one thing of the set looks: lit in the grammar colour (0 to 1), how faint, struck out, or only dashed. */
private class ItemLook(val lit: Float, val alpha: Float = 1f, val struck: Float = 0f, val dashed: Boolean = false)

private fun pickLook(kind: String, i: Int, time: SceneTime, strikeOthers: Boolean): ItemLook {
    val pick = time.eased(1)
    val land = time.eased(2)
    // Lighting up one after another across the set, from beat 1 to 2.
    val wave = time.span(1f + i * 0.2f, 1.2f + i * 0.2f)
    val faded = ItemLook(0f, 1f - 0.55f * land)
    return when (kind) {
        "nothing-but", "every", "complete-list", "per" -> ItemLook(wave)
        "even" -> if (i == 4) ItemLook(pick) else ItemLook(0.45f * land)
        "at-least" -> if (i == 0) ItemLook(pick) else ItemLook(0f, 1f - 0.4f * land, dashed = true)
        "any" -> {
            // The choice runs along the set and settles on none in particular: any one will do.
            val runner = (time.span(1f, 2f) * 4.99f).toInt()
            ItemLook(if (time.now in 1f..2f && i == runner) 1f else 0.4f * land)
        }
        "some" -> if (i == 2) ItemLook(pick, dashed = true) else faded
        "none" -> ItemLook(0f, 1f - 0.6f * land, dashed = land > 0.5f)
        "sample-list" -> when (i) {
            0 -> ItemLook(pick)
            2 -> ItemLook(land)
            else -> faded
        }
        "things-like" -> if (i == 1) ItemLook(pick, dashed = true) else faded
        "alternatives" -> when (i) {
            1 -> ItemLook(pick * (1f - 0.5f * land))
            3 -> ItemLook(land)
            else -> faded
        }
        "not-every" -> if (i == 3) ItemLook(wave * (1f - land), dashed = land > 0.5f) else ItemLook(wave)
        "except" -> if (i == 3) ItemLook(0f, 1f - 0.4f * land, struck = land) else ItemLook(wave)
        else -> if (i == 2) ItemLook(pick) else ItemLook(0f, 1f - 0.65f * land, struck = if (strikeOthers) land else 0f)
    }
}

private fun pickTileAt(kind: String): Float = when (kind) {
    "even" -> PickSlots[4]
    "at-least" -> PickSlots[0]
    "things-like" -> PickSlots[1]
    "sample-list" -> PickSlots[1]
    "except" -> PickSlots[3]
    else -> 0.5f
}

/** Which of the example's words go under which thing: コーヒー under the one picked by だけ. */
private fun pickLabels(kind: String, before: SceneWord?, after: SceneWord?): List<Pair<SceneWord, Float>> = when (kind) {
    "only", "nothing-but", "per", "some" -> listOfNotNull(before?.to(0.5f))
    "even" -> listOfNotNull(before?.to(PickSlots[4]))
    "at-least" -> listOfNotNull(before?.to(PickSlots[0]))
    "things-like" -> listOfNotNull(before?.to(PickSlots[1]))
    "except" -> listOfNotNull(before?.to(PickSlots[3]))
    "sample-list" -> listOfNotNull(before?.to(PickSlots[0]), after?.to(PickSlots[2]))
    "alternatives" -> listOfNotNull(before?.to(PickSlots[1]), after?.to(PickSlots[3]))
    else -> emptyList()
}

private fun pickCaption(kind: String, label: String): String = when (kind) {
    "only" -> if (label.startsWith("しか")) "only this, and no more" else "just this one"
    "nothing-but" -> "nothing but this"
    "even" -> "even this one"
    "at-least" -> "at least this much"
    "any" -> "any one will do"
    "some" -> "some one, not sure which"
    "none" -> "not a single one"
    "every" -> "every one of them"
    "sample-list" -> "a few, among others"
    "complete-list" -> "all of these"
    "alternatives" -> "this or that"
    "things-like" -> "something like this"
    "not-every" -> "not always all of them"
    "except" -> "all but this one"
    "per" -> "for each one"
    else -> "picking from the set"
}

// endregion
