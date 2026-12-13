package com.arkhins.nihonjo.core.speech

import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.Serializable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.course.parseFuriganaMarkup
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlin.coroutines.resume

/** Whether this device can speak Japanese. */
sealed interface SpeechAvailability {
    data object Ready : SpeechAvailability

    /** A voice exists but its data isn't on the device yet (Android). */
    data object NeedsInstall : SpeechAvailability

    /** No Japanese voice; always the case on desktop. */
    data object Unavailable : SpeechAvailability
}

/**
 * What to say. [kana] is what the voice is given: for a sentence, the sentence as written, kanji
 * and all, like Google Translate does. The voice needs the kanji to find where each word starts and
 * ends and to give it its own pitch; all in kana it runs the words together like one long word.
 * [reading] is the sentence all in kana, for showing; [display] is the text as written.
 */
data class SpeakText(
    val kana: String,
    val display: String,
    val reading: String = kana,
    /**
     * A conversation: the speaker of each line of [kana] (N, M, F, M2, F2). Each is said in a voice
     * of their own where the phone has several, and told apart by pitch where it has one.
     */
    val voices: List<String> = emptyList(),
    /** How much the device's voice slows down for the JLPT level ([listeningLevelRate]). */
    val levelRate: Float = 1f
) {
    val isBlank: Boolean get() = kana.isBlank()

    /** One utterance per sentence: voices cap the length of a single one, and pause between them. */
    fun sentences(): List<String> = sentencesOf(kana)

    /** What to say, piece by piece: the sentences, each with its speaker and their pitch when there are [voices]. */
    fun utterances(): List<Utterance> {
        if (voices.isEmpty()) return sentences().map { Utterance(it) }
        return kana.split("\n").flatMapIndexed { index, line ->
            val voice = voices.getOrNull(index)
            val turn = index > 0 && voice != voices.getOrNull(index - 1)
            sentencesOf(line).mapIndexed { part, sentence ->
                Utterance(
                    sentence,
                    pitch = SpeakerPitch[voice] ?: 1f,
                    afterPause = turn && part == 0,
                    line = index,
                    speaker = voice
                )
            }
        }
    }

    private fun sentencesOf(text: String): List<String> {
        val sentences = mutableListOf<String>()
        val sentence = StringBuilder()
        for (character in text) {
            sentence.append(character)
            if (character in SentenceEnds) {
                sentences += sentence.toString()
                sentence.clear()
            }
        }
        sentences += sentence.toString()
        return sentences.map { it.trim() }.filter { it.isNotEmpty() }
    }

    private companion object {
        const val SentenceEnds = "。！？!?\n"

        // Where one device voice plays everyone: men lower, women higher, the narrator as it is.
        // An engine with a voice for each speaker leaves the pitch as it is.
        val SpeakerPitch = mapOf("M" to 0.78f, "F" to 1.12f, "M2" to 0.66f, "F2" to 1.3f)
    }
}

/**
 * One thing for the voice to say. [afterPause] marks a change of speaker; [line] is its line of a
 * conversation, and [speaker] who says it there (F, M, F2, M2, N), or null for a word or sentence.
 */
data class Utterance(
    val text: String,
    val pitch: Float = 1f,
    val afterPause: Boolean = false,
    val line: Int = 0,
    val speaker: String? = null
)

/**
 * A word: its kana reading, and how it is written. The voice is given the reading in katakana: a
 * lone hiragana word is run through the voice's own word guessing and can come out wrong (むいか
 * as "muka"), while katakana is read sound by sound (ムイカ, "mu-i-ka").
 */
fun speakTextOfWord(kana: String, written: String? = null) =
    SpeakText(kana = kana.toSpokenKatakana(), display = written ?: kana)

/** Hiragana turned to katakana; everything else is kept. */
internal fun String.toSpokenKatakana(): String =
    map { c -> if (c in 'ぁ'..'ゖ') c + ('ァ' - 'ぁ') else c }.joinToString("")

/**
 * Text with furigana: the voice gets it as written ([spokenText]); the all-kana reading
 * ([spokenKana]) is kept for showing.
 */
