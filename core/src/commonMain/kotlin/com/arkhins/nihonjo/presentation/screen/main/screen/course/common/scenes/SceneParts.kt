package com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint

// region Words from the example

/** The first piece the grammar is marked on, or -1 when the sentence doesn't show it. */
internal val SceneInput.markedIndex: Int get() = pieces.indexOfFirst { it.marked }

/** The marked pieces after the first one, for patterns in two parts (から〜まで). */
internal fun SceneInput.nextMarked(after: Int): Int =
    pieces.indices.firstOrNull { it > after && pieces[it].marked } ?: -1

/** The word just before piece [index], skipping punctuation; null at the start. */
internal fun SceneInput.wordBefore(index: Int): String? {
    var i = index - 1
    while (i >= 0) {
        val text = clean(pieces[i].text)
        if (text.isNotEmpty() && !pieces[i].marked) {
            // Kana after a word with a reading belong to it: 山本 + さん, 食べ + ます.
            val previous = pieces.getOrNull(i - 1)
            return if (pieces[i].reading == null && previous != null && previous.reading != null && !previous.marked &&
                text.all { it in 'ぁ'..'ゖ' } && text !in Particles
            ) clean(previous.text) + text else text
        }
        i--
    }
    return null
}

/** The word just after piece [index], with the kana that end it (行 + きます is 行きます). */
internal fun SceneInput.wordAfter(index: Int): String? {
    var i = index + 1
    while (i < pieces.size && (pieces[i].marked || clean(pieces[i].text).isEmpty())) i++
    if (i >= pieces.size) return null
    return wordAt(i)
}

/** The first word of the sentence when it comes before piece [index], else null. */
internal fun SceneInput.firstWordBefore(index: Int): String? {
    val i = pieces.indices.firstOrNull { clean(pieces[it].text).isNotEmpty() } ?: return null
    // Only a word that is not the one right before the grammar.
    val before = (index - 1 downTo 0).firstOrNull { clean(pieces[it].text).isNotEmpty() && !pieces[it].marked }
    return if (i < index && i != before) wordAt(i) else null
}

/** Everything after piece [index] as one line, without the closing punctuation. */
internal fun SceneInput.textAfter(index: Int): String =
    clean(pieces.drop(index + 1).joinToString("") { it.text })

private fun SceneInput.wordAt(i: Int): String {
    val piece = pieces[i]
    val next = pieces.getOrNull(i + 1)
    val text = if (piece.reading != null && next != null && next.reading == null && !next.marked &&
        next.text.all { it in 'ぁ'..'ゖ' } && next.text !in Particles
    ) piece.text + next.text else piece.text
    return clean(text)
}

private val Particles = setOf("は", "が", "を", "に", "へ", "で", "と", "も", "の", "や", "か", "から", "まで", "より", "ね", "よ")

/** Each run of marked pieces as one text: どこ and あそこ in どこですか。あそこです。 */
internal val SceneInput.markedRuns: List<String>
    get() {
        val runs = mutableListOf<String>()
        var run = StringBuilder()
        pieces.forEach { piece ->
            if (piece.marked) run.append(piece.text)
            else if (run.isNotEmpty()) { runs += clean(run.toString()); run = StringBuilder() }
        }
        if (run.isNotEmpty()) runs += clean(run.toString())
        return runs.filter { it.isNotEmpty() }
    }

/** The grammar as the example writes it, else the pattern's own words (ている for しています). */
internal val SceneInput.grammarLabel: String
    get() = markedRuns.firstOrNull() ?: keys.firstOrNull() ?: "〜"

/** The text without punctuation or spaces at its ends. */
internal fun clean(text: String): String =
    text.trim { it.isWhitespace() || it in "、。！？!?「」『』（）()…，．" }

/** Text shorter than [max] letters, else cut with an ellipsis. */
internal fun short(text: String, max: Int = 9): String =
    if (text.length <= max) text else text.take(max - 1) + "…"

// endregion

// region Drawing

/**
 * An arrow drawn from left to right as [progress] goes from 0 to 1, with [label] (a particle tile)
 * riding above its middle once it is half drawn. [reversed] points it right to left.
 */
@Composable
internal fun SceneArrow(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    width: Dp = 76.dp,
    reversed: Boolean = false,
    label: (@Composable () -> Unit)? = null
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(36.dp), contentAlignment = Alignment.BottomCenter) {
            if (label != null) {
                Box(Modifier.graphicsLayer {
                    val shown = ((progress - 0.4f) / 0.6f).coerceIn(0f, 1f)
                    alpha = shown
                    translationY = (1f - shown) * -18.dp.toPx()
                    scaleX = 0.7f + 0.3f * shown
                    scaleY = 0.7f + 0.3f * shown
                }) { label() }
            }
        }
        Canvas(Modifier.width(width).height(18.dp)) { arrow(progress, color, reversed) }
    }
}

