package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.core.speech.SpeakText
import com.arkhins.nihonjo.core.speech.SpeechRate
import com.arkhins.nihonjo.core.speech.SpeechVoices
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
    private lateinit var voices: MutableState<SpeechVoices>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        slow = mutableStateOf(appPreferences.speechRate.get() == SpeechRate.Slow)
        autoPlay = mutableStateOf(appPreferences.speechAutoPlay.get())
        // Kept by the picker itself, before it plays the sample in the new voice.
        voices = mutableStateOf(appPreferences.speechVoices.get())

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
                glyph = "音",
                onClick = { speech.installVoice() }
            )

            SpeechAvailability.Ready -> {
                SettingsTextButton(
                    title = "Japanese voice",
                    subtitle = "Ready. Tap to hear it",
                    glyph = "音",
                    onClick = { speech.toggle(Sample) }
                )
                VoicePicker()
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

    /**
     * The women's and the men's voice, each a row that goes on to the phone's next voice and says
     * a sample in it, and Google's online voices where the phone has them.
     */
    @Composable
    private fun VoicePicker() {
        val choices = speech.voiceChoices.collectAsState().value
        val scope = rememberCoroutineScope()

        @Composable
        fun pickRow(woman: Boolean) {
            val ids = choices.filter { it.woman == woman }.map { it.id }
            if (ids.size < 2) return
            val picked = (if (woman) voices.value.woman else voices.value.man)?.takeIf { it in ids } ?: ids.first()
            val index = ids.indexOf(picked)
            SettingsTextButton(
                title = if (woman) "Women's voice" else "Men's voice",
                subtitle = (if (woman) "Hana and Yui" else "Ren and Sota") + " speak in it. Tap to hear the next one",
                glyph = if (woman) "女" else "男",
                value = "Voice ${'A' + index}",
                onClick = {
                    val next = ids[(index + 1) % ids.size]
                    voices.value = if (woman) voices.value.copy(woman = next) else voices.value.copy(man = next)
                    scope.launch {
                        speech.chooseVoices(voices.value)
                        speech.speak(if (woman) WomanSample else ManSample)
                    }
                }
            )
        }

        pickRow(woman = true)
        pickRow(woman = false)
        if (choices.any { it.hasOnline }) {
            SettingsSwitchRow(
                title = "Google's online voices",
                message = if (voices.value.online) "Clearer voices while there is internet; the phone's own without it"
                else "The voices on the phone, which work without internet",
                isEnabled = voices.value.online,
                onToggled = {
                    voices.value = voices.value.copy(online = !voices.value.online)
                    scope.launch {
                        speech.chooseVoices(voices.value)
                        speech.speak(WomanSample)
                    }
                },
                glyph = "網"
            )
        }
    }

    private companion object {
        val Sample = speakTextOfWord(kana = "こんにちは。にほんごのこえです。", written = "こんにちは。日本語の声です。")
        val WomanSample = SpeakText(kana = "こんにちは。はなです。", display = "こんにちは。花です。", voices = listOf("F"))
        val ManSample = SpeakText(kana = "こんにちは。れんです。", display = "こんにちは。蓮です。", voices = listOf("M"))
    }

}
