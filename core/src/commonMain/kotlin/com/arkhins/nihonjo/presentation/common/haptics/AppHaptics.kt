package com.arkhins.nihonjo.presentation.common.haptics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract

/**
 * How taps are felt (You > Vibration on touch): the strength, and which moments vibrate.
 * Read once, then kept here for every screen. Both belong to this device and are not synced.
 */
class AppHaptics(private val appPreferences: PreferencesContract.AppPreferences) {

    private val _strength = MutableStateFlow(HapticStrength.Normal)
    val strength: StateFlow<HapticStrength> = _strength

    private val _momentsOff = MutableStateFlow(emptySet<HapticMoment>())

    /** The moments switched off; every moment is on until switched off. */
    val momentsOff: StateFlow<Set<HapticMoment>> = _momentsOff

    init {
        CoroutineScope(Dispatchers.Main).launch {
            val saved = appPreferences.hapticsStrength.get()
            // Before the Haptics page there was one switch: off then means Off now.
            _strength.value = HapticStrength.entries.firstOrNull { it.name == saved }
                ?: if (appPreferences.hapticsEnabled.get()) HapticStrength.Normal else HapticStrength.Off
            _momentsOff.value = appPreferences.hapticsMomentsOff.get()
                .mapNotNull { name -> HapticMoment.entries.firstOrNull { it.name == name } }
                .toSet()
        }
    }

    suspend fun setStrength(value: HapticStrength) {
        _strength.value = value
        appPreferences.hapticsStrength.set(value.name)
        // Kept in step, so the old switch still says whether anything vibrates.
        appPreferences.hapticsEnabled.set(value != HapticStrength.Off)
    }

    suspend fun setMoment(moment: HapticMoment, on: Boolean) {
        val off = if (on) _momentsOff.value - moment else _momentsOff.value + moment
        _momentsOff.value = off
        appPreferences.hapticsMomentsOff.set(off.map { it.name })
    }
}

/** How strong every vibration is. [scale] multiplies the vibrator's strength; Off silences all. */
enum class HapticStrength(val label: String, val scale: Float) {
    Off("Off", 0f),
    Light("Light", 0.55f),
    Normal("Normal", 1f),
    Strong("Strong", 1.5f)
}

/** A kind of moment that vibrates, each with its own switch on the Haptics page. */
enum class HapticMoment(val title: String, val detail: String) {
    Taps("Taps", "Choices, tabs and buttons"),
    Answers("Right and wrong answers", "A soft tap when right, a buzz when wrong"),
    Strokes("Writing strokes", "Each stroke as it is checked"),
    Pages("Page turns and swipes", "Lesson pages, flashcards and pull to refresh"),
    Milestones("Finishing lessons and milestones", "Lessons, units, sessions and stamps"),
    LeagueAndTimers("League and timers", "Moving up in the league and a test's time running out")
}

/** What a vibration feels like on the phone; each [Haptic] plays one of these. */
enum class HapticFeel {
    /** A light tick. */
    Tick,

    /** A firm single pulse. */
    Confirm,

    /** A double buzz. */
    Reject,

    /** Rising pulses. */
    Success,

    /** A soft low knock, like a page turning. */
    Step,

    /** A short, soft tap. */
    Stroke,

    /** Three long, heavy buzzes. */
    Long
}

/** What a moment feels like, and which switch ([moment]) it belongs to. */
enum class Haptic(val feel: HapticFeel, val moment: HapticMoment) {
    /** Picking something: a choice, a tab, a row. */
    Tick(HapticFeel.Tick, HapticMoment.Taps),

    /** A big button: Start, Finish, Continue. */
    Press(HapticFeel.Confirm, HapticMoment.Taps),

    /** A right answer, or Good / Got it. */
    Confirm(HapticFeel.Confirm, HapticMoment.Answers),

    /** A wrong answer or "Again". */
    Reject(HapticFeel.Reject, HapticMoment.Answers),

    /** A right stroke in writing practice. */
    Stroke(HapticFeel.Stroke, HapticMoment.Strokes),

    /** A wrong stroke in writing practice. */
    StrokeWrong(HapticFeel.Reject, HapticMoment.Strokes),

    /** A lesson page turning, a swipe crossing its line, pull to refresh let go. */
    Step(HapticFeel.Step, HapticMoment.Pages),

    /** A lesson, unit or session done; a new stamp. */
    Success(HapticFeel.Success, HapticMoment.Milestones),

    /** Moving up in the league. */
    RankUp(HapticFeel.Success, HapticMoment.LeagueAndTimers),

    /** A test's time running out. */
    TimeUp(HapticFeel.Long, HapticMoment.LeagueAndTimers)
}

/**
 * The phone's own vibrator where the platform has one (Android), else null. The function plays
 * a feel at a strength scale (above 0; see [HapticStrength.scale]) and whether it is a touch.
 */
@Composable
internal expect fun rememberDeviceHaptic(): ((feel: HapticFeel, scale: Float, touch: Boolean) -> Unit)?

/** A function that plays a [Haptic], or does nothing when vibration or its moment is off. */
@Composable
fun rememberHaptic(): (Haptic) -> Unit {
    val feedback = LocalHapticFeedback.current
    val device = rememberDeviceHaptic()
    val haptics = koinInject<AppHaptics>()
    val strength by haptics.strength.collectAsState()
    val momentsOff by haptics.momentsOff.collectAsState()
    return remember(feedback, device, strength, momentsOff) {
        { haptic ->
            if (strength != HapticStrength.Off && haptic.moment !in momentsOff) {
                play(feedback, device, haptic, strength)
            }
        }
    }
}

/**
 * For the "Feel it" buttons: plays a [Haptic] at a given strength, whatever its moment's switch.
 * Off plays nothing.
 */
@Composable
fun rememberHapticPreview(): (Haptic, HapticStrength) -> Unit {
    val feedback = LocalHapticFeedback.current
    val device = rememberDeviceHaptic()
    return remember(feedback, device) {
        { haptic, strength -> if (strength != HapticStrength.Off) play(feedback, device, haptic, strength) }
    }
}

private fun play(
    feedback: HapticFeedback,
    device: ((HapticFeel, Float, Boolean) -> Unit)?,
    haptic: Haptic,
    strength: HapticStrength
) {
    if (device != null) {
        // Taps follow the phone's own touch-vibration setting.
        device(haptic.feel, strength.scale, haptic.moment == HapticMoment.Taps)
    } else {
        feedback.performHapticFeedback(
            when (haptic.feel) {
                HapticFeel.Tick, HapticFeel.Step, HapticFeel.Stroke -> HapticFeedbackType.SegmentTick
                HapticFeel.Confirm, HapticFeel.Success -> HapticFeedbackType.Confirm
                HapticFeel.Reject -> HapticFeedbackType.Reject
                HapticFeel.Long -> HapticFeedbackType.LongPress
            }
        )
    }
}