private fun DrawScope.arrow(progress: Float, color: Color, reversed: Boolean) {
    if (progress <= 0f) return
    val y = size.height / 2
    val stroke = 3.dp.toPx()
    val head = 8.dp.toPx()
    val start = if (reversed) size.width else 0f
    val end = start + (if (reversed) -1 else 1) * size.width * progress
    drawLine(color, Offset(start, y), Offset(end, y), stroke, StrokeCap.Round)
    if (progress > 0.15f) {
        val back = if (reversed) head else -head
        drawLine(color, Offset(end, y), Offset(end + back, y - head * 0.7f), stroke, StrokeCap.Round)
        drawLine(color, Offset(end, y), Offset(end + back, y + head * 0.7f), stroke, StrokeCap.Round)
    }
}

/** The grammar colour of scenes. */
internal val SceneTint = StudyTint.Grammar

/** Fades and lifts in as [amount] goes from 0 to 1. */
internal fun Modifier.appear(amount: Float, rise: Float = 14f): Modifier = graphicsLayer {
    alpha = amount
    translationY = (1f - amount) * rise.dp.toPx()
}

/** Pops in, from small to full size, as [amount] goes from 0 to 1. */
internal fun Modifier.pop(amount: Float): Modifier = graphicsLayer {
    alpha = amount
    val scale = 0.6f + 0.4f * amount
    scaleX = scale
    scaleY = scale
}

/** Swells and settles back with [t], for the thing the grammar lands on. */
internal fun Modifier.pulsing(t: Float): Modifier = graphicsLayer {
    val scale = pulse(t)
    scaleX = scale
    scaleY = scale
}

/** Takes the full width and puts its content centred at [fraction] of it, kept inside the edges. */
internal fun Modifier.centerAt(fraction: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val width = constraints.maxWidth
    layout(width, placeable.height) {
        val x = (width * fraction - placeable.width / 2f).roundToInt()
            .coerceIn(0, (width - placeable.width).coerceAtLeast(0))
        placeable.place(x, 0)
    }
}

/** A short line of English under a scene: "near me", "before now". */
@Composable
internal fun SceneCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = modifier
    )
}

/** A word of the example with its English under it; [strong] puts it in the grammar colour. */
@Composable
internal fun SceneLabel(word: SceneWord, modifier: Modifier = Modifier, strong: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = short(word.ja, 8),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = MaterialTheme.japaneseFontFamily,
            color = if (strong) SceneTint.color else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        if (!word.en.isNullOrBlank()) {
            Text(
                text = word.en,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/** A simple person standing on [feet]: a round head over a rounded body, [height] tall. */
internal fun DrawScope.person(feet: Offset, height: Float, color: Color) {
    val head = height * 0.2f
    drawCircle(color, head, Offset(feet.x, feet.y - height + head))
    val bodyTop = feet.y - height + head * 2.35f
    drawRoundRect(
        color = color,
        topLeft = Offset(feet.x - head * 1.3f, bodyTop),
        size = Size(head * 2.6f, feet.y - bodyTop),
        cornerRadius = CornerRadius(head * 1.3f, head * 1.3f)
    )
}

/** [path] drawn from its start up to [progress] (0 to 1) of its length. */
internal fun DrawScope.drawPartOf(
    path: Path,
    progress: Float,
    color: Color,
    width: Float,
    dashed: Boolean = false
) {
    if (progress <= 0f) return
    val measure = PathMeasure().apply { setPath(path, false) }
    val part = Path()
    measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), part, true)
    drawPath(
        path = part,
        color = color,
        style = Stroke(
            width = width,
            cap = StrokeCap.Round,
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(width * 3f, width * 2.5f)) else null
        )
    )
}

/** The point at [progress] along [path], to ride something on it. */
internal fun pointOn(path: Path, progress: Float): Offset {
    val measure = PathMeasure().apply { setPath(path, false) }
    return measure.getPosition(measure.length * progress.coerceIn(0f, 1f))
}

/** An arrow head at [tip], pointing along [angle] (radians). */
internal fun DrawScope.arrowHead(tip: Offset, angle: Float, color: Color, width: Float) {
    val head = width * 2.8f
    for (side in listOf(-0.6f, 0.6f)) {
        val a = angle + PI.toFloat() + side
        drawLine(color, tip, Offset(tip.x + head * cos(a), tip.y + head * sin(a)), width, StrokeCap.Round)
    }
}

// endregion
