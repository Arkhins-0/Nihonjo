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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.WrongRed

// region Lens: seen in the light of something

/**
 * A noun of the example seen through the grammar: a lens frame draws round it (について, に関して,
 * として); an arrow aims at it (に対して, red for against); from it a line of sight runs to what it
 * sees (にとって); it forks two ways (によって, 次第); or it leads to what is built on it or done by
 * it (に基づいて, によると, によって as the doer, を通じて, のもとで).
 *
 * Beats: 0 the noun, 1 the lens or arrow with the grammar, 2 the landing, 3–4.5 the sentence.
 */
internal val LensScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 130.dp,
    caption = { input -> lensCaption(input.param("kind") ?: "about") }
) { time, input ->
    val kind = input.param("kind") ?: "about"
    val shape = when (kind) {
        "toward", "against" -> LensShape.Aim
        "viewpoint" -> LensShape.View
        "depending-on" -> LensShape.Fork
        "by-agent", "according", "based-on", "through", "under" -> LensShape.Source
        else -> LensShape.Lens
    }
    val amber = SceneTint.color
    val ink = MaterialTheme.colorScheme.outline
    val line = if (kind == "against") WrongRed else amber
    val nounAt = when (shape) {
        LensShape.Lens -> 0.5f
        LensShape.Aim -> 0.66f
        else -> 0.22f
    }
    val tileAt = when (shape) {
        LensShape.Lens, LensShape.Aim -> nounAt
        else -> 0.5f
    }
    Column(
        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 22.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.centerAt(tileAt)) {
            SceneTile(short(input.grammarLabel, 8), SceneTint, filled = true, fontSize = 15, modifier = Modifier.pop(time.eased(1)).pulsing(time.beat(2)))
        }
        Box(Modifier.fillMaxWidth().height(70.dp)) {
            Canvas(Modifier.matchParentSize()) {
                val y = size.height / 2
                val stroke = 3.dp.toPx()
                val nx = size.width * nounAt
                val t = time.eased(1)
                when (shape) {
                    LensShape.Lens -> {
                        // A lens frame drawn round the noun, then its handle.
                        val w = 140.dp.toPx()
                        val h = 58.dp.toPx()
                        val frame = Path().apply {
                            addRoundRect(RoundRect(Rect(Offset(nx - w / 2, y - h / 2), Size(w, h)), CornerRadius(h / 2)))
                        }
                        drawPartOf(frame, t, amber, stroke)
                        if (t >= 1f) {
                            val from = Offset(nx + w * 0.36f, y + h * 0.44f)
                            drawLine(amber, from, from + Offset(12.dp.toPx(), 12.dp.toPx()) * time.span(1.6f, 2f), stroke * 1.6f, StrokeCap.Round)
                        }
                    }
                    LensShape.Aim -> {
                        val start = Offset(size.width * 0.04f, y)
                        val end = Offset(nx - 64.dp.toPx(), y)
                        drawPartOf(Path().apply { moveTo(start.x, start.y); lineTo(end.x, end.y) }, t, line, stroke)
                        if (t >= 1f) arrowHead(end, 0f, line, stroke)
                    }
                    LensShape.View -> {
                        // A line of sight from the one whose view it is to what they see.
                        val start = Offset(size.width * 0.4f, y)
                        val end = Offset(size.width * 0.6f, y)
                        drawCircle(amber.copy(alpha = t), 7.dp.toPx(), start, style = Stroke(stroke))
                        drawPartOf(Path().apply { moveTo(start.x + 9.dp.toPx(), y); lineTo(end.x, end.y) }, t, amber, stroke, dashed = true)
                    }
                    LensShape.Fork -> {
                        // One noun, two ways it can go.
                        val from = Offset(size.width * 0.42f, y)
                        val ends = listOf(Offset(size.width * 0.78f, y - 20.dp.toPx()), Offset(size.width * 0.78f, y + 20.dp.toPx()))
                        val swap = time.span(2f, 3f) > 0.5f
                        ends.forEachIndexed { i, end ->
                            val chosen = (i == 0) != swap
                            val color = if (chosen && time.now >= 2f) amber else ink
                            drawPartOf(Path().apply { moveTo(from.x, from.y); lineTo(end.x, end.y) }, t, color, stroke)
                            if (t >= 1f) {
                                arrowHead(end, atan2(end.y - from.y, end.x - from.x), color, stroke)
                                drawCircle(color, 6.dp.toPx(), Offset(end.x + 12.dp.toPx(), end.y))
                            }
                        }
                    }
                    LensShape.Source -> {
                        val start = Offset(size.width * 0.42f, y)
                        val end = Offset(size.width * 0.58f, y)
                        drawPartOf(Path().apply { moveTo(start.x, start.y); lineTo(end.x, end.y) }, t, amber, stroke)
                        if (t >= 1f) arrowHead(end, 0f, amber, stroke)
                    }
                }
            }
            Box(Modifier.align(Alignment.CenterStart).centerAt(nounAt)) {
                ClauseCard(input.sideA(), if (shape == LensShape.Lens) amber else ink, Modifier.pop(time.eased(0)))
            }
            if (shape == LensShape.View || shape == LensShape.Source) {
                Box(Modifier.align(Alignment.CenterStart).centerAt(0.8f)) {
                    ClauseCard(input.sideB(), amber, Modifier.pop(time.eased(2)).pulsing(time.beat(2)))
                }
            }
        }
    }
}

