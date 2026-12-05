package com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin
import com.arkhins.nihonjo.core.course.GrammarScene
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily

// region Morph: an ending changing

/**
 * One word changing its ending: the part that stays holds still while the old ending lifts out
 * and the new one drops in, with the change written small under it (ます → ません). A chain
 * (書く → 書いて → 書いてください) changes step by step.
 */
internal fun morphScene(scene: GrammarScene?): SceneSpec {
    val steps = scene?.paramList("to")?.size?.coerceAtLeast(1) ?: 1
    val landing = 1f + steps
    return SceneSpec(
        beats = landing + 2f,
        landing = landing,
        sentenceFrom = landing,
        sentenceTo = landing + 1.5f,
        stageHeight = 130.dp
    ) { time, input ->
        val from = input.scene?.param("from")?.let(::clean)
        val to = input.scene?.paramList("to")?.map(::clean)?.filter { it.isNotEmpty() }.orEmpty()
        if (from.isNullOrEmpty() || to.isEmpty()) {
            BuildScene.stage(this, time, input)
            return@SceneSpec
        }
        val chain = listOf(from) + to
        val wordStyle = MaterialTheme.typography.headlineMedium.copy(
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp
        )
        val color = SceneTint.color
        val ink = MaterialTheme.colorScheme.onSurface

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (time.now < 1f) {
                Text(chain[0], style = wordStyle, color = ink, modifier = Modifier.appear(time.eased(0)))
                Text(" ", fontSize = 14.sp)
                return@Column
            }
            val step = floor(time.now).toInt().coerceIn(1, chain.size - 1)
            val t = time.eased(step)
            val before = chain[step - 1]
            val after = chain[step]
            val stem = morphStem(before, after)
            val old = before.drop(stem.length)
            val new = after.drop(stem.length)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(stem, style = wordStyle, color = ink)
                Box(contentAlignment = Alignment.BottomStart) {
                    Text(
                        text = old,
                        style = wordStyle,
                        color = ink,
                        modifier = Modifier.graphicsLayer {
                            alpha = 1f - t
                            translationY = -t * 26.dp.toPx()
                        }
                    )
                    Text(
                        text = new,
                        style = wordStyle,
                        color = color,
                        modifier = Modifier.graphicsLayer {
                            alpha = t
                            translationY = (1f - t) * 26.dp.toPx()
                        }.background(SceneTint.soft.copy(alpha = t), RoundedCornerShape(6.dp))
                    )
                }
            }
            val caption = when {
                old.isEmpty() -> "+ $new"
                new.isEmpty() -> "− $old"
                old.length + new.length <= 12 -> "$old → $new"
                else -> ""
            }
            Text(
                text = caption.ifEmpty { " " },
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = MaterialTheme.japaneseFontFamily,
                color = color,
                modifier = Modifier.graphicsLayer { alpha = t }
                    .background(SceneTint.soft, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

/**
 * The part of [before] that stays when it becomes [after]: their shared start, but never cutting
 * into an ending that changes as a whole (先生です → 先生ではありません keeps 先生, not 先生で).
 */
internal fun morphStem(before: String, after: String): String {
    val shared = before.commonPrefixWith(after)
    val unit = WholeEndings.firstOrNull { ending ->
        before.endsWith(ending) && before.length - ending.length < shared.length
    } ?: return shared
    return before.dropLast(unit.length).take(shared.length)
}

/** Endings that change as one piece, longest first. */
private val WholeEndings = listOf("でした", "ました", "ません", "です", "ます", "だった", "ない", "では", "じゃ", "だ")
    .sortedByDescending { it.length }

// endregion

// region Particle: what a particle does

/**
 * What a particle does, in one of three shapes: an arrow (を, に/へ to a place, で as a means,
 * から from), a frame (で as the place, に as a time, に where something is), or a pair joined
 * (と with, と / や / か between nouns, から〜まで from one to the other).
 *
 * Beats: 0 the first word, 1 the arrow, frame or join with the particle, 2 the rest, 3–4.5 the sentence.
 */
internal val ParticleScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 130.dp
) { time, input ->
    val at = input.markedIndex
    val noun = if (at >= 0) input.wordBefore(at) else null
    if (at < 0 || noun == null) {
        BuildScene.stage(this, time, input)
        return@SceneSpec
    }
    val particle = clean(input.pieces[at].text)
    val next = input.wordAfter(at)
    val first = input.firstWordBefore(at)
    val stage = Modifier.align(Alignment.Center).fillMaxWidth().padding(top = 8.dp)

    when (val role = input.param("role") ?: "object") {
        "place", "existence", "time" -> FrameShape(
            time = time,
            label = noun,
            particle = particle,
            inside = next,
            round = role == "time",
            modifier = stage
        )
        "with", "and", "or" -> JoinShape(
            time = time,
            a = if (role == "with") first ?: "私" else noun,
            b = if (role == "with") noun else next ?: "…",
            particle = particle,
            together = role == "with",
            alternate = role == "or",
            modifier = stage
        )
        "from-to" -> {
            val second = input.nextMarked(at)
            val end = if (second >= 0) input.wordBefore(second) else next
            TrackShape(time, noun, end ?: "…", particle, second.takeIf { it >= 0 }?.let { clean(input.pieces[it].text) }, stage)
        }
        else -> {
            // An arrow: what the particle points from and to.
            val (left, right, reversed) = when (role) {
                // を: the action lands on the thing.
                "object" -> Triple(noun, next ?: "…", true)
                // で as a means: the tool makes the action happen.
                "means" -> Triple(noun, next ?: "…", false)
                // から / に from a person: it comes from them.
                "source" -> Triple(noun, first ?: "私", false)
                // に / へ: to a place or a person.
                else -> Triple(first ?: "私", noun, false)
            }
            ArrowShape(time, left, right, particle, reversed, markLeft = role in setOf("object", "means", "source"), modifier = stage)
        }
    }
}

@Composable
private fun ArrowShape(
    time: SceneTime,
    left: String,
    right: String,
    particle: String,
    reversed: Boolean,
    markLeft: Boolean,
    modifier: Modifier
) {
    val color = SceneTint.color
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        // The word the particle marks is the outlined one; the other is plain.
        val hit = if (reversed) pulse(time.beat(2)) else 1f
        SceneTile(
            text = short(left, 6),
            tint = SceneTint,
            filled = false,
            fontSize = if (markLeft) 20 else 17,
            modifier = Modifier.pop(time.eased(0)).graphicsLayer { scaleX *= hit; scaleY *= hit }
        )
        SceneArrow(
            progress = time.eased(1),
            color = color,
            reversed = reversed,
            modifier = Modifier.padding(bottom = 10.dp)
        ) { SceneTile(particle, SceneTint, filled = true, fontSize = 18) }
        val arrive = if (!reversed) pulse(time.beat(2)) else 1f
        SceneTile(
            text = short(right, 6),
            tint = SceneTint,
            filled = false,
            fontSize = if (markLeft) 17 else 20,
            modifier = Modifier.pop(if (reversed) time.eased(0) else time.eased(1)).graphicsLayer { scaleX *= arrive; scaleY *= arrive }
        )
    }
}

@Composable
private fun FrameShape(
    time: SceneTime,
    label: String,
    particle: String,
    inside: String?,
    round: Boolean,
    modifier: Modifier
) {
    val color = SceneTint.color
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)
    ) {
        val drawn = time.eased(1)
        // The place (or time) as a frame with its name and the particle on its edge.
        Box(
            modifier = Modifier.widthIn(min = 150.dp).height(96.dp)
                .graphicsLayer { alpha = time.eased(0) }
                .border(2.5.dp, color.copy(alpha = 0.25f + 0.75f * drawn), if (round) CircleShape else RoundedCornerShape(20.dp))
                .background(SceneTint.soft.copy(alpha = 0.6f * drawn), if (round) CircleShape else RoundedCornerShape(20.dp))
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = short(label, 6),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SceneTile(particle, SceneTint, filled = true, fontSize = 14, modifier = Modifier.pop(drawn))
            }
            if (inside != null) {
                SceneTile(
                    text = short(inside, 6),
                    tint = SceneTint,
                    filled = false,
                    fontSize = 17,
                    modifier = Modifier.align(Alignment.BottomCenter).appear(time.eased(2), rise = -20f)
                )
            }
        }
    }
}

