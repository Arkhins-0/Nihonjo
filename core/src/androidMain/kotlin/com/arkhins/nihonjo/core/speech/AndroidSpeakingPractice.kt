package com.arkhins.nihonjo.core.speech

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.sqrt

/** This service has no Japanese (or failed to start): try the next one. */
private val LanguageMissing: ListenResult = ListenResult.Failed("language missing")

private fun Context.hasMicPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/**
 * The phone's speech recognition in Japanese (Google's on most phones), asked to work offline
 * where it has the Japanese pack. Up to five guesses come back; the score takes the best.
 */
class AndroidSpeechListener(context: Context) : SpeechListener {

    private val context = context.applicationContext
    private var recognizer: SpeechRecognizer? = null

    override val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    override suspend fun listen(onLevel: (Float) -> Unit): ListenResult = withContext(Dispatchers.Main) {
        if (!context.hasMicPermission()) return@withContext ListenResult.NoPermission
        if (!isAvailable) return@withContext ListenResult.Failed("This phone has no speech recognition.")
        // The phone's default service first, offline and then online; then its other Google services.
        // Some phones' default (Google's speech engine) has no Japanese until its offline pack is added.
        val tries = listOf<ComponentName?>(null).flatMap { listOf(it to true, it to false) } +
            otherServices().map { it to false }
        for ((service, offline) in tries) {
            val result = attempt(service, offline, onLevel)
            if (result !== LanguageMissing) return@withContext result
        }
        askForJapanesePack()
        ListenResult.Failed(
            "This phone's speech recognition has no Japanese yet. It may be downloading it now: try again in a minute, " +
                "or add Japanese under Settings > Google > Voice (offline speech recognition)."
        )
    }

    /** Google's speech services on the phone other than the default, by component. */
    private fun otherServices(): List<ComponentName> {
        val default = android.provider.Settings.Secure.getString(context.contentResolver, "voice_recognition_service")
            ?.let(ComponentName::unflattenFromString)
        @Suppress("DEPRECATION")
        return context.packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)
            .map { ComponentName(it.serviceInfo.packageName, it.serviceInfo.name) }
            .filter { it != default && it.packageName.startsWith("com.google.") }
    }

    /** Asks the default service to fetch Japanese (Android 13+); quietly does nothing elsewhere. */
    private fun askForJapanesePack() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        runCatching {
            val speech = SpeechRecognizer.createSpeechRecognizer(context)
            speech.triggerModelDownload(recognizeIntent(offline = true))
            speech.destroy()
        }
    }

    private fun recognizeIntent(offline: Boolean) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ja-JP")
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ja-JP")
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, offline)
        .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)

    private suspend fun attempt(service: ComponentName?, offline: Boolean, onLevel: (Float) -> Unit): ListenResult =
        suspendCancellableCoroutine { continuation ->
            val speech = runCatching {
                if (service == null) SpeechRecognizer.createSpeechRecognizer(context)
                else SpeechRecognizer.createSpeechRecognizer(context, service)
            }.getOrElse { continuation.resume(LanguageMissing); return@suspendCancellableCoroutine }
            recognizer = speech
            fun finish(result: ListenResult) {
                speech.destroy()
                if (recognizer === speech) recognizer = null
                if (continuation.isActive) continuation.resume(result)
            }
            speech.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                // From about -2 dB (quiet) to 10 dB (loud).
                override fun onRmsChanged(rmsdB: Float) = onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = onLevel(0f)
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit

                override fun onError(error: Int) = finish(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> ListenResult.NothingHeard
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> ListenResult.NoPermission
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            if (offline) LanguageMissing
                            else ListenResult.Failed("Speech recognition needs the internet, or the Japanese offline pack.")
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
                        SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> LanguageMissing
                        else -> ListenResult.Failed("Speech recognition stopped (error $error). Try again.")
                    }
                )

                override fun onResults(results: Bundle?) {
                    val texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        .filter { it.isNotBlank() }
                    finish(if (texts.isEmpty()) ListenResult.NothingHeard else ListenResult.Heard(texts))
                }
            })
            continuation.invokeOnCancellation {
                speech.cancel()
                speech.destroy()
            }
            speech.startListening(recognizeIntent(offline))
        }

    override fun cancel() {
        recognizer?.cancel()
    }
}

