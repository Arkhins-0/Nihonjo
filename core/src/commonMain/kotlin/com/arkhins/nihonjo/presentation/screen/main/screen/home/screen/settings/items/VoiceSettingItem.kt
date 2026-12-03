package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.core.speech.SpeechRate
import com.arkhins.nihonjo.core.speech.speakTextOfWord
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsSwitchRow
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsTextButton

/**
 * The Japanese voice: whether the phone has one, how fast it speaks, and whether practice
 * plays words by itself. Nothing is shown where there is no voice at all (desktop).
 */
class VoiceSettingItem(
    private val speech: JapaneseSpeech,
    private val appPreferences: PreferencesContract.AppPreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var slow: MutableState<Boolean>
    private lateinit var autoPlay: MutableState<Boolean>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        slow = mutableStateOf(appPreferences.speechRate.get() == SpeechRate.Slow)
        autoPlay = mutableStateOf(appPreferences.speechAutoPlay.get())

        snapshotFlow { slow.value }
            .drop(1)
            .onEach { appPreferences.speechRate.set(if (it) SpeechRate.Slow else SpeechRate.Normal) }
            .launchIn(coroutineScope)

        snapshotFlow { autoPlay.value }
            .drop(1)
            .onEach { appPreferences.speechAutoPlay.set(it) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        LaunchedEffect(Unit) { speech.refresh() }

        when (speech.availability.collectAsState().value) {
            SpeechAvailability.Unavailable -> Unit

            SpeechAvailability.NeedsInstall -> SettingsTextButton(
                title = "Japanese voice",
                subtitle = "Install the Japanese voice to listen to words and sentences",
                glyph = "声",
                onClick = { speech.installVoice() }
            )

            SpeechAvailability.Ready -> {
                SettingsTextButton(
                    title = "Japanese voice",
                    subtitle = "Ready. Tap to hear it",
                    glyph = "声",
                    onClick = { speech.toggle(Sample) }
                )
                SettingsSwitchRow(
                    title = "Speak slowly",
                    message = if (slow.value) "The voice speaks at three quarters of its speed" else "The voice speaks at its normal speed",
                    isEnabled = slow.value,
                    onToggled = { slow.value = !slow.value },
                    glyph = "遅"
                )
                SettingsSwitchRow(
                    title = "Play words in practice",
                    message = if (autoPlay.value) "A word is said when its answer shows" else "Words are said only when you tap ▶",
                    isEnabled = autoPlay.value,
                    onToggled = { autoPlay.value = !autoPlay.value },
                    glyph = "聞"
                )
            }
        }
    }

    private companion object {
        val Sample = speakTextOfWord(kana = "こんにちは。にほんごのこえです。", written = "こんにちは。日本語の声です。")
    }

}
