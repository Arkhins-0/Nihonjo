package com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.WrongRed

// region Distance: こ, そ, あ, ど

/** The four words of each こそあど series. */
private val DistanceSeries = mapOf(
    "kore" to listOf("これ", "それ", "あれ", "どれ"),
    "kono" to listOf("この", "その", "あの", "どの"),
    "koko" to listOf("ここ", "そこ", "あそこ", "どこ"),
    "kochira" to listOf("こちら", "そちら", "あちら", "どちら"),
    "konna" to listOf("こんな", "そんな", "あんな", "どんな"),
    "kou" to listOf("こう", "そう", "ああ", "どう")
)

/**
 * The speaker and the listener with a thing near each and one far from both: こ near me, そ near
 * you, あ over there, ど the question. The ones the example uses light up.
 *
 * Beats: 0 the two people, 1 the four words, 2 the example's ones light, 3–4.5 the sentence.
 */
internal val DistanceScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 170.dp
) { time, input ->
    val series = DistanceSeries[input.param("series")] ?: DistanceSeries.getValue("kore")
    val runs = input.markedRuns
    val lit = series.indices.filter { i -> runs.any { it == series[i] || it.startsWith(series[i]) } }.toSet()
    val captions = listOf(
        "near me",
        "near you",
        "over there",
        when (input.param("series")) {
            "koko" -> "where?"
            "konna" -> "what kind?"
            "kou" -> "how?"
            else -> "which?"
        }
    )
    val me = SceneTint.color
    val you = StudyTint.Words.color
    val faint = MaterialTheme.colorScheme.outline
    Row(
        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 22.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        series.forEachIndexed { index, word ->
            val shown = time.span(1f + index * 0.2f, 1.6f + index * 0.2f)
            val on = index in lit
            val dim = if (lit.isNotEmpty() && !on) 1f - 0.55f * time.eased(2) else 1f
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.graphicsLayer { alpha = dim }
            ) {
                // Who or where the word is near.
                Canvas(Modifier.size(width = 56.dp, height = 40.dp).graphicsLayer { alpha = time.eased(0) }) {
                    val feet = Offset(size.width / 2, size.height)
                    when (index) {
                        0 -> person(feet, size.height, me)
                        1 -> person(feet, size.height, you)
                        2 -> {
                            // Far from both: small and away, on a far hill.
                            drawCircle(faint, size.height * 0.16f, Offset(size.width * 0.7f, size.height * 0.3f))
                            drawLine(faint, Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx(), StrokeCap.Round)
                        }
                        else -> drawCircle(faint.copy(alpha = 0.5f), size.height * 0.32f, Offset(size.width / 2, size.height * 0.6f), style = Stroke(2.dp.toPx()))
                    }
                }
                SceneTile(
                    text = word,
                    tint = SceneTint,
                    filled = on && time.now >= 2f,
                    fontSize = if (word.length > 3) 15 else 17,
                    modifier = Modifier.pop(shown).pulsing(if (on) time.beat(2) else 0f)
                )
                SceneCaption(captions[index], Modifier.graphicsLayer { alpha = shown })
                // What the example points at: これ = かばん.
                val thing = input.label("a")
                if (thing != null && index == lit.minOrNull()) {
                    SceneLabel(thing, Modifier.graphicsLayer { alpha = time.eased(2) }, strong = true)
                } else if (thing != null) {
                    Box(Modifier.height(34.dp))
                }
            }
        }
    }
}

// endregion

// region Compare: bars side by side

/**
 * Bars that compare: A taller than B (より), one of two picked (のほうが), the tallest of a set
 * (いちばん), A short of B's mark (ほど〜ない), or the two even (同じ).
 *
 * Beats: 0 the names, 1 the bars rise together, 2 the winner rises on (the landing), 3–4.5 the sentence.
 */
