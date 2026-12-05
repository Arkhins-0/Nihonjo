package com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.WrongRed

// region Giving: who gives to whom

/**
 * Giving and receiving: 私 in a dashed circle (my side), someone else, and a gift (or a sparkle,
 * for a kindness done: 〜てあげる) travelling between them. あげる goes out from my side; くれる and
 * もらう come in to me, もらう seen from me as the one receiving.
 *
 * Beats: 0 the people, 1 the arrow and the verb, 2 the gift travels (lands at 3), 3.5–5 the sentence.
 */
internal val GivingScene = SceneSpec(
    beats = 5.5f,
    landing = 3f,
    sentenceFrom = 3.5f,
    sentenceTo = 5f,
    stageHeight = 150.dp,
    caption = { input ->
        when (input.param("verb")) {
            "kureru", "kudasaru" -> "someone gives to me"
            "morau", "itadaku" -> "I get it from someone"
            "sashiageru" -> "I give, humbly"
            "yaru" -> "I give, down to them"
            else -> "I give to someone"
        }
    }
) { time, input ->
    val verb = input.param("verb") ?: "ageru"
    val action = input.scene?.boolParam("action") ?: false
    val inward = verb in setOf("kureru", "kudasaru", "morau", "itadaku")
    val giver = input.label("giver")
    val receiver = input.label("receiver")
    // My side is whoever of the two is the speaker; with no labels, 私 and someone in the sentence.
    val labelledMe = if (inward) receiver else giver
    val labelledOther = if (inward) giver else receiver
    val me = labelledMe?.ja ?: input.pieces.map { clean(it.text) }.firstOrNull { it == "私" || it == "僕" || it == "わたし" } ?: "私"
    val other = labelledOther?.ja ?: input.pieces.indices
        .filter { clean(input.pieces[it].text) in setOf("に", "が", "は", "から") }
        .mapNotNull { input.wordBefore(it) }
        .firstOrNull { it != me && it.length <= 5 } ?: "あの人"
    val amber = SceneTint.color
    val blue = StudyTint.Words.color
    Column(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PersonColumn(me, amber, inGroup = true, shown = time.eased(0), landing = if (inward) time.beat(3) else 0f)
            Box(Modifier.width(120.dp).height(70.dp), contentAlignment = Alignment.BottomCenter) {
                SceneArrow(
                    progress = time.eased(1),
                    color = amber,
                    width = 120.dp,
                    reversed = inward,
                    modifier = Modifier.padding(bottom = 22.dp)
                ) { SceneTile(short(input.grammarLabel, 7), SceneTint, filled = true, fontSize = 15) }
                // The gift (or the kindness) riding along the arrow.
                Canvas(Modifier.matchParentSize()) {
                    val travel = time.eased(2)
                    if (time.now < 2f) return@Canvas
                    val y = size.height - 31.dp.toPx()
                    val from = if (inward) size.width - 10.dp.toPx() else 10.dp.toPx()
                    val to = if (inward) 10.dp.toPx() else size.width - 10.dp.toPx()
                    val x = from + (to - from) * travel
                    val hop = sin(PI.toFloat() * travel) * 10.dp.toPx()
                    if (action) sparkle(Offset(x, y - hop), 9.dp.toPx(), amber) else gift(Offset(x, y - hop), 9.dp.toPx(), amber)
                }
            }
            PersonColumn(other, blue, inGroup = false, shown = time.eased(0), landing = if (!inward) time.beat(3) else 0f)
        }
        // What goes across: プレゼント / a present, or 教える / teach.
        input.label("thing")?.let { SceneLabel(it, Modifier.graphicsLayer { alpha = time.eased(2) }, strong = true) }
    }
}

@Composable
private fun PersonColumn(name: String, color: Color, inGroup: Boolean, shown: Float, landing: Float) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.pop(shown).pulsing(landing)
    ) {
        Canvas(Modifier.size(56.dp)) {
            if (inGroup) {
                drawCircle(
                    color = color.copy(alpha = 0.6f),
                    radius = size.minDimension / 2 - 2.dp.toPx(),
                    style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f)))
                )
            }
            person(Offset(size.width / 2, size.height - 9.dp.toPx()), size.height * 0.62f, color)
        }
        SceneTile(short(name, 5), SceneTint, filled = false, fontSize = 15)
    }
}

/** A small present: a box with a ribbon. */
private fun DrawScope.gift(center: Offset, r: Float, color: Color) {
    drawRoundRect(color, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), CornerRadius(r * 0.3f, r * 0.3f))
    drawLine(Color.White, Offset(center.x, center.y - r), Offset(center.x, center.y + r), r * 0.3f)
    drawLine(Color.White, Offset(center.x - r, center.y), Offset(center.x + r, center.y), r * 0.3f)
}

