package com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.WrongRed

// region Feeling: the tone of what's said

/**
 * What is said, in a speech bubble whose shape and colour carry the tone, with a sign beside it:
 * ね reaches out to the listener, who nods; よ is an arrow to them; っけ fading dots; ことか and
 * なんて a burst; たい and ほしい a thought bubble with a heart; てたまらない a gauge filling over;
 * まい a firm wall; ものだ a clock turning back; ほっとした a sigh. たがる is someone else's wish.
 *
 * Beats: 0 the speaker and the bubble, 1 the grammar and the sign, 2 the landing, 3–4.5 the sentence.
 */
internal val FeelingScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 130.dp,
    caption = { input -> feelingCaption(input.param("tone") ?: "inform") }
) { time, input ->
    val tone = input.param("tone") ?: "inform"
    val others = input.scene?.boolParam("others") == true || input.grammarLabel.contains("がる")
    val color = feelingColor(tone)
    val speaker = if (others) StudyTint.Words.color else SceneTint.color
    val listener = StudyTint.Words.color
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val fill = color.copy(alpha = 0.1f)
    val style = when (tone) {
        "exclaim", "surprise" -> BubbleStyle.Burst
        "desire", "wish", "nostalgia", "check-memory" -> BubbleStyle.Thought
        else -> BubbleStyle.Speech
    }
    val said = input.sideA()
    Row(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SideColumn(if (others) "them" else "me", time.eased(0)) {
            Canvas(Modifier.size(width = 36.dp, height = 52.dp).pop(time.eased(0))) {
                person(Offset(size.width / 2, size.height), size.height, speaker)
            }
        }
        Box(
            modifier = Modifier.padding(bottom = 36.dp)
                .pop(time.eased(0))
                .drawBehind { bubble(style, color, fill) }
                .padding(horizontal = 14.dp, vertical = 9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (said != null) {
                    Text(
                        text = short(said.ja, 6),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
                SceneTile(short(input.grammarLabel, 6), SceneTint, filled = true, fontSize = 15, modifier = Modifier.pop(time.eased(1)).pulsing(time.beat(2)))
            }
        }
        SideColumn(if (tone in setOf("agree", "inform", "blame")) "you" else null, time.eased(1)) {
            Canvas(Modifier.size(width = 56.dp, height = 52.dp)) {
                feelingSign(tone, time, color, listener, ink)
            }
        }
    }
}

private enum class BubbleStyle { Speech, Thought, Burst }

/** The bubble behind what's said: with a tail to the speaker, as a thought, or as a burst. */
private fun DrawScope.bubble(style: BubbleStyle, color: Color, fill: Color) {
    val stroke = 2.5.dp.toPx()
    when (style) {
        BubbleStyle.Burst -> {
            val c = Offset(size.width / 2, size.height / 2)
            val path = Path()
            val points = 36
            for (k in 0 until points) {
                val a = 2 * PI.toFloat() * k / points
                val out = if (k % 2 == 0) 8.dp.toPx() else 0f
                val p = Offset(c.x + (size.width * 0.56f + out) * cos(a), c.y + (size.height * 0.62f + out) * sin(a))
                if (k == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            drawPath(path, fill)
            drawPath(path, color, style = Stroke(stroke))
        }
        else -> {
            val corner = CornerRadius(size.height / 2)
            drawRoundRect(fill, cornerRadius = corner)
            drawRoundRect(
                color = color,
                cornerRadius = corner,
                style = Stroke(stroke, pathEffect = if (style == BubbleStyle.Thought) PathEffect.dashPathEffect(floatArrayOf(9f, 6f)) else null)
            )
            if (style == BubbleStyle.Thought) {
                // A thought: small rounds trailing down to the speaker.
                drawCircle(color, 4.dp.toPx(), Offset(-2.dp.toPx(), size.height + 2.dp.toPx()))
                drawCircle(color, 2.5.dp.toPx(), Offset(-9.dp.toPx(), size.height + 9.dp.toPx()))
            } else {
                val tail = Path().apply {
                    moveTo(12.dp.toPx(), size.height - 1.dp.toPx())
                    lineTo(-8.dp.toPx(), size.height + 10.dp.toPx())
                    lineTo(24.dp.toPx(), size.height - 1.dp.toPx())
                }
                drawPath(tail, color)
            }
        }
    }
}

/** The sign beside the bubble that says how it's meant. */
private fun DrawScope.feelingSign(tone: String, time: SceneTime, color: Color, listener: Color, ink: Color) {
    val t = time.eased(1)
    val land = time.beat(2)
    val stroke = 3.dp.toPx()
    val w = size.width
    val h = size.height
    when (tone) {
        "agree", "inform", "blame" -> {
            // The listener, and what's said reaching them; with ね they nod.
            val nod = if (tone == "agree") abs(sin(PI.toFloat() * 2f * land)) * 3.dp.toPx() else 0f
            person(Offset(w * 0.76f, h + nod), h * 0.85f, listener.copy(alpha = time.eased(0)))
            val y = h * 0.4f
            val end = Offset(w * 0.46f, y)
            val way = Path().apply {
                moveTo(0f, y)
                if (tone == "agree") quadraticTo(w * 0.23f, y - 14.dp.toPx(), end.x, end.y) else lineTo(end.x, end.y)
            }
            val arrow = if (tone == "blame") WrongRed else color
            drawPartOf(way, t, arrow, stroke)
            if (t >= 1f) arrowHead(end, if (tone == "agree") 0.55f else 0f, arrow, stroke)
        }
        "strong-denial", "resolve", "hard-to" -> {
            // A firm wall.
            val wall = when (tone) {
                "strong-denial" -> WrongRed
                "hard-to" -> ink
                else -> color
            }
            val top = h - h * 0.9f * t
            drawRoundRect(wall, Offset(w * 0.3f, top), Size(10.dp.toPx(), h - top), CornerRadius(3.dp.toPx()))
        }
        "cant-help" -> {
            // A gauge filling past its top.
            val left = w * 0.3f
            val bar = 16.dp.toPx()
            drawRoundRect(ink, Offset(left, 4.dp.toPx()), Size(bar, h - 4.dp.toPx()), CornerRadius(5.dp.toPx()), style = Stroke(2.dp.toPx()))
            val level = time.span(1f, 2f)
            val top = h - (h - 4.dp.toPx()) * level
            drawRoundRect(color, Offset(left, top), Size(bar, h - top), CornerRadius(5.dp.toPx()))
            if (time.now >= 2f) for (i in 0..2) {
                val drop = time.span(2f, 2.8f)
                val x = left + bar / 2 + (i - 1) * 9.dp.toPx() * drop
                drawCircle(color.copy(alpha = 1f - drop), 3.dp.toPx(), Offset(x, 4.dp.toPx() - drop * 10.dp.toPx() + abs(i - 1) * 4.dp.toPx()))
            }
        }
        "desire", "wish" -> heart(Offset(w * 0.4f, h * 0.45f), 12.dp.toPx() * t * pulse(land), color)
        "exclaim", "surprise" -> {
            // Lines bursting out.
            val c = Offset(w * 0.2f, h * 0.45f)
            for (a in listOf(-0.7f, 0f, 0.7f)) {
                val from = Offset(c.x + 6.dp.toPx() * cos(a), c.y + 6.dp.toPx() * sin(a))
                val to = Offset(c.x + (6 + 22 * t).dp.toPx() * cos(a), c.y + (6 + 22 * t).dp.toPx() * sin(a))
                if (t > 0f) drawLine(color, from, to, stroke, StrokeCap.Round)
            }
        }
        "regret" -> {
            // Sinking down.
            val way = Path().apply {
                moveTo(4.dp.toPx(), h * 0.15f)
                quadraticTo(w * 0.45f, h * 0.15f, w * 0.45f, h * 0.85f)
            }
            drawPartOf(way, t, color, stroke)
            if (t >= 1f) arrowHead(Offset(w * 0.45f, h * 0.85f), PI.toFloat() / 2, color, stroke)
        }
        "nostalgia" -> {
            // A clock whose hand turns back.
            val c = Offset(w * 0.4f, h * 0.5f)
            val r = 15.dp.toPx()
            drawCircle(color.copy(alpha = time.eased(0)), r, c, style = Stroke(stroke))
            drawLine(color, c, Offset(c.x, c.y - r * 0.55f), stroke, StrokeCap.Round)
            val a = -PI.toFloat() / 2 - 2 * PI.toFloat() * t
            drawLine(color, c, Offset(c.x + r * 0.75f * cos(a), c.y + r * 0.75f * sin(a)), stroke * 0.8f, StrokeCap.Round)
        }
        "relief" -> {
            // A long sigh out.
            val way = Path().apply {
                moveTo(2.dp.toPx(), h * 0.3f)
                cubicTo(w * 0.3f, h * 0.05f, w * 0.4f, h * 0.75f, w * 0.85f, h * 0.55f)
            }
            drawPartOf(way, t, color, stroke)
        }
        "check-memory" -> for (i in 0..2) {
            // Dots fading away: something half remembered.
            val shown = ((t * 3) - i).coerceIn(0f, 1f) * (1f - 0.3f * i)
            drawCircle(color.copy(alpha = shown), (5 - i).dp.toPx(), Offset((8 + 16 * i).dp.toPx(), h * 0.45f))
        }
        else -> {
            val y = h * 0.4f
            drawPartOf(Path().apply { moveTo(0f, y); lineTo(w * 0.6f, y) }, t, color, stroke)
            if (t >= 1f) arrowHead(Offset(w * 0.6f, y), 0f, color, stroke)
        }
    }
}

/** A heart, for wanting and wishing. */
private fun DrawScope.heart(center: Offset, r: Float, color: Color) {
    if (r <= 0f) return
    val path = Path().apply {
        moveTo(center.x, center.y + r)
        cubicTo(center.x - r * 1.6f, center.y - r * 0.2f, center.x - r * 0.6f, center.y - r * 1.4f, center.x, center.y - r * 0.4f)
        cubicTo(center.x + r * 0.6f, center.y - r * 1.4f, center.x + r * 1.6f, center.y - r * 0.2f, center.x, center.y + r)
        close()
    }
    drawPath(path, color)
}

@Composable
private fun feelingColor(tone: String): Color = when (tone) {
    "agree", "inform", "check-memory" -> StudyTint.Words.color
    "desire", "wish", "cant-help" -> StudyTint.Kanji.color
    "regret", "nostalgia" -> StudyTint.Dialogue.color
    "strong-denial", "blame" -> WrongRed
    "relief" -> StudyTint.Sentences.color
    "resolve" -> StudyTint.Skill.color
    else -> SceneTint.color
}

private fun feelingCaption(tone: String): String = when (tone) {
    "agree" -> "checking you agree"
    "check-memory" -> "trying to remember"
    "exclaim" -> "said with feeling"
    "surprise" -> "to my surprise"
    "regret" -> "wishing it hadn't been"
    "desire" -> "wanting it"
    "wish" -> "hoping for it"
    "strong-denial" -> "certainly not"
    "cant-help" -> "can't help it"
    "resolve" -> "I won't, I've decided"
    "nostalgia" -> "how it used to be"
    "blame" -> "it's your fault"
    "relief" -> "what a relief"
    "hard-to" -> "hard to do"
    else -> "telling you something new"
}

// endregion

// region Evidence: where I got it from

/**
 * Where what's said comes from: a dotted line runs from the thing to an eye (looks so: そうだ,
 * みたい), to an ear with sound waves (heard: そうだ, らしい, によると), to a thinking head (worked
 * out: ようだ), to a star (typical: らしい), or to ≈ (just like: ような).
 *
 * Beats: 0 the sense and the thing, 1 the line with the grammar, 2 the landing, 3–4.5 the sentence.
 */
internal val EvidenceScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 130.dp,
    caption = { input -> evidenceCaption(input.param("source") ?: "looks") }
) { time, input ->
    val source = input.param("source") ?: "looks"
    val amber = SceneTint.color
    val blue = StudyTint.Words.color
    Row(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SideColumn(evidenceSense(source), time.eased(0)) {
            Canvas(Modifier.size(48.dp).pop(time.eased(0)).pulsing(time.beat(2))) { senseIcon(source, time.eased(1), blue) }
        }
        LinkArrow(
            progress = time.eased(1),
            color = amber,
            width = 56.dp,
            dashed = true,
            reversed = true,
            modifier = Modifier.padding(bottom = ArrowLift)
        ) { SceneTile(short(input.grammarLabel, 7), SceneTint, filled = true, fontSize = 15) }
        SideColumn(null, 0f) {
            ClauseCard(input.sideA(), amber, Modifier.pop(time.eased(0)))
        }
    }
}

/** The sense the news comes in by. */
private fun DrawScope.senseIcon(source: String, t: Float, color: Color) {
    val c = center
    val stroke = 3.dp.toPx()
    when (source) {
        "heard", "according-to" -> {
            // A head, and sound waves coming in from the right.
            drawCircle(color, size.width * 0.2f, Offset(size.width * 0.3f, c.y))
            for (i in 0..2) {
                val shown = ((t * 3) - (2 - i)).coerceIn(0f, 1f)
                val r = size.width * (0.3f + 0.13f * i)
                drawArc(
                    color = color.copy(alpha = shown),
                    startAngle = -40f,
                    sweepAngle = 80f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.3f - r, c.y - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
        }
        "inferred" -> {
            // A head thinking: dots rising.
            drawCircle(color, size.width * 0.22f, Offset(size.width * 0.32f, size.height * 0.62f))
            for (i in 0..2) {
                val shown = ((t * 3) - i).coerceIn(0f, 1f)
                drawCircle(color.copy(alpha = shown), (2.5f + i).dp.toPx(), Offset(size.width * (0.55f + 0.13f * i), size.height * (0.42f - 0.14f * i)))
            }
        }
        "typical" -> {
            // A star: just what one of these is like.
            val path = Path()
            for (k in 0 until 10) {
                val a = PI.toFloat() / 5 * k - PI.toFloat() / 2
                val r = if (k % 2 == 0) size.width * 0.45f else size.width * 0.2f
                val p = Offset(c.x + r * cos(a), c.y + r * sin(a))
                if (k == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            drawPath(path, color)
        }
        "like" -> for (row in listOf(-0.14f, 0.14f)) {
            // ≈: alike.
            val y = c.y + size.height * row
            val wave = Path().apply {
                moveTo(size.width * 0.12f, y)
                quadraticTo(size.width * 0.31f, y - 10.dp.toPx(), size.width * 0.5f, y)
                quadraticTo(size.width * 0.69f, y + 10.dp.toPx(), size.width * 0.88f, y)
            }
            drawPath(wave, color, style = Stroke(stroke * 1.3f, cap = StrokeCap.Round))
        }
        else -> {
            // An eye, looking toward the thing.
            val w = size.width * 0.45f
            val h = size.height * 0.24f
            val eye = Path().apply {
                moveTo(c.x - w, c.y)
                quadraticTo(c.x, c.y - h * 2, c.x + w, c.y)
                quadraticTo(c.x, c.y + h * 2, c.x - w, c.y)
                close()
            }
            drawPath(eye, color, style = Stroke(stroke))
            drawCircle(color, h * 0.85f, Offset(c.x + w * 0.35f * t, c.y))
            if (source == "apparent") for (i in 0..1) {
                drawCircle(color.copy(alpha = t), (2 + i).dp.toPx(), Offset(c.x + w * (0.6f + 0.35f * i), c.y - h * (1.9f + 0.9f * i)))
            }
        }
    }
}

private fun evidenceSense(source: String): String = when (source) {
    "heard" -> "I heard"
    "according-to" -> "they say"
    "inferred" -> "I gather"
    "typical" -> "typical"
    "like" -> "just like"
    "apparent" -> "it seems"
    else -> "I see"
}

private fun evidenceCaption(source: String): String = when (source) {
    "heard" -> "I heard it from someone"
    "according-to" -> "so the source says"
    "inferred" -> "judging from what I see"
    "typical" -> "just like one should be"
    "like" -> "just like that"
    "apparent" -> "it seems that way"
    else -> "it looks that way"
}

// endregion

// region Register: who stands higher

/**
 * The speaker and the other person on steps: honorific words lift the other up, humble words step
 * me down, polite ones stand me a little below, plain and casual leave us level. Formal writing has
 * a page in place of the speaker.
 *
 * Beats: 0 the two, level, 1 the grammar moves a step, 2 the landing, 3–4.5 the sentence.
 */
internal val RegisterScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 140.dp,
    caption = { input -> registerCaption(input.param("kind") ?: "polite") }
) { time, input ->
    val kind = input.param("kind") ?: "polite"
    val amber = SceneTint.color
    val blue = StudyTint.Words.color
    val step = MaterialTheme.colorScheme.outlineVariant
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val move = time.eased(1)
    // How high each one stands, in steps: both start on the middle one.
    val level = 0.5f
    val (meTo, youTo) = when (kind) {
        "honorific" -> level to 1f
        "humble" -> 0f to level
        "polite" -> 0.25f to level
        else -> level to level
    }
    val me = level + (meTo - level) * move
    val you = level + (youTo - level) * move
    val writing = kind == "formal-written" || kind == "classical"
    val tileAt = when (kind) {
        "honorific" -> 0.7f
        "humble", "polite" -> 0.3f
        else -> 0.5f
    }
    // Who is lifted: the one the sentence speaks of (社長, 田中先生), else simply "you".
    val other = if (kind == "honorific") input.nounBefore('は')?.takeIf { it != "私" } ?: input.nounBefore('が')?.takeIf { it != "私" } else null
    Column(
        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 22.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.centerAt(tileAt)) {
            SceneTile(short(input.grammarLabel, 8), SceneTint, filled = true, fontSize = 15, modifier = Modifier.pop(time.eased(1)).pulsing(time.beat(2)))
        }
        Canvas(Modifier.fillMaxWidth().height(70.dp).graphicsLayer { alpha = time.eased(0) }) {
            val ground = size.height
            val rise = 28.dp.toPx()
            val tall = 34.dp.toPx()
            val half = 26.dp.toPx()
            listOf(0.3f to me, 0.7f to you).forEachIndexed { i, (at, height) ->
                val x = size.width * at
                val top = ground - rise * height
                if (ground - top > 1f) drawRoundRect(step, Offset(x - half, top), Size(half * 2, ground - top), CornerRadius(6.dp.toPx()))
                if (i == 0 && writing) {
                    // A page of formal writing, in place of a speaker.
                    val page = Offset(x - 12.dp.toPx(), top - 32.dp.toPx())
                    drawRoundRect(ink, page, Size(24.dp.toPx(), 30.dp.toPx()), CornerRadius(3.dp.toPx()), style = Stroke(2.dp.toPx()))
                    for (line in 0..2) {
                        val y = page.y + (9 + 7 * line).dp.toPx()
                        drawLine(ink, Offset(page.x + 5.dp.toPx(), y), Offset(page.x + 19.dp.toPx(), y), 2.dp.toPx(), StrokeCap.Round)
                    }
                } else {
                    person(Offset(x, top), tall, if (i == 0) amber else blue)
                }
            }
        }
        Box(Modifier.fillMaxWidth().graphicsLayer { alpha = time.eased(0) }) {
            SceneCaption(if (writing) "in writing" else "me", Modifier.centerAt(0.3f))
            if (other != null) {
                SceneLabel(SceneWord(other, null), Modifier.centerAt(0.7f), strong = true)
            } else {
                SceneCaption(if (writing) "the reader" else "you", Modifier.centerAt(0.7f))
            }
        }
    }
}

private fun registerCaption(kind: String): String = when (kind) {
    "honorific" -> "raising the other person"
    "humble" -> "lowering myself"
    "plain" -> "plain, as in a dictionary"
    "casual" -> "casual, among friends"
    "formal-written" -> "formal, in writing"
    "classical" -> "old written style"
    else -> "polite, to anyone"
}

// endregion
