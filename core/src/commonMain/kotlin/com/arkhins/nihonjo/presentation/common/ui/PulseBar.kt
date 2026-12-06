package com.arkhins.nihonjo.presentation.common.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * A row of rounded bars that bounce like a voice while [active], and settle into short quiet bars
 * when it stops. Fills the width it is given.
 */
@Composable
fun PulseBar(active: Boolean, color: Color, modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val level by animateFloatAsState(if (active) 1f else 0f, tween(if (reduced) 0 else 300), label = "pulse")
    var time by remember { mutableFloatStateOf(0f) }
    // The clock runs only while the bars move; nothing animates once they are quiet.
    val moving = !reduced && (active || level > 0f)
    LaunchedEffect(moving) {
        if (!moving) return@LaunchedEffect
        var last = -1L
        while (true) withFrameNanos { now ->
            if (last >= 0) time += (now - last) / 1_000_000_000f
            last = now
        }
    }
    val quiet = MaterialTheme.colorScheme.surfaceContainerHigh
    Canvas(modifier.fillMaxWidth().height(18.dp)) {
        val bar = 3.dp.toPx()
        val gap = 3.dp.toPx()
        val count = max(1, ((size.width + gap) / (bar + gap)).toInt())
        // Centre the bars in the width.
        val start = (size.width - (count * bar + (count - 1) * gap)) / 2f
        val low = 4.dp.toPx()
        val high = size.height
        for (i in 0 until count) {
            val x = if (count == 1) 0.5f else i / (count - 1f)
            // Lower at both ends, fullest in the middle.
            val taper = sin(PI * x).toFloat().coerceAtLeast(0f).pow(0.6f)
            val a = 0.5f + 0.5f * sin(time * 7.1f + i * 0.55f)
            val b = 0.5f + 0.5f * sin(time * 10.3f - i * 0.31f)
            val wave = (0.25f + 0.75f * (0.6f * a + 0.4f * b)) * (0.35f + 0.65f * taper)
            val amount = wave * level
            val h = low + (high - low) * amount
            val tint = lerp(quiet, color.copy(alpha = 0.45f + 0.55f * wave), level)
            drawRoundRect(
                color = tint,
                topLeft = Offset(start + i * (bar + gap), (size.height - h) / 2f),
                size = Size(bar, h),
                cornerRadius = CornerRadius(bar / 2f)
            )
        }
    }
}
