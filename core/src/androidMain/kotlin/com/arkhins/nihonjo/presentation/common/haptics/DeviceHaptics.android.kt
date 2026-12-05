package com.arkhins.nihonjo.presentation.common.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Short pulses on the phone's vibrator. View haptics (performHapticFeedback) are skipped by
 * many phones, Xiaomi's among them, and their tick only exists from Android 14; the vibrator
 * is felt everywhere. A light tick for a tap, a firmer pulse for done, a double buzz for wrong.
 */
@Composable
internal actual fun rememberDeviceHaptic(): ((Haptic) -> Unit)? {
    val context = LocalContext.current
    return remember(context) {
        val vibrator = context.vibrator()?.takeIf { it.hasVibrator() } ?: return@remember null
        val amplitude = vibrator.hasAmplitudeControl()
        fun level(value: Int) = if (amplitude) value else VibrationEffect.DEFAULT_AMPLITUDE
        val tick = VibrationEffect.createOneShot(18, level(70))
        val confirm = VibrationEffect.createOneShot(32, level(150))
        val reject = VibrationEffect.createWaveform(
            longArrayOf(0, 40, 70, 40),
            intArrayOf(0, level(190), 0, level(190)),
            -1
        )
        val play: (Haptic) -> Unit = { haptic ->
            runCatching {
                vibrator.vibrate(
                    when (haptic) {
                        Haptic.Tick -> tick
                        Haptic.Confirm -> confirm
                        Haptic.Reject -> reject
                    }
                )
            }
        }
        play
    }
}

private fun Context.vibrator(): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
