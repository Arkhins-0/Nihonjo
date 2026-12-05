package com.arkhins.nihonjo.presentation.common.editorial

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * A burst of colour for a finish: bits in the study colours shoot out from a point, spin, fall
 * and fade, like confetti from a popper. Draws over whatever is under it and takes no touches.
 * It plays once when it first shows; [key] plays it again when it changes. [waves] fires that
 * many bursts a moment apart, so a bigger finish gets a bigger burst.
 *
 * [originX] and [originY] place the popper as a share of the width and height.
 */
@Composable
fun ColorBurst(
    modifier: Modifier = Modifier,
    key: Any = Unit,
    originX: Float = 0.5f,
    originY: Float = 0.32f,
    pieces: Int = 90,
    waves: Int = 1,
    colors: List<Color> = BurstColors
) {
    val waveDelay = 0.16f
    val pieceList = remember(key) {
        val random = Random(key.hashCode() + 7)
        List(pieces * waves) { i ->
            val angle = random.nextDouble(0.0, 2 * PI)
            // Most go up and out; gravity brings them down.
            val speed = random.nextDouble(0.55, 1.25).toFloat()
            BurstPiece(
                vx = (cos(angle) * speed).toFloat(),
                vy = (sin(angle) * speed).toFloat() - 0.9f,
                spin = random.nextDouble(-900.0, 900.0).toFloat(),
                startAngle = random.nextDouble(0.0, 360.0).toFloat(),
                width = random.nextDouble(6.0, 12.0).toFloat(),
                height = random.nextDouble(10.0, 18.0).toFloat(),
                round = random.nextInt(4) == 0,
                color = colors[random.nextInt(colors.size)],
                delay = (i / pieces) * waveDelay + random.nextDouble(0.0, 0.05).toFloat()
            )
        }
    }
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 2600 + (waves - 1) * 400, easing = LinearEasing))
    }

    Canvas(modifier.fillMaxSize()) {
        val total = progress.value
        if (total <= 0f || total >= 1f) return@Canvas
        val reach = size.minDimension * 0.62f
        val origin = Offset(size.width * originX, size.height * originY)
        val density = this.density
        pieceList.forEach { piece ->
            // Each piece's own time, 0 to 1 after its delay.
            val t = ((total - piece.delay) / (1f - piece.delay)).coerceIn(0f, 1f)
            if (t <= 0f || t >= 1f) return@forEach
            // Fast out, then slowed by the air, then pulled down.
            val drag = 1f - (1f - t) * (1f - t)
            val x = origin.x + piece.vx * reach * drag
            val y = origin.y + piece.vy * reach * drag + 1.4f * reach * t * t
            val alpha = if (t < 0.7f) 1f else (1f - t) / 0.3f
            val w = piece.width * density * 0.6f
            val h = piece.height * density * 0.6f
            rotate(piece.startAngle + piece.spin * t, Offset(x, y)) {
                if (piece.round) {
                    drawCircle(piece.color.copy(alpha = alpha), radius = w * 0.55f, center = Offset(x, y))
                } else {
                    drawRoundRect(
                        color = piece.color.copy(alpha = alpha),
                        topLeft = Offset(x - w / 2, y - h / 2),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(w * 0.3f)
                    )
                }
            }
        }
    }
}

private class BurstPiece(
    val vx: Float,
    val vy: Float,
    val spin: Float,
    val startAngle: Float,
    val width: Float,
    val height: Float,
    val round: Boolean,
    val color: Color,
    val delay: Float
)

/** The study colours, bright, plus a warm white that shows on the green and red pages. */
val BurstColors: List<Color> = listOf(
    StudyTint.Kanji.light, StudyTint.Words.light, StudyTint.Sentences.light, StudyTint.Grammar.light,
    StudyTint.Dialogue.light, StudyTint.Skill.light, Color(0xFFFFD84D), Color(0xFFFFF4E8)
)