private enum class LensShape { Lens, Aim, View, Fork, Source }

private fun lensCaption(kind: String): String = when (kind) {
    "regarding" -> "on this matter"
    "connected-with" -> "linked to this"
    "as-role" -> "in the role of this"
    "centred-on" -> "with this at the centre"
    "toward" -> "aimed at this"
    "against" -> "against this"
    "viewpoint" -> "as seen by them"
    "depending-on" -> "it depends on this"
    "by-agent" -> "done by this one"
    "according" -> "going by this"
    "based-on" -> "built on this"
    "through" -> "by way of this"
    "under" -> "under this one's care"
    else -> "about this"
}

// endregion

// region Voice: who does what to whom

/**
 * Who does it and who it is done to. Passive: the action goes from the doer to the other, and the
 * one it lands on turns to the grammar colour, the one the sentence speaks of; suffering passive: a
 * rain cloud over them. Causative: a push makes the other act; causative passive: the one pushed is
 * the one spoken of. Potential: a can-do badge; spontaneous: a thought rising by itself.
 *
 * Beats: 0 the people, 1 the action (or the push), 2 the landing, 3–4.5 the sentence.
 */
internal val VoiceScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 140.dp,
    caption = { input -> voiceCaption(input.param("voice") ?: "passive") }
) { time, input ->
    val voice = input.param("voice") ?: "passive"
    val amber = SceneTint.color
    val blue = StudyTint.Words.color
    val ink = MaterialTheme.colorScheme.outline
    // The names in the example: who は / が is about, and who に points at.
    val subject = input.nounBefore('は') ?: input.nounBefore('が')
    val other = input.nounBefore('に', skip = subject)
    // Where each name stands, and the grammar over the one it's about.
    val names: List<Pair<String?, Float>> = when (voice) {
        "passive" -> listOf(other to 0.18f, subject to 0.72f)
        "causative" -> listOf(subject to 0.14f, other to 0.48f)
        "causative-passive" -> listOf(other to 0.14f, subject to 0.48f)
        "potential" -> listOf(subject to 0.3f)
        "spontaneous" -> listOf(subject to 0.4f)
        else -> listOf(subject to 0.5f)
    }
    val tileAt = when (voice) {
        "passive" -> 0.72f
        "causative", "causative-passive" -> 0.48f
        "potential" -> 0.62f
        else -> 0.5f
    }
    Column(
        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 22.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.centerAt(tileAt)) {
            SceneTile(short(input.grammarLabel, 8), SceneTint, filled = true, fontSize = 15, modifier = Modifier.pop(time.eased(1)).pulsing(time.beat(2)))
        }
        Canvas(Modifier.fillMaxWidth().height(62.dp).graphicsLayer { alpha = time.eased(0) }) {
            val ground = size.height - 2.dp.toPx()
            val tall = size.height * 0.8f
            val y = ground - tall * 0.55f
            val stroke = 4.dp.toPx()
            val act = time.eased(1)
            val land = time.eased(2)
            fun arrow(from: Float, to: Float, progress: Float, color: Color) {
                drawPartOf(Path().apply { moveTo(from, y); lineTo(to, y) }, progress, color, stroke)
                if (progress >= 0.95f) arrowHead(Offset(to, y), 0f, color, stroke)
            }
            when (voice) {
                "suffering-passive" -> {
                    // Under a rain cloud: it happened to them, and they suffered it.
                    val x = size.width * 0.5f
                    person(Offset(x, ground), tall * 0.62f, lerp(blue, amber, land))
                    for ((dx, r) in listOf(-13f to 8f, 0f to 11f, 13f to 8f)) {
                        drawCircle(ink.copy(alpha = act), r.dp.toPx(), Offset(x + dx.dp.toPx(), 11.dp.toPx()))
                    }
                    if (act > 0f) for (i in 0..3) {
                        val fall = (time.now * 1.4f + i * 0.27f) % 1f
                        val dropX = x + (i - 1.5f) * 9.dp.toPx()
                        val dropY = 20.dp.toPx() + fall * 9.dp.toPx()
                        drawLine(blue.copy(alpha = act), Offset(dropX, dropY), Offset(dropX, dropY + 4.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                    }
                }
                "causative", "causative-passive" -> {
                    val boss = size.width * 0.14f
                    val doer = size.width * 0.48f + 5.dp.toPx() * act
                    person(Offset(boss, ground), tall, ink)
                    // A push from the one who makes it happen…
                    arrow(boss + 16.dp.toPx(), doer - 20.dp.toPx(), act, ink)
                    person(Offset(doer, ground), tall, if (voice == "causative-passive") lerp(blue, amber, land) else blue)
                    // …and the other does it.
                    arrow(doer + 20.dp.toPx(), size.width * 0.92f, land, amber)
                }
                "potential" -> {
                    person(Offset(size.width * 0.3f, ground), tall, blue)
                    // A can-do badge.
                    val c = Offset(size.width * 0.62f, y)
                    val r = 16.dp.toPx() * act
                    if (r > 0f) {
                        drawCircle(amber, r, c)
                        val tick = Path().apply {
                            moveTo(c.x - r * 0.45f, c.y + r * 0.02f)
                            lineTo(c.x - r * 0.1f, c.y + r * 0.38f)
                            lineTo(c.x + r * 0.5f, c.y - r * 0.35f)
                        }
                        drawPartOf(tick, land, Color.White, 3.dp.toPx())
                    }
                }
                "spontaneous" -> {
                    // A thought that rises by itself.
                    val x = size.width * 0.4f
                    person(Offset(x, ground), tall, blue)
                    for (i in 0..2) {
                        val shown = ((act * 3) - i).coerceIn(0f, 1f)
                        drawCircle(amber.copy(alpha = shown), (3 + 2 * i).dp.toPx(), Offset(x + (16 + 14 * i).dp.toPx(), ground - tall - (2 + 6 * i).dp.toPx() + 14.dp.toPx()))
                    }
                }
                else -> {
                    // The action goes one way; the sentence is told from the one it lands on.
                    val doer = size.width * 0.18f
                    val receiver = size.width * 0.72f
                    person(Offset(doer, ground), tall, ink)
                    arrow(doer + 20.dp.toPx(), receiver - 22.dp.toPx(), act, ink)
                    person(Offset(receiver, ground), tall, lerp(blue, amber, land))
                }
            }
        }
        Box(Modifier.fillMaxWidth().graphicsLayer { alpha = time.eased(0) }) {
            names.forEach { (name, at) ->
                if (name != null) {
                    Box(Modifier.centerAt(at)) {
                        SceneTile(short(name, 5), SceneTint, filled = false, fontSize = 14)
                    }
                }
            }
        }
    }
}

private fun voiceCaption(voice: String): String = when (voice) {
    "suffering-passive" -> "it happened to me, sadly"
    "causative" -> "made or let someone do it"
    "causative-passive" -> "made to do it"
    "potential" -> "able to do it"
    "spontaneous" -> "it comes to mind by itself"
    else -> "it was done to them"
}

// endregion