fun FuriganaString.toSpeakText() = SpeakText(
    kana = spokenText(),
    display = compounds.joinToString("") { it.text },
    reading = spokenKana()
)

/**
 * The sentence for the voice: as written, so the voice reads it word by word with natural pitch.
 * Only readings a voice is known to guess wrong are given in katakana in place of their kanji
 * (一日 as ついたち, 明日 as あす): katakana is still read as a word of its own. A sentence with no
 * kanji at all is given as [spokenKana], with は and へ as they sound.
 */
private fun FuriganaString.spokenText(): String {
    if (compounds.none { it.annotation != null }) return spokenKana()
    return compounds.joinToString("") { compound ->
        val reading = compound.annotation
        if (reading != null && isReadingTrap(compound.text, reading)) reading.toSpokenKatakana() else compound.text
    }
}

/** Days of the month read their own way (ついたち, ふつか... はつか), which voices often read as numbers. */
private val DayReadings = listOf(
    "ついたち", "ふつか", "みっか", "よっか", "いつか", "むいか", "なのか", "ようか", "ここのか", "とおか", "はつか"
)

/** Words written alike with two common readings, where the course means the less usual one. */
private val LessUsualReadings = mapOf(
    "明日" to "あす", "今日" to "こんにち", "一日" to "いちにち", "昨日" to "さくじつ", "何" to "なん",
    "大人" to "たいじん", "上手" to "うわて", "生物" to "なまもの", "人気" to "ひとけ", "一行" to "いちぎょう"
)

private fun isReadingTrap(text: String, reading: String): Boolean =
    text.any { it.isDigit() } || // a number before its counter takes one reading (14日, 1,000円)
        ('日' in text && DayReadings.any { reading.endsWith(it) }) || LessUsualReadings[text] == reading

/**
 * Every annotated part by its reading. In all-kana text a voice can't see that は and へ are
 * particles and says "ha" and "he" (わたしは as "watashi ha"), so where the markup shows a
 * particle it is given as it sounds: わ and え.
 */
private fun FuriganaString.spokenKana(): String {
    val out = StringBuilder()
    compounds.forEachIndexed { index, compound ->
        val reading = compound.annotation
        if (reading != null) {
            out.append(reading)
            return@forEachIndexed
        }
        val text = compound.text
        // What comes before and after this plain run: a word written in kanji, or its own letters.
        val afterKanji = compounds.getOrNull(index - 1)?.annotation != null
        val beforeKanji = compounds.getOrNull(index + 1)?.annotation != null
        text.forEachIndexed { i, c ->
            val prev = if (i == 0) (if (afterKanji) KanjiMark else null) else text[i - 1]
            val next = if (i == text.lastIndex) (if (beforeKanji) KanjiMark else null) else text[i + 1]
            out.append(
                when {
                    c == 'は' && isTopicWa(out, prev, next) -> 'わ'
                    c == 'へ' && isDirectionE(prev, next) -> 'え'
                    else -> c
                }
            )
        }
    }
    return out.toString()
}

/** Stands for a word in kanji next to a plain run. */
private const val KanjiMark = '漢'

/** Particles after which は is the topic は too: では, には, とは, へは, からは, までは. */
private const val ParticlesBeforeWa = "でにとへら"

/** Words often written in kana that are followed by the topic は: わたしは, これは. */
private val KanaNouns = listOf(
    "わたし", "わたくし", "あなた", "ぼく", "おれ", "かれ", "かのじょ", "みんな", "これ", "それ", "あれ",
    "どれ", "ここ", "そこ", "あそこ", "どこ", "きょう", "あした", "きのう", "いま", "こんど", "ぜんぶ"
)

private fun Char?.isHiragana(): Boolean = this != null && this in 'ぁ'..'ゖ'

/** Whether a letter is part of a word: kanji, kana or a long-vowel mark, not a break. */
private fun Char?.isWordLetter(): Boolean = this != null && (this.isHiragana() || this in 'ァ'..'ヺ' ||
    this == 'ー' || this == KanjiMark || this in '一'..'鿿' || this == '々')