@Composable
private fun JoinShape(
    time: SceneTime,
    a: String,
    b: String,
    particle: String,
    together: Boolean,
    alternate: Boolean,
    modifier: Modifier
) {
    // と "with": the two come together and go on side by side.
    val close = if (together) time.eased(1) else 1f
    val walk = if (together) time.eased(2) * 18f else 0f
    Row(
        modifier = modifier.graphicsLayer { translationX = walk.dp.toPx() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        // か "or": one then the other is picked.
        val pickA = if (alternate) 1f - 0.5f * sin(PI.toFloat() * time.beat(2)) else 1f
        val pickB = if (alternate) 0.5f + 0.5f * sin(PI.toFloat() * time.beat(2)) else 1f
        SceneTile(
            text = short(a, 6),
            tint = SceneTint,
            filled = false,
            fontSize = 19,
            modifier = Modifier.pop(time.eased(0))
                .graphicsLayer { translationX = (1f - close) * -26.dp.toPx(); alpha *= pickA }
        )
        SceneTile(particle, SceneTint, filled = true, fontSize = 18, modifier = Modifier.pop(time.eased(1)))
        SceneTile(
            text = short(b, 6),
            tint = SceneTint,
            filled = false,
            fontSize = 19,
            modifier = Modifier.pop(time.eased(if (together) 0 else 1))
                .graphicsLayer { translationX = (1f - close) * 26.dp.toPx(); alpha *= pickB }
        )
    }
}

@Composable
private fun TrackShape(
    time: SceneTime,
    start: String,
    end: String,
    from: String,
    to: String?,
    modifier: Modifier
) {
    val color = SceneTint.color
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SceneTile(from, SceneTint, filled = true, fontSize = 15, modifier = Modifier.pop(time.eased(1)))
            SceneTile(short(start, 6), SceneTint, filled = false, fontSize = 18, modifier = Modifier.pop(time.eased(0)))
        }
        // A dot runs along the track from the start to the end.
        Canvas(Modifier.size(width = 70.dp, height = 40.dp)) {
            val y = size.height - 18.dp.toPx()
            val run = time.eased(2)
            drawLine(color.copy(alpha = 0.3f * time.eased(1)), Offset(0f, y), Offset(size.width, y), 3.dp.toPx())
            drawLine(color, Offset(0f, y), Offset(size.width * run, y), 3.dp.toPx())
            if (time.now >= 1f) drawCircle(color, 6.dp.toPx(), Offset(size.width * run, y))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (to != null) SceneTile(to, SceneTint, filled = true, fontSize = 15, modifier = Modifier.pop(time.eased(2)))
            SceneTile(short(end, 6), SceneTint, filled = false, fontSize = 18, modifier = Modifier.pop(time.eased(1)))
        }
    }
}

// endregion