/** A four-pointed sparkle, for a kindness done rather than a thing. */
private fun DrawScope.sparkle(center: Offset, r: Float, color: Color) {
    val path = Path()
    for (i in 0 until 8) {
        val angle = PI.toFloat() / 4 * i - PI.toFloat() / 2
        val radius = if (i % 2 == 0) r * 1.3f else r * 0.4f
        val p = Offset(center.x + radius * cos(angle), center.y + radius * sin(angle))
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    path.close()
    drawPath(path, color)
}

// endregion

// region Goal: aiming at something

/**
 * Aiming at a goal: a person on the left, a target on the right, and the way between them says
 * how: a dashed line for a plan (つもり, 予定), a straight arrow that hits for a purpose (ために,
 * に行く), a soft arc for so that (ように), steps for an effort kept up (ようにする), a fork for
 * choosing (にする, ことにする), a box set down ahead for getting ready (ておく), and a try that
 * reaches a faint target for てみる.
 *
 * Beats: 0 the person and the target, 1 the way draws, 2 it arrives (the landing), 3–4.5 the sentence.
 */
internal val GoalScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 150.dp,
    caption = { input -> goalCaption(input.param("kind") ?: "purpose") }
) { time, input ->
    val kind = input.param("kind") ?: "purpose"
    val amber = SceneTint.color
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val faint = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 22.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.centerAt(0.5f)) {
            SceneTile(short(input.grammarLabel, 8), SceneTint, filled = true, fontSize = 15, modifier = Modifier.pop(time.eased(1)))
        }
        Canvas(Modifier.fillMaxWidth().height(64.dp)) {
            val y = size.height * 0.62f
            val start = Offset(size.width * 0.12f, y)
            val goal = Offset(size.width * 0.84f, y)
            val shown = time.eased(0)
            person(Offset(start.x, size.height - 2.dp.toPx()), size.height * 0.8f, ink.copy(alpha = shown))
            val ringColor = if (kind == "try-out" && time.now < 2f) faint else amber
            val hit = pulse(time.beat(2))
            if (kind == "decide") {
                // Two places to go; one is chosen.
                val up = Offset(goal.x, y - 20.dp.toPx())
                val down = Offset(goal.x, y + 14.dp.toPx())
                target(up, 10.dp.toPx() * hit, amber, shown)
                target(down, 8.dp.toPx(), faint, shown)
                val from = Offset(start.x + 16.dp.toPx(), y)
                val fork = Offset(size.width * 0.5f, y)
                drawPartOf(Path().apply { moveTo(from.x, from.y); lineTo(fork.x, fork.y); lineTo(down.x - 14.dp.toPx(), down.y) }, time.eased(1) * 0.9f, faint, 3.dp.toPx(), dashed = true)
                val chosen = Path().apply { moveTo(from.x, from.y); lineTo(fork.x, fork.y); lineTo(up.x - 16.dp.toPx(), up.y) }
                drawPartOf(chosen, time.eased(1), amber, 4.dp.toPx())
                if (time.now >= 2f) arrowHead(Offset(up.x - 16.dp.toPx(), up.y), atan2(up.y - fork.y, up.x - fork.x), amber, 4.dp.toPx())
                return@Canvas
            }
            target(goal, 13.dp.toPx() * hit, ringColor, shown)
            val from = Offset(start.x + 16.dp.toPx(), y)
            val end = Offset(goal.x - 18.dp.toPx(), y)
            val way = Path().apply {
                moveTo(from.x, from.y)
                if (kind == "so-that") quadraticTo((from.x + end.x) / 2, y - 34.dp.toPx(), end.x, end.y) else lineTo(end.x, end.y)
            }
            when (kind) {
                "intend", "plan" -> drawPartOf(way, time.eased(1), amber, 3.dp.toPx(), dashed = true)
                "try-to" -> {
                    // Steps kept up, one after another, toward the goal.
                    val steps = 6
                    for (i in 0 until steps) {
                        val t = (time.span(1f, 2f) * steps - i).coerceIn(0f, 1f)
                        val p = pointOn(way, (i + 0.5f) / steps)
                        drawCircle(amber.copy(alpha = t), 4.dp.toPx(), Offset(p.x, p.y + if (i % 2 == 0) -4.dp.toPx() else 4.dp.toPx()))
                    }
                }
                "prepare" -> {
                    // Something set down ahead of time, then the person comes to it later.
                    val box = time.eased(1)
                    val drop = (1f - box) * -26.dp.toPx()
                    drawRoundRect(amber.copy(alpha = box), Offset(goal.x - 34.dp.toPx(), y - 8.dp.toPx() + drop), Size(16.dp.toPx(), 14.dp.toPx()), CornerRadius(3.dp.toPx()))
                    drawPartOf(Path().apply { moveTo(from.x, from.y); lineTo(goal.x - 40.dp.toPx(), y) }, time.eased(2), faint, 3.dp.toPx(), dashed = true)
                }
                else -> {
                    drawPartOf(way, time.eased(1), amber, 4.dp.toPx())
                    if (time.now >= 2f) {
                        val angle = if (kind == "so-that") 0.6f else 0f
                        arrowHead(end, angle, amber, 4.dp.toPx())
                    }
                }
            }
        }
        // What the person does, under them, and what it's for, under the target.
        Box(Modifier.fillMaxWidth()) {
            val a = input.label("a")
            val b = input.label("b")
            val planOnly = kind in setOf("intend", "plan", "decide", "try-out")
            if (a != null) SceneLabel(a, Modifier.centerAt(if (planOnly && b == null) 0.84f else 0.14f).graphicsLayer { alpha = time.eased(1) }, strong = planOnly && b == null)
            if (b != null) SceneLabel(b, Modifier.centerAt(0.84f).graphicsLayer { alpha = time.eased(2) }, strong = true)
        }
    }
}

