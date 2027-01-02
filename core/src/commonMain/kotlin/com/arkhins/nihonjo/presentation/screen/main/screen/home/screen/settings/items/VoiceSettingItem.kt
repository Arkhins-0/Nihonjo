package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsRow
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

    /**
     * Whether the voice has any rows to show, so the page can leave out its label and card when
     * the device has no Japanese voice. Also refreshes what the device offers.
     */
    @Composable
    fun hasRows(): Boolean {
        LaunchedEffect(Unit) { speech.refresh() }
        return speech.availability.collectAsState().value != SpeechAvailability.Unavailable
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        LaunchedEffect(Unit) { speech.refresh() }

        when (speech.availability.collectAsState().value) {
            SpeechAvailability.Unavailable -> Unit

            SpeechAvailability.NeedsInstall -> SettingsTextButton(
                title = "Japanese voice",
                subtitle = "Install it to hear words and sentences",
                glyph = "音",
                onClick = { speech.installVoice() }
            )

            SpeechAvailability.Ready -> {
                // What changes most comes first: a sample, the speed, then when words play.
                SettingsTextButton(
                    title = "Japanese voice",
                    subtitle = "Ready. Tap to hear a sample",
                    glyph = "音",
                    onClick = { speech.toggle(Sample) }
                )
                SettingsSwitchRow(
                    title = "Speak slowly",
                    message = if (slow.value) "Three quarters of the normal speed" else "Normal speed",
                    isEnabled = slow.value,
                    onToggled = { slow.value = !slow.value },
                    glyph = "遅"
                )
                SettingsSwitchRow(
                    title = "Play words in practice",
                    message = if (autoPlay.value) "A word plays when its answer shows" else "Words play only when you tap ▶",
                    isEnabled = autoPlay.value,
                    onToggled = { autoPlay.value = !autoPlay.value },
                    glyph = "聞"
                )
                VoicePicker()
            }
        }
    }

    /**
     * The women's and the men's voice, each a row with the device's voices as chips under it:
     * tapping one picks it and says a sample in it. Then Google's online voices where the phone
     * has them.
     */
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun VoicePicker() {
        val choices = speech.voiceChoices.collectAsState().value
        val scope = rememberCoroutineScope()

        @Composable
        fun pickRow(woman: Boolean) {
            val ids = choices.filter { it.woman == woman }.map { it.id }
            if (ids.size < 2) return
            val picked = (if (woman) voices.value.woman else voices.value.man)?.takeIf { it in ids } ?: ids.first()
            SettingsRow(
                glyph = if (woman) "女" else "男",
                title = if (woman) "Women's voice" else "Men's voice",
                detail = (if (woman) "For Hana and Yui" else "For Ren and Sota") + ". Tap a voice to hear it",
                // The voice setting's violet, like the Japanese voice row above.
                tint = StudyTint.Dialogue.light
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(start = 60.dp, end = 14.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ids.forEachIndexed { index, id ->
                    VoiceChip(
                        text = "Voice ${'A' + index}",
                        selected = id == picked,
                        onClick = {
                            voices.value = if (woman) voices.value.copy(woman = id) else voices.value.copy(man = id)
                            scope.launch {
                                speech.chooseVoices(voices.value)
                                speech.speak(if (woman) WomanSample else ManSample)
                            }
                        }
                    )
                }
            }
        }

        pickRow(woman = true)
        if (choices.any { it.woman }) {
            SettingsSwitchRow(
                title = "Anime style",
                message = if (voices.value.animeStyle) "Women speak higher and a little quicker, like in an anime"
                else "Women speak in the voice's own calm tone",
                isEnabled = voices.value.animeStyle,
                onToggled = {
                    voices.value = voices.value.copy(animeStyle = !voices.value.animeStyle)
                    scope.launch {
                        speech.chooseVoices(voices.value)
                        speech.speak(WomanSample)
                    }
                },
                glyph = "萌"
            )
        }
        pickRow(woman = false)
        if (choices.any { it.hasOnline }) {
            SettingsSwitchRow(
                title = "Online voices",
                message = if (voices.value.online) "Clearer Google voices when online; the device's own offline"
                else "Only the device's own voices, which work offline",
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

    /** One voice as a small rounded choice, as on the Vibration page: soft violet with a tick when picked. */
    @Composable
    private fun VoiceChip(text: String, selected: Boolean, onClick: () -> Unit) {
        val tint = StudyTint.Dialogue
        val haptic = rememberHaptic()
        val shape = RoundedCornerShape(14.dp)
        Row(
            modifier = Modifier
                .clip(shape)
                .background(if (selected) tint.soft else com.arkhins.nihonjo.presentation.common.editorial.plainCardColor())
                .clickable { haptic(Haptic.Tick); onClick() }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint.color)
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) tint.color else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }

    private companion object {
        val Sample = speakTextOfWord(kana = "こんにちは。にほんごのこえです。", written = "こんにちは。日本語の声です。")
        val WomanSample = SpeakText(kana = "こんにちは。はなです。", display = "こんにちは。花です。", voices = listOf("F"))
        val ManSample = SpeakText(kana = "こんにちは。れんです。", display = "こんにちは。蓮です。", voices = listOf("M"))
    }

}