internal val CompareScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 165.dp,
    caption = { input ->
        when (input.param("mode")) {
            "not-as" -> "not as much as the other"
            "most" -> "the most of them all"
            "which" -> "which one? this one"
            "equal" -> "the same"
            else -> "more than the other"
        }
    }
) { time, input ->
    val label = input.grammarLabel
    val at = input.markedIndex
    val mode = input.param("mode") ?: "more-than"
    // The names come from the example where they can: A は B より.
    val b = if (at >= 0) input.wordBefore(at) else null
    val a = if (at >= 0) input.firstWordBefore(at) else null
    val pair = input.pieces.indices.filter { clean(input.pieces[it].text) == "と" }.mapNotNull { input.wordBefore(it) }
    val la = input.label("a")
    val lb = input.label("b")
    val nameA = la?.ja ?: (if (mode == "which") pair.getOrNull(0) else a) ?: "A"
    val nameB = lb?.ja ?: (if (mode == "which") pair.getOrNull(1) else b) ?: "B"
    val bars: List<Bar> = when (mode) {
        "not-as" -> listOf(Bar(nameA, 0.62f, false, en = la?.en), Bar(nameB, 1f, false, tile = label, mark = true, en = lb?.en))
        "most" -> listOf(Bar("", 0.45f, false), Bar("", 0.68f, false), Bar(la?.ja ?: "", 1f, true, tile = label, en = la?.en), Bar("", 0.55f, false))
        "which" -> listOf(Bar(nameA, 0.62f, false, en = la?.en), Bar(nameB, 1f, true, tile = label, en = lb?.en))
        "equal" -> listOf(Bar(nameA, 0.8f, false, en = la?.en), Bar(nameB, 0.8f, false, tile = label, en = lb?.en))
        else -> listOf(Bar(nameA, 1f, true, en = la?.en), Bar(nameB, 0.62f, false, tile = label, en = lb?.en))
    }
    val common = bars.minOf { it.height }
    Row(
        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom
    ) {
        bars.forEach { bar ->
            // Everyone rises to the shortest together, then the taller ones go on.
            val rise = common * time.eased(1) + (bar.height - common) * time.eased(2)
            BarColumn(
                bar = bar,
                rise = rise,
                tileShown = time.eased(if (bar.mark) 1 else 2),
                markAt = if (mode == "not-as") bars.maxOf { it.height } else null,
                nameShown = time.eased(0),
                pulse = if (bar.win) time.beat(2) else 0f
            )
        }
    }
}

private class Bar(
    val name: String,
    val height: Float,
    val win: Boolean,
    val tile: String? = null,
    val mark: Boolean = false,
    val en: String? = null
)

private val BarMax: Dp = 72.dp

@Composable
private fun BarColumn(bar: Bar, rise: Float, tileShown: Float, markAt: Float?, nameShown: Float, pulse: Float) {
    val color = if (bar.win) SceneTint.color else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.height(30.dp), contentAlignment = Alignment.BottomCenter) {
            if (bar.tile != null) SceneTile(bar.tile, SceneTint, filled = true, fontSize = 14, modifier = Modifier.pop(tileShown))
        }
        Box(Modifier.width(48.dp).height(BarMax), contentAlignment = Alignment.BottomCenter) {
            Box(
                Modifier.width(40.dp).height(BarMax * rise.coerceIn(0f, 1f))
                    .pulsing(pulse)
                    .background(color, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
            )
            // ほど: the mark the other bar doesn't reach.
            if (markAt != null && !bar.mark) {
                Canvas(Modifier.width(48.dp).height(BarMax)) {
                    val y = size.height * (1f - markAt)
                    var x = 0f
                    while (x < size.width) {
                        drawLine(SceneTintLight, Offset(x, y), Offset(minOf(x + 5.dp.toPx(), size.width), y), 2.dp.toPx())
                        x += 9.dp.toPx()
                    }
                }
            }
        }
        SceneLabel(
            word = SceneWord(bar.name.ifEmpty { " " }, bar.en),
            modifier = Modifier.graphicsLayer { alpha = nameShown },
            strong = bar.win
        )
    }
}

private val SceneTintLight = StudyTint.Grammar.light

// endregion

// region Rule: may, must, must not

/**
 * A sign for the rule: a tick for may, a crossed circle for must not, an exclamation for must,
 * the exclamation struck out for need not, a nudging arrow for should and better, a cross for
 * please don't. The grammar sits beside it with what it means.
 *
 * Beats: 0 the sign's ring, 1 its mark draws, 2 the grammar lands, 3–4.5 the sentence.
 */
