package com.arkhins.nihonjo.presentation.screen.main.screen.practice_common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import kotlin.math.abs

/**
 * A revealed flashcard can be swiped: left for Again, right for Good. The card follows the
 * finger and tilts; past the threshold it flies off and the answer is given, with a tick as
 * the threshold is crossed. Short of it, the card springs back. The buttons still work.
 */
fun Modifier.swipeToAnswer(
    enabled: Boolean,
    onAgain: () -> Unit,
    onGood: () -> Unit
): Modifier = composed {
    if (!enabled) return@composed this
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    val threshold = with(LocalDensity.current) { 110.dp.toPx() }
    // Whether the drag is past the threshold, kept across recompositions.
    val crossed = remember { booleanArrayOf(false) }
    // While a card flies off, a new drag is ignored, so it can't cancel the answer.
    val flying = remember { booleanArrayOf(false) }
    val tap by rememberUpdatedState(haptic)
    val again by rememberUpdatedState(onAgain)
    val good by rememberUpdatedState(onGood)
    this
        .graphicsLayer {
            translationX = offset.value
            rotationZ = offset.value / 40f
            alpha = 1f - (abs(offset.value) / (threshold * 4)).coerceAtMost(0.5f)
        }
        .pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    val value = offset.value
                    crossed[0] = false
                    when {
                        // A drag while the last card flies off: that card's answer is already on its way.
                        flying[0] -> Unit
                        abs(value) >= threshold -> {
                            flying[0] = true
                            scope.launch {
                                offset.animateTo(if (value > 0) size.width * 1.2f else -size.width * 1.2f, tween(160))
                                flying[0] = false
                                if (value > 0) good() else again()
                                offset.snapTo(0f)
                            }
                        }
                        else -> scope.launch { offset.animateTo(0f, tween(180)) }
                    }
                },
                onDragCancel = { if (!flying[0]) scope.launch { offset.animateTo(0f) }; crossed[0] = false }
            ) { change, amount ->
                change.consume()
                if (flying[0]) return@detectHorizontalDragGestures
                scope.launch { offset.snapTo(offset.value + amount) }
                val past = abs(offset.value + amount) >= threshold
                if (past != crossed[0]) {
                    crossed[0] = past
                    if (past) tap(if (offset.value < 0) Haptic.Reject else Haptic.Tick)
                }
            }
        }
}
