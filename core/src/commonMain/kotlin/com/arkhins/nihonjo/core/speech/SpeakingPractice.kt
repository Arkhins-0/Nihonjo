package com.arkhins.nihonjo.core.speech

import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Saying a sentence back: the phone's speech recognition hears it and [speakingScore] tells
 * how much of it came through, word by word; [PitchRecorder] records the learner's voice and the
 * app's voice as pitch lines to set one above the other (shadowing).
 */

/** What the speech recognition made of one try. */
sealed interface ListenResult {
    /** What was heard, the recognition's best guess first. */
    data class Heard(val texts: List<String>) : ListenResult
    data object NothingHeard : ListenResult
    data object NoPermission : ListenResult
    data class Failed(val reason: String) : ListenResult
}

/** The phone's Japanese speech recognition, on the device where it can be. */
interface SpeechListener {
    /** Whether the phone has speech recognition at all. */
    val isAvailable: Boolean

    /** Listens for one sentence and returns when it is said (or nothing was). [onLevel] is the loudness, 0 to 1. */
    suspend fun listen(onLevel: (Float) -> Unit = {}): ListenResult

    fun cancel()
}

object NoSpeechListener : SpeechListener {
    override val isAvailable: Boolean = false
    override suspend fun listen(onLevel: (Float) -> Unit): ListenResult = ListenResult.Failed("No speech recognition")
    override fun cancel() = Unit
}

/** Pitch lines: one value per 10 ms, in Hz, 0 where there is no voice. */
interface PitchRecorder {
    val isAvailable: Boolean

    /** Records the microphone until [stop] or [maxMillis]; null when it can't record. [onLevel] is the loudness, 0 to 1. */
    suspend fun record(maxMillis: Long, onLevel: (Float) -> Unit = {}): FloatArray?

    fun stop()

    /** The app's voice saying [kana], as a pitch line; null where the voice can't be recorded. */
    suspend fun voicePitch(kana: String, rate: Float): FloatArray?
}

object NoPitchRecorder : PitchRecorder {
    override val isAvailable: Boolean = false
    override suspend fun record(maxMillis: Long, onLevel: (Float) -> Unit): FloatArray? = null
    override fun stop() = Unit
    override suspend fun voicePitch(kana: String, rate: Float): FloatArray? = null
}

/** How a try went: [percent] of the sentence heard, and for each part of it whether it was. */
data class SpeakingScore(
    val percent: Int,
    /** One for each compound of the sentence: true when it was heard. Punctuation counts as heard. */
    val heardParts: List<Boolean>,
    /** The text it was compared with. */
    val heard: String
) {
    val verdict: String
        get() = when {
            percent >= 90 -> "Clear! That was it."
            percent >= 70 -> "Close. Listen once more and try again."
            else -> "Not yet. Listen, then say it slowly."
        }
}

/** Kana as hiragana, no punctuation or spaces: the form two sentences are compared in. */
internal fun normaliseForSpeaking(text: String): String = buildString {
    text.forEach { c ->
        when {
            c in 'ァ'..'ヶ' -> append(c - 0x60)
            c.isLetterOrDigit() || c == 'ー' || c == '々' -> append(c.lowercaseChar())
        }
    }
}

/**
 * How much of [sentence] is in what was [heard]. The recognition writes some words in kanji and
 * some in kana, so each part of the sentence counts as heard in either form: its written text or
 * its reading. The best of the recognition's guesses counts.
 */
fun speakingScore(sentence: FuriganaString, heard: List<String>): SpeakingScore? {
    val parts = sentence.compounds
    if (parts.isEmpty() || heard.isEmpty()) return null
    return heard.map { scoreAgainst(parts.map { it.text to it.annotation }, it) }.maxByOrNull { it.percent }
}

private fun scoreAgainst(parts: List<Pair<String, String?>>, heardText: String): SpeakingScore {
    val heard = normaliseForSpeaking(heardText)
    // Each part in both forms; a part's characters are matched in order through what was heard.
    val forms = parts.map { (text, reading) ->
        listOfNotNull(normaliseForSpeaking(text), reading?.let(::normaliseForSpeaking)).distinct()
    }
    // dp[i][j]: the most characters of the first i parts matched within the first j heard ones.
    val n = parts.size
    val m = heard.length
    val dp = Array(n + 1) { IntArray(m + 1) }
    val matchedChars = Array(n + 1) { IntArray(m + 1) }
    for (i in 1..n) {
        val options = forms[i - 1]
        for (j in 0..m) {
            var best = dp[i - 1][j]
            var bestMatched = 0
            for (form in options) {
                if (form.isEmpty()) continue
                // Match the form as a subsequence ending at or before j, starting after some k.
                for (k in 0..j) {
                    val matched = subsequenceMatch(form, heard, k, j)
                    val score = dp[i - 1][k] + matched * lengthWeight(options, form)
                    if (score > best) {
                        best = score
                        bestMatched = matched
                    }
                }
            }
            dp[i][j] = best
            matchedChars[i][j] = bestMatched
        }
    }
    // Walk back to see which parts were heard.
    val heardParts = BooleanArray(n)
    var j = m
    for (i in n downTo 1) {
        val options = forms[i - 1]
        if (options.all { it.isEmpty() }) {
            heardParts[i - 1] = true
            continue
        }
        var found = false
        loop@ for (form in options) {
            if (form.isEmpty()) continue
            for (k in j downTo 0) {
                val matched = subsequenceMatch(form, heard, k, j)
                if (matched > 0 && dp[i - 1][k] + matched * lengthWeight(options, form) == dp[i][j]) {
                    heardParts[i - 1] = matched * 2 >= form.length
                    j = k
                    found = true
                    break@loop
                }
            }
        }
        if (!found) heardParts[i - 1] = false
    }
    // Weighted by how long each part is said (its reading), so は counts less than 学生.
    val weights = parts.map { (text, reading) -> normaliseForSpeaking(reading ?: text).length }
    val total = weights.sum().coerceAtLeast(1)
    val got = weights.indices.sumOf { if (heardParts[it]) weights[it] else 0 }
    return SpeakingScore(percent = got * 100 / total, heardParts = heardParts.toList(), heard = heardText)
}

