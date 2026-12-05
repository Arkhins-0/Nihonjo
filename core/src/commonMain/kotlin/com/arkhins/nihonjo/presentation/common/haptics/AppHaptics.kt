package com.arkhins.nihonjo.presentation.common.haptics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract

/** Whether taps are felt (You > Vibration on touch). Read once, then kept here for every screen. */
class AppHaptics(private val appPreferences: PreferencesContract.AppPreferences) {

    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled

    init {
        CoroutineScope(Dispatchers.Main).launch { _enabled.value = appPreferences.hapticsEnabled.get() }
    }

    suspend fun setEnabled(value: Boolean) {
        _enabled.value = value
        appPreferences.hapticsEnabled.set(value)
    }
}

/** What a tap feels like. */
enum class Haptic {
    /** Picking something: a choice, a tab, a row. */
    Tick,

    /** Something done or right: an answer, Start, Got it. */
    Confirm,

    /** A wrong answer or "Again". */
    Reject
}

/** The phone's own vibrator where the platform has one (Android), else null. */
@Composable
internal expect fun rememberDeviceHaptic(): ((Haptic) -> Unit)?

/** A function that plays a [Haptic], or does nothing when vibration is off. */
@Composable
fun rememberHaptic(): (Haptic) -> Unit {
    val feedback = LocalHapticFeedback.current
    val device = rememberDeviceHaptic()
    val haptics = koinInject<AppHaptics>()
    val enabled by haptics.enabled.collectAsState()
    return remember(feedback, device, enabled) {
        { haptic ->
            if (enabled && device != null) device(haptic)
            else if (enabled) feedback.performHapticFeedback(
                when (haptic) {
                    Haptic.Tick -> HapticFeedbackType.SegmentTick
                    Haptic.Confirm -> HapticFeedbackType.Confirm
                    Haptic.Reject -> HapticFeedbackType.Reject
                }
            )
        }
    }
}