/**
 * Records the microphone at 16 kHz for its pitch line, stopping by itself after a second of
 * quiet once something was said; and the app's voice, recorded to a file by the speech engine.
 */
class AndroidPitchRecorder(context: Context, private val engine: SpeechEngine) : PitchRecorder {

    private val context = context.applicationContext

    @Volatile
    private var stopped = false

    override val isAvailable: Boolean = true

    @SuppressLint("MissingPermission")
    override suspend fun record(maxMillis: Long, onLevel: (Float) -> Unit): FloatArray? = withContext(Dispatchers.IO) {
        if (!context.hasMicPermission()) return@withContext null
        val rate = 16_000
        val minBuffer = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuffer <= 0) return@withContext null
        val recorder = runCatching {
            AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuffer * 4)
        }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED } ?: return@withContext null
        stopped = false
        val samples = ShortArray((rate * maxMillis / 1000).toInt())
        var count = 0
        val buffer = ShortArray(rate / 20)
        var spoke = false
        var quietMillis = 0L
        try {
            recorder.startRecording()
            while (isActive && !stopped && count < samples.size) {
                val read = recorder.read(buffer, 0, minOf(buffer.size, samples.size - count))
                if (read <= 0) break
                buffer.copyInto(samples, count, 0, read)
                count += read
                var sum = 0.0
                for (i in 0 until read) sum += buffer[i].toDouble() * buffer[i]
                val level = (sqrt(sum / read) / 6000.0).toFloat().coerceIn(0f, 1f)
                onLevel(level)
                if (level > 0.08f) {
                    spoke = true
                    quietMillis = 0
                } else if (spoke) {
                    quietMillis += read * 1000L / rate
                    if (quietMillis > 1_100) break
                }
            }
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
            onLevel(0f)
        }
        withContext(Dispatchers.Default) { pitchTrack(samples.copyOf(count), rate) }
    }

    override fun stop() {
        stopped = true
    }

    override suspend fun voicePitch(kana: String, rate: Float): FloatArray? {
        val file = File(context.cacheDir, "shadow-voice.wav")
        file.delete()
        val done = withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                engine.synthesizeToFile(kana, rate, file.absolutePath) { ok ->
                    if (continuation.isActive) continuation.resume(ok)
                }
            }
        }
        if (!done) return null
        return withContext(Dispatchers.Default) {
            val (samples, sampleRate) = readWav(file) ?: return@withContext null
            pitchTrack(samples, sampleRate)
        }
    }
}

/** The samples and sample rate of a 16-bit mono PCM .wav file (as the speech engines write them). */
internal fun readWav(file: File): Pair<ShortArray, Int>? {
    val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
    if (bytes.size < 44 || String(bytes, 0, 4) != "RIFF" || String(bytes, 8, 4) != "WAVE") return null
    fun int(at: Int) = (bytes[at].toInt() and 0xFF) or ((bytes[at + 1].toInt() and 0xFF) shl 8) or
        ((bytes[at + 2].toInt() and 0xFF) shl 16) or ((bytes[at + 3].toInt() and 0xFF) shl 24)
    fun short(at: Int) = (bytes[at].toInt() and 0xFF) or ((bytes[at + 1].toInt() and 0xFF) shl 8)
    var sampleRate = 0
    var channels = 1
    var bits = 16
    var at = 12
    while (at + 8 <= bytes.size) {
        val id = String(bytes, at, 4)
        val size = int(at + 4)
        val body = at + 8
        when (id) {
            "fmt " -> {
                channels = short(body + 2)
                sampleRate = int(body + 4)
                bits = short(body + 14)
            }
            "data" -> {
                if (bits != 16 || sampleRate <= 0) return null
                val end = minOf(bytes.size, body + size.coerceAtLeast(0))
                val frames = (end - body) / (2 * channels)
                // The first channel only, where there are two.
                val samples = ShortArray(frames) { i -> short(body + i * 2 * channels).toShort() }
                return samples to sampleRate
            }
        }
        at = body + size + (size and 1)
    }
    return null
}