/** Kanji forms are shorter than their readings: a matched character counts for as many as its reading has. */
private fun lengthWeight(options: List<String>, form: String): Int {
    val longest = options.maxOf { it.length }
    return if (form.isEmpty()) 0 else (longest + form.length - 1) / form.length
}

/** How many characters of [form] are found in order in heard[from until to]. */
private fun subsequenceMatch(form: String, heard: String, from: Int, to: Int): Int {
    var f = 0
    var h = from
    var matched = 0
    while (f < form.length && h < to) {
        if (form[f] == heard[h]) {
            matched++
            f++
        }
        h++
    }
    return matched
}

/**
 * The pitch of a voice, every 10 ms, by autocorrelation: for each 40 ms window the period that
 * repeats best between 70 and 500 Hz. Quiet or noisy windows are 0. A short run of jumps is
 * smoothed out so the line reads as speech, not as single points.
 */
fun pitchTrack(samples: ShortArray, sampleRate: Int): FloatArray {
    if (samples.isEmpty() || sampleRate <= 0) return FloatArray(0)
    val hop = sampleRate / 100
    val window = sampleRate / 25
    val minLag = sampleRate / 500
    val maxLag = sampleRate / 70
    val frames = ((samples.size - window - maxLag) / hop).coerceAtLeast(0)
    val track = FloatArray(frames)
    // The loudest window sets the bar for what counts as voice.
    val energies = FloatArray(frames) { frame ->
        var sum = 0.0
        val start = frame * hop
        for (i in start until start + window) sum += samples[i].toDouble() * samples[i]
        sqrt(sum / window).toFloat()
    }
    val loudest = energies.maxOrNull() ?: 0f
    // The speech is the stretch from the first to the last clearly loud window: hum or noise
    // before and after it (a fan, the room) isn't the voice and would squeeze the line.
    val speechFirst = energies.indexOfFirst { it >= loudest * 0.3f }
    val speechLast = energies.indexOfLast { it >= loudest * 0.3f }
    for (frame in 0 until frames) {
        if (frame < speechFirst || frame > speechLast) continue
        if (energies[frame] < loudest * 0.12f) continue
        val start = frame * hop
        val norms = DoubleArray(maxLag + 1)
        var best = 0.0
        for (lag in minLag..maxLag) {
            var corr = 0.0
            var e1 = 0.0
            var e2 = 0.0
            for (i in start until start + window) {
                val a = samples[i].toDouble()
                val b = samples[i + lag].toDouble()
                corr += a * b
                e1 += a * a
                e2 += b * b
            }
            val norm = if (e1 > 0 && e2 > 0) corr / sqrt(e1 * e2) else 0.0
            norms[lag] = norm
            if (norm > best) best = norm
        }
        // A voice repeats at twice its period too: the shortest period nearly as good as the best
        // is the pitch, not an octave below it.
        val bestLag = (minLag..maxLag).firstOrNull { norms[it] >= best * 0.93 && norms[it] >= norms.getOrElse(it - 1) { 0.0 } && norms[it] >= norms.getOrElse(it + 1) { 0.0 } } ?: 0
        if (best > 0.7 && bestLag > 0) track[frame] = sampleRate.toFloat() / bestLag
    }
    return smoothPitch(track)
}

/** A median over five frames, and octave jumps against the neighbours taken back. */
internal fun smoothPitch(track: FloatArray): FloatArray {
    val out = track.copyOf()
    for (i in track.indices) {
        if (track[i] == 0f) continue
        val around = (i - 2..i + 2).mapNotNull { track.getOrNull(it)?.takeIf { v -> v > 0f } }.sorted()
        val median = around[around.size / 2]
        out[i] = if (abs(ln(track[i] / median)) > 0.5) median else track[i]
    }
    return out
}

/**
 * A pitch line ready to draw: the voiced part only (silence at either end cut off), in semitones
 * from the speaker's own middle, so a man's and a woman's voice sit on the same scale.
 */
fun pitchContour(track: FloatArray): List<Float?> {
    // Voiced runs shorter than 50 ms are clicks or noise, not syllables.
    val cleaned = track.copyOf()
    var i = 0
    while (i < cleaned.size) {
        if (cleaned[i] <= 0f) { i++; continue }
        var end = i
        while (end < cleaned.size && cleaned[end] > 0f) end++
        if (end - i < 5) for (j in i until end) cleaned[j] = 0f
        i = end
    }
    val first = cleaned.indexOfFirst { it > 0f }
    val last = cleaned.indexOfLast { it > 0f }
    if (first < 0) return emptyList()
    val voiced = cleaned.slice(first..last)
    val sorted = voiced.filter { it > 0f }.sorted()
    val middle = sorted[sorted.size / 2]
    // Far from the speaker's own middle is a misreading, not the voice: left as a gap.
    return voiced.map { v ->
        if (v > 0f) (12 * ln(v / middle) / ln(2f)).takeIf { abs(it) <= 9f } else null
    }
}