internal val RuleScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 120.dp,
    caption = { input -> ruleCaption(input.param("kind") ?: "may") }
) { time, input ->
    val kind = input.param("kind") ?: "may"
    val green = StudyTint.Sentences.color
    val amber = SceneTint.color
    val color = when (kind) {
        "may", "need-not", "no-need" -> green
        "must-not", "cannot-socially", "should-not" -> WrongRed
        else -> amber
    }
    Row(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Canvas(Modifier.size(84.dp).pulsing(time.beat(2))) {
            val stroke = 6.dp.toPx()
            val r = size.minDimension / 2 - stroke
            val c = center
            drawCircle(color.copy(alpha = 0.12f * time.eased(0)), r)
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * time.eased(0),
                useCenter = false,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2, r * 2),
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            val t = time.eased(1)
            val mark = Path()
            when (kind) {
                "may" -> {
                    mark.moveTo(c.x - r * 0.45f, c.y + r * 0.02f)
                    mark.lineTo(c.x - r * 0.1f, c.y + r * 0.38f)
                    mark.lineTo(c.x + r * 0.5f, c.y - r * 0.35f)
                }
                "must-not", "cannot-socially" -> {
                    mark.moveTo(c.x - r * 0.7f, c.y + r * 0.7f)
                    mark.lineTo(c.x + r * 0.7f, c.y - r * 0.7f)
                }
                "should-not" -> {
                    mark.moveTo(c.x - r * 0.4f, c.y - r * 0.4f)
                    mark.lineTo(c.x + r * 0.4f, c.y + r * 0.4f)
                    mark.moveTo(c.x + r * 0.4f, c.y - r * 0.4f)
                    mark.lineTo(c.x - r * 0.4f, c.y + r * 0.4f)
                }
                "should", "better", "instruction" -> {
                    // A nudge: an arc bending toward the right way.
                    mark.moveTo(c.x - r * 0.5f, c.y + r * 0.35f)
                    mark.quadraticTo(c.x - r * 0.3f, c.y - r * 0.45f, c.x + r * 0.45f, c.y - r * 0.2f)
                }
                else -> {
                    // must / need not: an exclamation mark.
                    mark.moveTo(c.x, c.y - r * 0.55f)
                    mark.lineTo(c.x, c.y + r * 0.15f)
                }
            }
            drawPartOf(mark, t, color, stroke)
            when (kind) {
                "must", "need-not", "no-need" -> if (t > 0.6f) drawCircle(color, stroke * 0.7f, Offset(c.x, c.y + r * 0.45f))
                "should", "better", "instruction" -> if (t >= 1f) arrowHead(Offset(c.x + r * 0.45f, c.y - r * 0.2f), 0.2f, color, stroke)
            }
            // Need not: the must is struck through.
            if (kind == "need-not" || kind == "no-need") {
                val strike = Path().apply {
                    moveTo(c.x - r * 0.6f, c.y - r * 0.6f)
                    lineTo(c.x + r * 0.6f, c.y + r * 0.6f)
                }
                drawPartOf(strike, time.eased(2), green, stroke * 0.8f)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.Start) {
            // What the rule is about: 写真を撮る / take photos.
            input.label("a")?.let { SceneLabel(it, Modifier.graphicsLayer { alpha = time.eased(0) }) }
            SceneTile(short(input.grammarLabel, 8), SceneTint, filled = true, fontSize = 18, modifier = Modifier.pop(time.eased(1)))
        }
    }
}

private fun ruleCaption(kind: String): String = when (kind) {
    "may" -> "it's allowed"
    "must" -> "you have to"
    "must-not", "cannot-socially" -> "it's not allowed"
    "need-not", "no-need" -> "no need to"
    "should-not" -> "please don't"
    "better" -> "the better thing to do"
    "instruction" -> "someone said to"
    else -> "it would be good to"
}

// endregion

// region Certainty: a dial from no way to sure

/**
 * How sure the speaker is, on a dial from 0 (no way) to 100 (sure): the needle sweeps to the
 * point's value, with where the guess comes from written under it.
 *
 * Beats: 0 the dial, 1–2 the needle sweeps (lands at 2), 3–4.5 the sentence.
 */
internal val CertaintyScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 120.dp,
    caption = { input ->
        when (input.param("source")) {
            "logic" -> "sure, by reasoning"
            "sure" -> "certain"
            "impossible" -> "no way"
            else -> "a guess"
        }
    }
) { time, input ->
    val value = (input.scene?.intParam("value") ?: 70).coerceIn(0, 100) / 100f
    val color = SceneTint.color
    val track = MaterialTheme.colorScheme.outlineVariant
    val ink = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(width = 130.dp, height = 72.dp).graphicsLayer { alpha = time.eased(0) }) {
                val stroke = 10.dp.toPx()
                val r = size.width / 2 - stroke
                val c = Offset(size.width / 2, size.height - 4.dp.toPx())
                val box = Size(r * 2, r * 2)
                val corner = Offset(c.x - r, c.y - r)
                drawArc(track, 180f, 180f, false, corner, box, style = Stroke(stroke, cap = StrokeCap.Round))
                val now = value * time.span(1f, 2f).let { easeOut(it) }
                drawArc(color, 180f, 180f * now, false, corner, box, style = Stroke(stroke, cap = StrokeCap.Round))
                // The needle.
                val angle = PI.toFloat() * (1f + now)
                val tip = Offset(c.x + (r - stroke) * cos(angle), c.y + (r - stroke) * sin(angle))
                drawLine(ink, c, tip, 3.dp.toPx(), StrokeCap.Round)
                drawCircle(ink, 5.dp.toPx(), c)
            }
            Text(
                text = "${(value * 100 * time.span(1f, 2f).let { easeOut(it) }).toInt()}%",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            input.label("a")?.let { SceneLabel(it, Modifier.graphicsLayer { alpha = time.eased(0) }) }
            SceneTile(short(input.grammarLabel, 8), SceneTint, filled = true, fontSize = 18, modifier = Modifier.pop(time.eased(1)).pulsing(time.beat(2)))
        }
    }
}

