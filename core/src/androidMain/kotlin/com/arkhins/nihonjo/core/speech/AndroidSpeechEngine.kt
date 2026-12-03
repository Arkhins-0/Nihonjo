package com.arkhins.nihonjo.core.speech

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** The phone's text-to-speech voice, set to Japanese. */
class AndroidSpeechEngine(context: Context) : SpeechEngine {

    private val context = context.applicationContext
    private val mainThread = Handler(Looper.getMainLooper())

    private val _availability = MutableStateFlow<SpeechAvailability>(SpeechAvailability.Unavailable)
    override val availability: StateFlow<SpeechAvailability> = _availability

    private var tts: TextToSpeech? = null
    private var connecting = false
    private val pending = ConcurrentHashMap<String, () -> Unit>()
    private var utterances = 0

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit
        override fun onDone(utteranceId: String?) = finish(utteranceId)

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = finish(utteranceId)
        override fun onError(utteranceId: String?, errorCode: Int) = finish(utteranceId)
        override fun onStop(utteranceId: String?, interrupted: Boolean) = finish(utteranceId)
    }

    init {
        connect()
        // Back in the app, perhaps from installing the voice: look again.
        mainThread.post {
            ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) = refresh()
            })
        }
    }

    private fun connect() {
        connecting = true
        finishAll()
        tts?.shutdown()
        tts = null
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            mainThread.post {
                connecting = false
                if (status == TextToSpeech.SUCCESS) engine?.let(::checkLanguage)
                else _availability.value = SpeechAvailability.Unavailable
            }
        }
        engine.setOnUtteranceProgressListener(listener)
        tts = engine
    }

    private fun checkLanguage(engine: TextToSpeech) {
        _availability.value = when (runCatching { engine.isLanguageAvailable(Locale.JAPAN) }.getOrNull()) {
            TextToSpeech.LANG_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE -> {
                engine.language = Locale.JAPAN
                preferOfflineVoice(engine)
                SpeechAvailability.Ready
            }

            TextToSpeech.LANG_MISSING_DATA -> SpeechAvailability.NeedsInstall
            else -> SpeechAvailability.Unavailable
        }
    }

    /** A voice already on the phone works without a connection and starts sooner. */
    private fun preferOfflineVoice(engine: TextToSpeech) {
        runCatching {
            engine.voices
                ?.filter { it.locale.language == Locale.JAPAN.language }
                ?.filter { !it.isNetworkConnectionRequired }
                ?.filter { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
                ?.maxByOrNull { it.quality }
                ?.let { engine.voice = it }
        }
    }

    override fun refresh() {
        if (connecting) return
        val engine = tts
        // A working voice is only asked again; a missing one needs a new connection to be seen.
        if (engine != null && _availability.value == SpeechAvailability.Ready) checkLanguage(engine) else connect()
    }

    override fun speak(text: String, rate: Float, onDone: () -> Unit) {
        val engine = tts
        if (engine == null || _availability.value != SpeechAvailability.Ready) {
            onDone()
            return
        }
        // A new line replaces the one being said; its caller still hears that it ended.
        finishAll()
        val id = "nihonjo-${utterances++}"
        pending[id] = onDone
        engine.setSpeechRate(rate)
        if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) finish(id)
    }

    override fun stop() {
        tts?.stop()
        finishAll()
    }

    override fun installVoice() {
        val install = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val settings = Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(install)
        } catch (e: ActivityNotFoundException) {
            runCatching { context.startActivity(settings) }
        }
    }

    private fun finish(utteranceId: String?) {
        pending.remove(utteranceId ?: return)?.let { mainThread.post(it) }
    }

    private fun finishAll() = pending.keys.toList().forEach(::finish)

}