/** Whether a letter starts a new word or ends a phrase: anything that isn't hiragana. */
private fun Char?.endsPhrase(): Boolean = !this.isHiragana()

/**
 * は right after a word in kanji or katakana (私は, テレビは), after a word often written in
 * kana (わたしは, これは), or after a particle before a break (学校では、 ではない).
 * は inside kana words (はい, ごはん, こんにちは) is left alone.
 */
private fun isTopicWa(before: CharSequence, prev: Char?, next: Char?): Boolean = when {
    prev == null -> false
    !prev.isHiragana() -> prev.isWordLetter()
    KanaNouns.any { before.endsWith(it) } -> true
    else -> prev in ParticlesBeforeWa && (next.endsPhrase() || next == 'な')
}

/** へ after a word in kanji or katakana and before a break or の (学校へ行く, 日本への). */
private fun isDirectionE(prev: Char?, next: Char?): Boolean =
    prev != null && !prev.isHiragana() && prev.isWordLetter() && (next.endsPhrase() || next == 'の')

/** Course text in furigana markup, `私[わたし]は学生[がくせい]です。` */
fun speakTextOfMarkup(markup: String): SpeakText = parseFuriganaMarkup(markup).toSpeakText()

/** A kanji's readings said one after another, without the dots and dashes that mark okurigana. */
fun speakTextOfReadings(on: List<String>, kun: List<String>): SpeakText {
    val readings = (on + kun)
        .map { reading -> reading.filter { it != '.' && it != '-' && it != '．' && it != '－' } }
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString("、")
    return SpeakText(kana = readings, display = readings)
}

/**
 * How much slower than the chosen speed the device's voice reads a level's listening, so it
 * comes near the real test: about 5 morae a second at N5, up to natural speed (7) at N1.
 */
fun listeningLevelRate(levelNumber: Int): Float = when (levelNumber) {
    5 -> 0.72f
    4 -> 0.80f
    3 -> 0.88f
    2 -> 0.96f
    else -> 1f
}

/** How fast the voice speaks. */
enum class SpeechRate(val factor: Float) {
    Slow(0.75f),
    Normal(1f)
}

/**
 * The voices the learner picked in settings: the women's and the men's, by [VoiceChoice.id]
 * (null for the app's own pick), whether Google's online voices are used when there is
 * internet, and whether the women speak in the brighter "anime style": a higher, a little
 * quicker voice, closer to an adult woman in an anime than Google's calm reader.
 */
@Serializable
data class SpeechVoices(
    val woman: String? = null,
    val man: String? = null,
    val online: Boolean = false,
    val animeStyle: Boolean = false
)

/** A Japanese voice on the device the learner can pick, for the women or for the men. */
data class VoiceChoice(
    val id: String,
    val woman: Boolean,
    /** Google also has an online version of it, clearer, used with internet when chosen. */
    val hasOnline: Boolean
)

/** The device's own voice. One per platform; desktop has none. */
interface SpeechEngine {
    val availability: StateFlow<SpeechAvailability>

    /** The women's and men's voices to pick from, the app's own pick first; empty where there is no choice. */
    val voiceChoices: StateFlow<List<VoiceChoice>> get() = NoVoiceChoices

    /** Uses the voices the learner picked. */
    fun useVoices(voices: SpeechVoices) = Unit

    /** Check again, for example after coming back from installing the voice. */
    fun refresh()

    /**
     * Says [text], replacing anything being said. [pitch] is 1 for the voice as it is: an engine
     * with only one voice uses it to tell the speakers apart. [speaker] is who says it in a
     * conversation (F, M, F2, M2, N), for an engine that has a voice for each; null for words and
     * sentences. [onDone] is called once, when it ends or is cut off.
     */
    fun speak(text: String, rate: Float, pitch: Float, speaker: String?, onDone: () -> Unit)

    fun stop()

    /** Opens the system screen that installs the Japanese voice. */
    fun installVoice()

