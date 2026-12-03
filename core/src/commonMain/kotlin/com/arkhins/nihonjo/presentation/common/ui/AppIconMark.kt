package com.arkhins.nihonjo.presentation.common.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

// The Nihonjo app icon (site/assets/img/icon.svg, from preview_assets/make_app_icon.py),
// in its own 1024-unit space: a gradient square (rose, or the beta / alpha colour), three brush strokes and a sparkle.
private val IconStrokes = listOf(
    "M31.01,33c0.88,0.88,2.75,1.82,5.25,1.75c8.62-0.25,20-2.12,29.5-4.25c1.51-0.34,4.62-0.88,6.62-0.5",
    "M49.76,17.62c0.88,1,1.82,3.26,1.38,5.25c-3.75,16.75-6.25,38.13-5.13,53.63c0.41,5.7,1.88,10.88,3.38,13.62",
    "M65.63,44.12c0.75,1.12,1.16,4.39,0.5,6.12c-4.62,12.26-11.24,23.76-25.37,35.76c-6.86,5.83-15.88,3.75-16.25-8.38" +
            "c-0.34-10.87,13.38-23.12,32.38-26.74c12.42-2.37,27,1.38,30.5,12.75c4.05,13.18-3.76,26.37-20.88,30.49"
)
private const val SparklePath =
    "M786.00,170.00 Q796.56,225.44 852.00,236.00 Q796.56,246.56 786.00,302.00 Q775.44,246.56 720.00,236.00 Q775.44,225.44 786.00,170.00 Z"
/** The icon's gradient for each channel, the same as the launcher icons in app/src/main/res/drawable. */
enum class AppIconChannel(val gradientStart: Color, val gradientEnd: Color) {
    Stable(Color(0xFFD7263D), Color(0xFFFF6B5B)),
    Beta(Color(0xFFF25C05), Color(0xFFFFC23D)),
    Alpha(Color(0xFF2563FF), Color(0xFF3CC8FF))
}

/** Which build this is (stable, beta or alpha), so the drawn icon matches the launcher icon. */
@Composable
expect fun currentAppIconChannel(): AppIconChannel

private val IconInk = Color(0xFFFFF2EF)

// The website's timing: each stroke draws in 0.42 s, one every 0.3 s, then the sparkle.
private const val StrokeSeconds = 0.42f
private const val StrokeGap = 0.3f
private const val StartDelay = 0.1f
private const val SparkleSeconds = 0.3f
private val TotalSeconds = StartDelay + StrokeGap * (IconStrokes.size - 1) + StrokeSeconds + SparkleSeconds
private val StrokeEasing = CubicBezierEasing(0.5f, 0f, 0.3f, 1f)

/**
 * The app icon, drawn rather than loaded so its strokes can animate like on the website.
 * It draws itself in once when shown and again on every tap; a long press goes to [onLongClick].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppIconMark(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null
) {
    val strokes = remember { IconStrokes.map { PathParser().parsePathString(it).toPath() } }
    val sparkle = remember { PathParser().parsePathString(SparklePath).toPath() }
    val time = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val channel = currentAppIconChannel()

    fun play() = scope.launch {
        time.snapTo(0f)
        time.animateTo(TotalSeconds, tween((TotalSeconds * 1000).toInt(), easing = LinearEasing))
    }
    LaunchedEffect(Unit) { play() }

    Canvas(
        modifier = modifier.size(size)
            .clip(RoundedCornerShape(size * (230f / 1024f)))
            .combinedClickable(
                onClick = { play(); onClick() },
                onLongClick = onLongClick?.let { long ->
                    { haptics.performHapticFeedback(HapticFeedbackType.LongPress); long() }
                }
            )
            .semantics { contentDescription = "Nihonjo" }
    ) {
        val unit = this.size.width / 1024f
        val t = time.value
        scale(unit, unit, pivot = Offset.Zero) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(channel.gradientStart, channel.gradientEnd),
                    start = Offset(150f, 150f),
                    end = Offset(874f, 874f)
                ),
                size = androidx.compose.ui.geometry.Size(1024f, 1024f),
                cornerRadius = CornerRadius(230f)
            )
            // The strokes sit in the icon's own 109-unit glyph space, centred on the square.
            withTransform({
                translate(512f, 524f)
                scale(6.4220f, 6.4220f, pivot = Offset.Zero)
                translate(-54.5f, -54.5f)
            }) {
                strokes.forEachIndexed { index, path ->
                    val local = ((t - StartDelay - index * StrokeGap) / StrokeSeconds).coerceIn(0f, 1f)
                    // Not drawn before its turn: a zero-length stroke would still show its round cap.
                    if (local <= 0f) return@forEachIndexed
                    val drawn = if (local >= 1f) path else Path().also { segment ->
                        val measure = PathMeasure().apply { setPath(path, false) }
                        measure.getSegment(0f, measure.length * StrokeEasing.transform(local), segment, true)
                    }
                    drawPath(
                        path = drawn,
                        color = IconInk,
                        style = Stroke(width = 11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
            // The sparkle pops in once the last stroke is down.
            val sparkleStart = TotalSeconds - SparkleSeconds
            val pop = ((t - sparkleStart) / SparkleSeconds).coerceIn(0f, 1f)
            if (pop > 0f) {
                scale(StrokeEasing.transform(pop), pivot = Offset(786f, 236f)) {
                    drawPath(sparkle, color = IconInk)
                }
            }
        }
    }
}
