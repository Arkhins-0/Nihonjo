package com.arkhins.nihonjo.core.speech

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechUtterance
import platform.AVFAudio.AVSpeechUtteranceDefaultSpeechRate

/** The iPhone's built-in Japanese voice. */
class IosSpeechEngine : SpeechEngine {

    private val synthesizer = AVSpeechSynthesizer()
    private val scope = CoroutineScope(Dispatchers.Main)

    private val _availability = MutableStateFlow(currentAvailability())
    override val availability: StateFlow<SpeechAvailability> = _availability

    private var watcher: Job? = null
    private var onDone: (() -> Unit)? = null
    private var sessionReady = false

    private fun japaneseVoice(): AVSpeechSynthesisVoice? = AVSpeechSynthesisVoice.voiceWithLanguage("ja-JP")

    private fun currentAvailability(): SpeechAvailability =
        if (japaneseVoice() != null) SpeechAvailability.Ready else SpeechAvailability.Unavailable

    override fun refresh() {
        _availability.value = currentAvailability()
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun prepareSession() {
        if (sessionReady) return
        // Playback, so the voice is heard with the ring switch on silent.
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, error = null)
        sessionReady = true
    }

    // One Japanese voice says every line, so the speakers are told apart by [pitch] alone.
    override fun speak(text: String, rate: Float, pitch: Float, speaker: String?, onDone: () -> Unit) {
        val voice = japaneseVoice()
        if (voice == null) {
            onDone()
            return
        }
        stop()
        prepareSession()
        val utterance = AVSpeechUtterance.speechUtteranceWithString(text)
        utterance.voice = voice
        utterance.rate = AVSpeechUtteranceDefaultSpeechRate * rate
        utterance.pitchMultiplier = pitch.coerceIn(0.5f, 2f)
        this.onDone = onDone
        synthesizer.speakUtterance(utterance)
        // The synthesizer reports its end through a delegate; watching it is simpler and enough here.
        watcher = scope.launch {
            delay(200)
            while (synthesizer.speaking) delay(100)
            finish()
        }
    }

    override fun stop() {
        watcher?.cancel()
        watcher = null
        if (synthesizer.speaking) synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        finish()
    }

    private fun finish() {
        val done = onDone
        onDone = null
        done?.invoke()
    }

    /** iOS has no screen an app can open for this: better voices are added in Settings by the user. */
    override fun installVoice() = Unit

}