    /**
     * Records [text] said by the women's voice to a .wav file at [path], for its pitch line when
     * shadowing. [onDone] says whether it worked; engines that can't record say no.
     */
    fun synthesizeToFile(text: String, rate: Float, path: String, onDone: (Boolean) -> Unit) = onDone(false)
}

private val NoVoiceChoices: StateFlow<List<VoiceChoice>> = MutableStateFlow(emptyList())

object NoSpeechEngine : SpeechEngine {
    override val availability: StateFlow<SpeechAvailability> = MutableStateFlow(SpeechAvailability.Unavailable)
    override fun refresh() = Unit
    override fun speak(text: String, rate: Float, pitch: Float, speaker: String?, onDone: () -> Unit) = onDone()
    override fun stop() = Unit
    override fun installVoice() = Unit
}

/** Says Japanese aloud with the device's own voices, at the speed chosen in settings. */
class JapaneseSpeech(
    private val engine: SpeechEngine,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val scope: CoroutineScope
) {

    /** Whether the device has a Japanese voice. */
    val availability: StateFlow<SpeechAvailability> get() = engine.availability

    private val _speaking = MutableStateFlow<SpeakText?>(null)

    /** What is being said right now, so a play button can show a stop sign for its own text only. */
    val speaking: StateFlow<SpeakText?> = _speaking

    private val _speakingLine = MutableStateFlow<Int?>(null)

    /** The line of a conversation the device's voice is saying; null otherwise. */
    val speakingLine: StateFlow<Int?> = _speakingLine

    // Tells an utterance's own ending apart from being replaced by a newer one.
    private var current = 0

    /** See [SpeechEngine.voiceChoices]. */
    val voiceChoices: StateFlow<List<VoiceChoice>> get() = engine.voiceChoices

    init {
        scope.launch { engine.useVoices(appPreferences.speechVoices.get()) }
    }

    fun refresh() = engine.refresh()
    fun installVoice() = engine.installVoice()

    /** Keeps the learner's pick of voices and uses it from now on. */
    suspend fun chooseVoices(voices: SpeechVoices) {
        appPreferences.speechVoices.set(voices)
        withContext(Dispatchers.Main) { engine.useVoices(voices) }
    }

    fun speak(text: SpeakText, rate: SpeechRate? = null) {
        scope.launch { speakAndWait(text, rate) }
    }

    /** Stops if [text] is being said, says it otherwise. */
    fun toggle(text: SpeakText) {
        if (_speaking.value == text) stop() else speak(text)
    }

    /** Says [text] and returns when it has ended or was cut off, or at once when there is no voice. */
    suspend fun speakAndWait(text: SpeakText, rate: SpeechRate? = null) {
        if (text.isBlank) return
        if (availability.value != SpeechAvailability.Ready) return
        withContext(Dispatchers.Main) {
            val factor = (rate ?: appPreferences.speechRate.get()).factor
            val id = ++current
            _speaking.value = text
            _speakingLine.value = null
            try {
                // The chosen speed, slowed further to the JLPT level's test speed.
                val voiceFactor = factor * text.levelRate
                for (utterance in text.utterances()) {
                    if (current != id) break
                    if (utterance.afterPause) {
                        delay(TurnPause)
                        if (current != id) break
                    }
                    if (text.voices.isNotEmpty()) _speakingLine.value = utterance.line
                    suspendCancellableCoroutine { continuation ->
                        engine.speak(utterance.text, voiceFactor, utterance.pitch, utterance.speaker) {
                            if (continuation.isActive) continuation.resume(Unit)
                        }
                        continuation.invokeOnCancellation { if (current == id) engine.stop() }
                    }
                }
            } finally {
                if (current == id) {
                    _speaking.value = null
                    _speakingLine.value = null
                }
            }
        }
    }

    /** Says [text] only if the learner turned on "Play words in practice". */
    suspend fun autoPlay(text: SpeakText) {
        if (appPreferences.speechAutoPlay.get()) speakAndWait(text)
    }

    fun stop() {
        current++
        _speaking.value = null
        _speakingLine.value = null
        engine.stop()
    }

    private companion object {
        /** The gap when the speaker changes in a conversation. */
        const val TurnPause = 350L
    }

}
