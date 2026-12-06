package com.arkhins.nihonjo.core.speech

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.speech.RecognitionListener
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
        suspendCancellableCoroutine { continuation ->
            val speech = SpeechRecognizer.createSpeechRecognizer(context)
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
                            ListenResult.Failed("Speech recognition needs the internet, or the Japanese offline pack.")
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            ListenResult.Failed("Japanese isn't available in this phone's speech recognition yet.")
                        else -> ListenResult.Failed("Speech recognition stopped (error $error). Try again.")
                    }
                )

                override fun onResults(results: Bundle?) {
                    val texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        .filter { it.isNotBlank() }
                    finish(if (texts.isEmpty()) ListenResult.NothingHeard else ListenResult.Heard(texts))
                }
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ja-JP")
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ja-JP")
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            continuation.invokeOnCancellation {
                speech.cancel()
                speech.destroy()
            }
            speech.startListening(intent)
        }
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
