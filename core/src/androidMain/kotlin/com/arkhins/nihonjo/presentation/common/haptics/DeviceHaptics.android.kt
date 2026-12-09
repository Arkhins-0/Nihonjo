package com.arkhins.nihonjo.presentation.common.haptics

import android.annotation.TargetApi
import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * The phone's vibrator. View haptics (performHapticFeedback) are skipped by many phones,
 * Xiaomi's among them, and their tick only exists from Android 14; the vibrator is felt
 * everywhere. From Android 12, where the vibrator has them, its crisp built-in clicks and
 * thuds are used; otherwise short pulses: a light tick for a tap, a firmer pulse for done,
 * a double buzz for wrong.
 */
@Composable
internal actual fun rememberDeviceHaptic(): ((feel: HapticFeel, scale: Float, touch: Boolean) -> Unit)? {
    val context = LocalContext.current
    return remember(context) {
        val vibrator = context.vibrator()?.takeIf { it.hasVibrator() } ?: return@remember null
        val player = DeviceHapticPlayer(vibrator)
        val play: (HapticFeel, Float, Boolean) -> Unit = { feel, scale, touch -> player.play(feel, scale, touch) }
        play
    }
}

private class DeviceHapticPlayer(private val vibrator: Vibrator) {

    private val amplitudeControl = vibrator.hasAmplitudeControl()

    /** Whether every built-in click this uses is there (Android 12 and up, on some phones). */
    private val primitives: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching {
                vibrator.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_CLICK,
                    VibrationEffect.Composition.PRIMITIVE_TICK,
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                    VibrationEffect.Composition.PRIMITIVE_THUD
                )
            }.getOrDefault(false)

    fun play(feel: HapticFeel, scale: Float, touch: Boolean) {
        if (scale <= 0f) return
        runCatching {
            val effect = if (primitives && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                composed(feel, scale)
            } else {
                oneShot(feel, scale)
            }
            if (touch && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // A tap follows the phone's own touch-vibration setting.
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                vibrator.vibrate(effect)
            }
        }
    }

    /** Built-in clicks; [scale] sets how strong each is (they top out at 1). */
    @TargetApi(Build.VERSION_CODES.S)
    private fun composed(feel: HapticFeel, scale: Float): VibrationEffect {
        val composition = VibrationEffect.startComposition()
        fun add(primitive: Int, strength: Float, delayMs: Int = 0) {
            composition.addPrimitive(primitive, (strength * scale).coerceIn(0.05f, 1f), delayMs)
        }
        when (feel) {
            HapticFeel.Tick -> add(VibrationEffect.Composition.PRIMITIVE_TICK, 0.6f)
            HapticFeel.Confirm -> add(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.65f)
            HapticFeel.Reject -> {
                add(VibrationEffect.Composition.PRIMITIVE_THUD, 0.6f)
                add(VibrationEffect.Composition.PRIMITIVE_THUD, 0.6f, 70)
            }
            HapticFeel.Success -> {
                add(VibrationEffect.Composition.PRIMITIVE_TICK, 0.5f)
                add(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.5f, 70)
                add(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.75f, 90)
            }
            HapticFeel.Step -> add(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.7f)
            HapticFeel.Stroke -> add(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.35f)
            HapticFeel.Long -> {
                add(VibrationEffect.Composition.PRIMITIVE_THUD, 0.8f)
                add(VibrationEffect.Composition.PRIMITIVE_THUD, 0.8f, 150)
                add(VibrationEffect.Composition.PRIMITIVE_THUD, 0.8f, 150)
            }
        }
        return composition.compose()
    }

    /**
     * Short pulses, felt on every phone (Xiaomi's included). [scale] sets the strength where the
     * vibrator can change it, and lengthens or shortens each pulse a little everywhere.
     */
    private fun oneShot(feel: HapticFeel, scale: Float): VibrationEffect {
        fun level(value: Int) =
            if (amplitudeControl) (value * scale).toInt().coerceIn(1, 255) else VibrationEffect.DEFAULT_AMPLITUDE
        fun ms(value: Long) = (value * (0.75f + 0.25f * scale)).toLong().coerceAtLeast(8)
        fun pulses(lengths: List<Long>, levels: List<Int>): VibrationEffect = VibrationEffect.createWaveform(
            lengths.mapIndexed { index, length -> if (index == 0) length else ms(length) }.toLongArray(),
            levels.map { if (it == 0) 0 else level(it) }.toIntArray(),
            -1
        )
        return when (feel) {
            HapticFeel.Tick -> VibrationEffect.createOneShot(ms(18), level(70))
            HapticFeel.Confirm -> VibrationEffect.createOneShot(ms(32), level(150))
            HapticFeel.Reject -> pulses(listOf(0L, 40L, 70L, 40L), listOf(0, 190, 0, 190))
            HapticFeel.Success -> pulses(listOf(0L, 25L, 60L, 30L, 60L, 45L), listOf(0, 110, 0, 160, 0, 220))
            HapticFeel.Step -> VibrationEffect.createOneShot(ms(24), level(110))
            HapticFeel.Stroke -> VibrationEffect.createOneShot(ms(14), level(90))
            HapticFeel.Long -> pulses(listOf(0L, 220L, 110L, 220L, 110L, 380L), listOf(0, 220, 0, 220, 0, 230))
        }
    }
}

private fun Context.vibrator(): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