private fun goalCaption(kind: String): String = when (kind) {
    "intend" -> "what I mean to do"
    "plan" -> "what's planned"
    "purpose" -> "doing this, for that"
    "go-to-do" -> "going there to do it"
    "so-that" -> "so that it turns out so"
    "try-to" -> "making a habit of it"
    "try-out" -> "try it and see"
    "decide" -> "choosing this one"
    "prepare" -> "done ahead, ready for later"
    "pretend" -> "acting as if"
    else -> "aiming at it"
}

/** A target: two rings and a centre. */
private fun DrawScope.target(center: Offset, r: Float, color: Color, alpha: Float) {
    drawCircle(color.copy(alpha = alpha), r, center, style = Stroke(3.dp.toPx()))
    drawCircle(color.copy(alpha = alpha), r * 0.5f, center, style = Stroke(3.dp.toPx()))
    drawCircle(color.copy(alpha = alpha), r * 0.18f, center)
}

// endregion

// region Change: one state becoming another

/**
 * A change: an empty ring filling into a full one (なる), a bar growing to full (ようになる),
 * starting at a flag (始める, 出す), filling and snapping shut (てしまう), a thing set down and
 * left so (てある), an arrow leaving (ていく) or arriving (てくる), and a choice made for me (ことになる).
 *
 * Beats: 0 the start state, 1–2 the change (lands at 2), 3–4.5 the sentence.
 */