private fun easeOut(t: Float): Float = FastOutSlowInEasing.transform(t)

// endregion

// region Question: a card that turns over

/**
 * A question: with a question word, a ? card turns over to show it (何, いつ, どう); else the
 * sentence's end takes the question ending with a rising arrow, a soft wondering for かな, and
 * yes / no for かどうか.
 *
 * Beats: 0 the card or the sentence's end, 1 the turn or the ending drops in, 2 the landing,
 * 3–4.5 the sentence.
 */
internal val QuestionScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 120.dp,
    caption = { input -> if (input.param("word") != null) null else questionCaption(input.grammarLabel) }
) { time, input ->
    val word = input.param("word")
    val color = SceneTint.color
    if (word != null) {
        Row(
            modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // What's asked about, then the question word: 誕生日 / birthday … いつ?
            input.label("a")?.let { SceneLabel(it, Modifier.graphicsLayer { alpha = time.eased(0) }) }
            // The card turns: it narrows to an edge at half way and opens on the other side.
            val turn = time.eased(1)
            val face = abs(cos(PI.toFloat() * turn))
            val shape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier.size(width = 104.dp, height = 84.dp)
                    .pop(time.eased(0))
                    .pulsing(time.beat(2))
                    .graphicsLayer { scaleX *= face.coerceAtLeast(0.02f) }
                    .background(if (turn < 0.5f) SceneTint.soft else color, shape)
                    .border(2.dp, color, shape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (turn < 0.5f) "?" else word,
                    fontSize = if (turn < 0.5f) 40.sp else if (word.length > 3) 20.sp else 28.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    color = if (turn < 0.5f) color else Color.White
                )
            }
        }
        return@SceneSpec
    }
    val label = input.grammarLabel
    val at = input.markedIndex
    val about = input.label("a")
    val before = about?.ja ?: (if (at >= 0) input.wordBefore(at) else null)?.takeIf { it.length <= 5 } ?: "……"
    val kind = when {
        label.contains("どうか") -> "yes-no"
        label.endsWith("かな") -> "wonder"
        else -> "ask"
    }
    Column(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SceneTile(before, SceneTint, filled = false, fontSize = 18, modifier = Modifier.pop(time.eased(0)))
            SceneTile(
                text = short(label, 8),
                tint = SceneTint,
                filled = true,
                fontSize = 18,
                modifier = Modifier.appear(time.eased(1), rise = -24f).pulsing(time.beat(2))
            )
            Canvas(Modifier.size(width = 40.dp, height = 44.dp)) {
                val t = time.eased(2)
                when (kind) {
                    "ask" -> {
                        // The voice rising at the end.
                        val rise = Path().apply {
                            moveTo(2.dp.toPx(), size.height - 6.dp.toPx())
                            quadraticTo(size.width * 0.6f, size.height - 6.dp.toPx(), size.width - 4.dp.toPx(), 6.dp.toPx())
                        }
                        drawPartOf(rise, t, color, 3.dp.toPx())
                        if (t >= 1f) arrowHead(Offset(size.width - 4.dp.toPx(), 6.dp.toPx()), -1.2f, color, 3.dp.toPx())
                    }
                    "wonder" -> for (i in 0..2) {
                        // A small thought cloud: three dots rising.
                        val shown = ((t * 3) - i).coerceIn(0f, 1f)
                        drawCircle(color.copy(alpha = shown), (3 + i * 2).dp.toPx(), Offset(6.dp.toPx() + i * 12.dp.toPx(), size.height - 6.dp.toPx() - i * 14.dp.toPx()))
                    }
                }
            }
        }
        if (kind == "yes-no") {
            // Whether: yes or no, the two weighed in turn.
            val swing = sin(PI.toFloat() * 2f * time.span(2f, 3f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SceneTile("○", StudyTint.Sentences, filled = swing > 0, fontSize = 16, modifier = Modifier.pop(time.eased(2)))
                SceneTile("×", StudyTint.Kanji, filled = swing < 0, fontSize = 16, modifier = Modifier.pop(time.eased(2)))
            }
        } else if (about?.en != null) {
            SceneCaption(about.en, Modifier.graphicsLayer { alpha = time.eased(0) })
        }
    }
}

// endregion

private fun questionCaption(label: String): String = when {
    label.endsWith("ませんか") -> "inviting: shall we?"
    label.endsWith("ましょうか") -> "offering: shall I?"
    label.endsWith("かな") -> "wondering to yourself"
    label.contains("どうか") -> "whether or not"
    else -> "asking"
}