internal val ChangeScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 150.dp,
    caption = { input -> changeCaption(input.param("kind") ?: "become") }
) { time, input ->
    val kind = input.param("kind") ?: "become"
    val amber = SceneTint.color
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val faint = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 22.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.centerAt(0.5f)) {
            SceneTile(short(input.grammarLabel, 8), SceneTint, filled = true, fontSize = 15, modifier = Modifier.pop(time.eased(1)).pulsing(time.beat(2)))
        }
        Canvas(Modifier.fillMaxWidth().height(60.dp)) {
            val y = size.height * 0.55f
            val shown = time.eased(0)
            val change = time.span(1f, 2f).let { FastOutSlowInEasing.transform(it) }
            when (kind) {
                "become" -> {
                    val a = Offset(size.width * 0.22f, y)
                    val b = Offset(size.width * 0.78f, y)
                    val r = 18.dp.toPx()
                    drawCircle(faint.copy(alpha = shown), r, a, style = Stroke(3.dp.toPx()))
                    drawPartOf(Path().apply { moveTo(a.x + r + 8.dp.toPx(), y); lineTo(b.x - r - 10.dp.toPx(), y) }, time.eased(1), amber, 3.dp.toPx())
                    if (time.now >= 1f) {
                        drawCircle(amber.copy(alpha = 0.25f + 0.75f * change), r * (0.4f + 0.6f * change), b)
                    }
                }
                "away", "toward" -> {
                    // The speaker stays; the action moves away from them, or comes to them.
                    val me = Offset(size.width * 0.14f, size.height - 2.dp.toPx())
                    person(me, size.height * 0.85f, ink.copy(alpha = shown))
                    val near = size.width * 0.26f
                    val far = size.width * 0.92f
                    val (from, to) = if (kind == "away") near to far else far to near
                    val path = Path().apply { moveTo(from, y); lineTo(to, y) }
                    drawPartOf(path, change, amber, 4.dp.toPx())
                    if (change > 0.05f) arrowHead(Offset(from + (to - from) * change, y), if (kind == "away") 0f else PI.toFloat(), amber, 4.dp.toPx())
                }
                "decided" -> {
                    // A card stamped from above: settled, and not by me alone.
                    val card = Offset(size.width * 0.4f, y - 16.dp.toPx())
                    drawRoundRect(faint.copy(alpha = shown), card, Size(size.width * 0.2f, 32.dp.toPx()), CornerRadius(6.dp.toPx()), style = Stroke(3.dp.toPx()))
                    val stamp = Offset(size.width * 0.5f, y - (1f - change) * 30.dp.toPx())
                    drawCircle(amber.copy(alpha = change), 11.dp.toPx(), stamp, style = Stroke(3.dp.toPx()))
                    if (change >= 1f) {
                        val tick = Path().apply {
                            moveTo(stamp.x - 5.dp.toPx(), stamp.y)
                            lineTo(stamp.x - 1.dp.toPx(), stamp.y + 4.dp.toPx())
                            lineTo(stamp.x + 6.dp.toPx(), stamp.y - 4.dp.toPx())
                        }
                        drawPath(tick, amber, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
                "finish", "left-in-place" -> {
                    // Something put in place before, and left that way.
                    val surface = y + 12.dp.toPx()
                    drawLine(faint.copy(alpha = shown), Offset(size.width * 0.25f, surface), Offset(size.width * 0.75f, surface), 3.dp.toPx(), StrokeCap.Round)
                    val drop = (1f - change) * -30.dp.toPx()
                    drawRoundRect(amber.copy(alpha = 0.3f + 0.7f * change), Offset(size.width * 0.44f, surface - 20.dp.toPx() + drop), Size(size.width * 0.12f, 20.dp.toPx()), CornerRadius(4.dp.toPx()))
                }
                else -> {
                    // A bar: grows to full, starts at a flag, fills and shuts, or stops half way.
                    val left = size.width * 0.1f
                    val right = size.width * 0.9f
                    val h = 16.dp.toPx()
                    val startAt = if (kind == "start" || kind == "burst-start") left + (right - left) * 0.3f else left
                    val full = when (kind) {
                        "half-done" -> 0.5f
                        else -> 1f
                    }
                    drawRoundRect(faint.copy(alpha = shown), Offset(left, y - h / 2), Size(right - left, h), CornerRadius(h / 2), style = Stroke(2.dp.toPx()))
                    if (kind == "start" || kind == "burst-start") {
                        drawLine(ink.copy(alpha = shown), Offset(startAt, y - 18.dp.toPx()), Offset(startAt, y + 18.dp.toPx()), 2.dp.toPx())
                    }
                    val width = (right - startAt) * full * change
                    if (width > 0f) drawRoundRect(amber, Offset(startAt, y - h / 2), Size(width, h), CornerRadius(h / 2))
                    if (kind == "regret-finish" && time.now >= 2f) {
                        // Shut: done, and it can't be undone.
                        val shake = sin(time.span(2f, 2.6f) * PI.toFloat() * 6) * 3.dp.toPx() * (1f - time.span(2f, 2.6f))
                        drawLine(WrongRed, Offset(right + 6.dp.toPx() + shake, y - 16.dp.toPx()), Offset(right + 6.dp.toPx() + shake, y + 16.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
        }
        // Before and after in the example's words: 上手 / good at it.
        Box(Modifier.fillMaxWidth()) {
            input.label("a")?.let { SceneLabel(it, Modifier.centerAt(0.22f).graphicsLayer { alpha = time.eased(0) }) }
            input.label("b")?.let {
                val at = if (kind in setOf("become")) 0.78f else 0.5f
                SceneLabel(it, Modifier.centerAt(at).graphicsLayer { alpha = time.eased(2) }, strong = true)
            }
        }
    }
}

private fun changeCaption(kind: String): String = when (kind) {
    "become" -> "it becomes something new"
    "come-to" -> "now it can, now it does"
    "gradually" -> "little by little"
    "start", "burst-start" -> "it starts"
    "regret-finish" -> "done, and can't be undone"
    "completely" -> "all the way"
    "half-done" -> "stopped half way"
    "finish", "left-in-place" -> "done, and left that way"
    "away" -> "going on, away from here"
    "toward" -> "coming this way"
    "decided" -> "it was decided"
    else -> "a change"
}

// endregion
