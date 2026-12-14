package com.arkhins.nihonjo.core.speech

import android.os.Bundle
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.arkhins.nihonjo.core.logger.Logger
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * The phone's text-to-speech voices, set to Japanese. The phone's chosen engine is asked first;
 * when it has no Japanese, the other engines on the phone are tried, Google's first. Where the
 * engine has several Japanese voices, the speakers of a conversation are each given one: a female
 * voice for the women and a male one for the men, as Yomaru does with the same engine.
 */
class AndroidSpeechEngine(context: Context) : SpeechEngine {

    private val context = context.applicationContext
    private val mainThread = Handler(Looper.getMainLooper())

    private val _availability = MutableStateFlow<SpeechAvailability>(SpeechAvailability.Unavailable)
    override val availability: StateFlow<SpeechAvailability> = _availability

    private var tts: TextToSpeech? = null
    private var connecting = false

    // The engine whose Japanese voice is there to download, for the install screen.
    private var installEngine: String? = null
    private val pending = ConcurrentHashMap<String, () -> Unit>()
    private var utterances = 0

    // Who says what: the casting of each speaker (F, F2, M, M2, N), and under null that of words
    // and sentences, which also stands in for a speaker the cast doesn't name.
    private var cast: Map<String?, Casting> = emptyMap()

    // The voices the learner picked in settings.
    private var chosen = SpeechVoices()

    private val _voiceChoices = MutableStateFlow<List<VoiceChoice>>(emptyList())
    override val voiceChoices: StateFlow<List<VoiceChoice>> = _voiceChoices

    // A word heard again comes in the other voice (a woman's, then a man's): hearing a word from
    // more than one speaker helps it stick (Barcroft and Sommers 2005). The last word said, and
    // how many times in a row.
    private var lastWord: String? = null
    private var wordRepeats = 0

    // The voice the engine was last set to, so it is only set again when the speaker changes.
    private var voiceInUse: Voice? = null

    // The cast as last written to the log, so it is logged once and again only when it changes.
    private var castLogged: String? = null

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
        installEngine = null
        // Google's engine first where it is on the phone: it has two women's and two men's Japanese
        // voices, where other engines often have one. Without its Japanese voice, the phone's chosen
        // engine and then the others are tried.
        val google = runCatching { context.packageManager.getPackageInfo(GoogleEngine, 0) }.isSuccess
        connect(engineName = if (google) GoogleEngine else null, tried = emptySet(), best = SpeechAvailability.Unavailable)
    }

    /**
     * Connects to [engineName], or to the phone's chosen engine when null. If it can't speak Japanese,
     * goes on to the engines not yet [tried]; [best] is the most that the tried ones could offer.
     */
    private fun connect(engineName: String?, tried: Set<String>, best: SpeechAvailability) {
        connecting = true
        finishAll()
        tts?.shutdown()
        tts = null
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context, { status ->
            mainThread.post {
                val connected = engine
                // A newer connection has taken this one's place.
                if (connected == null || tts !== connected) return@post
                val found = if (status == TextToSpeech.SUCCESS) languageOf(connected) else SpeechAvailability.Unavailable
                if (found == SpeechAvailability.Ready) {
                    connecting = false
                    _availability.value = found
                    return@post
                }
                val name = engineName ?: runCatching { connected.defaultEngine }.getOrNull()
                val seen = tried + listOfNotNull(name)
                var offer = best
                if (found == SpeechAvailability.NeedsInstall && best != SpeechAvailability.NeedsInstall) {
                    installEngine = name
                    offer = found
                }
                val next = runCatching { connected.engines }.getOrNull().orEmpty()
                    .map { it.name }
                    .filter { it !in seen }
                    .sortedByDescending { it == GoogleEngine }
                    .firstOrNull()
                if (next != null) {
                    connect(next, seen, offer)
                } else {
                    connecting = false
                    _availability.value = offer
                }
            }
        }, engineName)
        engine.setOnUtteranceProgressListener(listener)
        tts = engine
    }

    private fun checkLanguage(engine: TextToSpeech) {
        _availability.value = languageOf(engine)
    }

    /** Whether [engine] can speak Japanese; when it can, its Japanese voices are given to the speakers. */
    private fun languageOf(engine: TextToSpeech): SpeechAvailability =
        when (runCatching { engine.isLanguageAvailable(Locale.JAPAN) }.getOrNull()) {
            TextToSpeech.LANG_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE -> {
                engine.language = Locale.JAPAN
                castVoices(engine)
                SpeechAvailability.Ready
            }

            TextToSpeech.LANG_MISSING_DATA -> SpeechAvailability.NeedsInstall
            else -> SpeechAvailability.Unavailable
        }

    /**
     * Gives each speaker a voice from the Japanese voices installed on the phone. Google's are
     * known by name: htm and jab are women's voices, jac and jad men's. Other engines are asked
     * by a "female" or "male" in the voice's name. Where fewer than two voices can be told
     * apart, everyone shares the best one and the pitch tells them apart, men lower and women
     * higher, as before.
     */
    private fun castVoices(engine: TextToSpeech) {
        val installed = runCatching { engine.voices }.getOrNull().orEmpty()
            .filter { it.locale?.language == Locale.JAPAN.language }
            .filter { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
            // A voice already on the phone works without a connection and starts sooner.
            .sortedWith(compareBy<Voice> { it.isNetworkConnectionRequired }.thenByDescending { it.quality })
        // Google lists most voices twice, on the phone and online: the first of each, the one on the phone, is kept.
        val distinct = installed.distinctBy { googleCode(it) ?: it.name }
        val best = distinct.firstOrNull()
        // The app's own order, which the choices in settings are listed in; the learner's pick goes first.
        val femaleChoices = distinct.filter { genderOf(it) == Gender.Female }.sortedBy { rank(it, FemaleOrder) }
        val maleChoices = distinct.filter { genderOf(it) == Gender.Male }.sortedBy { rank(it, MaleOrder) }
        val females = femaleChoices.sortedByDescending { idOf(it) == chosen.woman }
        val males = maleChoices.sortedByDescending { idOf(it) == chosen.man }
        // Google's online copy of each voice, for the learner who turns online voices on.
        online = installed.filter { it.isNetworkConnectionRequired }
            .mapNotNull { voice -> googleCode(voice)?.let { it to voice } }
            .toMap()
        _voiceChoices.value = femaleChoices.map { VoiceChoice(idOf(it), woman = true, hasOnline = online.containsKey(googleCode(it) ?: "")) } +
                maleChoices.map { VoiceChoice(idOf(it), woman = false, hasOnline = online.containsKey(googleCode(it) ?: "")) }

        // Everyone in one voice, said in the pitch asked for.
        val shared = Casting(best, pitch = null)
        if (distinct.size < 2 || (females.isEmpty() && males.isEmpty())) {
            setCast(mapOf(null to shared), installed)
            return
        }

        val female = females.firstOrNull()
        val male = males.firstOrNull()
        // A speaker without a voice of their gender keeps the shared voice and their pitch. A second
        // woman or man who has to share the first one's voice is set a little higher or lower.
        val f = female?.let { Casting(it, 1f) } ?: shared
        val f2 = females.getOrNull(1)?.let { Casting(it, 1f) } ?: female?.let { Casting(it, SecondWomanPitch) } ?: shared
        val m = male?.let { Casting(it, 1f) } ?: shared
        val m2 = males.getOrNull(1)?.let { Casting(it, 1f) } ?: male?.let { Casting(it, SecondManPitch) } ?: shared

        // The narrator: Google's jab a little lower, as it is also the second woman's voice; on
        // other phones a voice no one else has, or else one shared a little lower.
        val used = setOf(f.voice, f2.voice, m.voice, m2.voice)
        val jab = distinct.firstOrNull { googleCode(it) == "jab" }
        val left = (females + males).firstOrNull { it !in used }
        val narrator = when {
            jab != null -> Casting(jab, if (jab in used) NarratorPitch else 1f)
            left != null -> Casting(left, 1f)
            else -> Casting(females.getOrNull(1) ?: males.getOrNull(1) ?: female ?: male, NarratorPitch)
        }

        // Words and sentences are said in the first woman's voice.
        setCast(mapOf(null to f, "F" to f, "F2" to f2, "M" to m, "M2" to m2, "N" to narrator), installed)
    }

    // Google's online voices by their three letters (htm), filled in with the cast.
    private var online: Map<String, Voice> = emptyMap()

    override fun useVoices(voices: SpeechVoices) {
        mainThread.post {
            chosen = voices
            val engine = tts
            if (engine != null && _availability.value == SpeechAvailability.Ready) castVoices(engine)
        }
    }

    /** The online copy of [voice] when the learner wants online voices and the phone is online. */
    private fun withOnline(voice: Voice?): Voice? {
        if (voice == null || !chosen.online) return voice
        val copy = googleCode(voice)?.let { online[it] } ?: return voice
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val capabilities = runCatching { connectivity?.getNetworkCapabilities(connectivity.activeNetwork) }.getOrNull()
        val isOnline = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        return if (isOnline) copy else voice
    }

    private fun setCast(cast: Map<String?, Casting>, installed: List<Voice>) {
        this.cast = cast
        voiceInUse = null
        // Logged so the voices can be checked on a phone with logcat.
        val line = "Japanese voices: " + cast.entries.joinToString(", ") { (speaker, casting) ->
            "${speaker ?: "words"}=${casting.voice?.name ?: "default"}" +
                    (casting.pitch?.let { if (it == 1f) "" else " at pitch $it" } ?: " at its pitch")
        } + "; installed: " + installed.joinToString(", ") { it.name }
        if (line != castLogged) {
            castLogged = line
            Logger.d(line)
        }
    }

    override fun refresh() {
        if (connecting) return
        val engine = tts
        // A working voice is only asked again; a missing one needs a new connection to be seen.
        if (engine != null && _availability.value == SpeechAvailability.Ready) checkLanguage(engine) else connect()
    }

    override fun speak(text: String, rate: Float, pitch: Float, speaker: String?, onDone: () -> Unit) {
        val engine = tts
        if (engine == null || _availability.value != SpeechAvailability.Ready) {
            onDone()
            return
        }
        // A new line replaces the one being said; its caller still hears that it ended.
        finishAll()
        val id = "nihonjo-${utterances++}"
        pending[id] = onDone
        val who = speaker ?: otherVoiceOnRepeat(text)
        val casting = cast[who] ?: cast[null]
        val voice = withOnline(casting?.voice)
        if (voice != null && voice != voiceInUse) {
            // A voice removed since it was cast is turned down, and the engine keeps the one it had.
            if (runCatching { engine.setVoice(voice) }.getOrNull() == TextToSpeech.SUCCESS) voiceInUse = voice
        }
        // In anime style a woman's voice is set higher and a little quicker; a man sharing it is left alone.
        val anime = animeFor(casting?.voice) && who != "M" && who != "M2"
        engine.setSpeechRate(rate * if (anime) AnimeRate else 1f)
        // A speaker in a voice of their own is said at its own pitch; one sharing a voice at theirs.
        engine.setPitch((casting?.pitch ?: pitch) * if (anime) AnimePitch else 1f)
        // The line is given whole, as Google Translate does: the voice reads the sentence as one,
        // with its own pauses at 、 and its own rise and fall. Cut into pieces, each piece was read
        // on its own and the sentence lost its tune.
        if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) finish(id)
    }

    override fun stop() {
        tts?.stop()
        finishAll()
    }

    /**
     * The speaker for a word or sentence ([text] with no speaker): the usual voice the first time,
     * and every other time it is played again in a row, the voice of the other sex. Null is the usual one.
     */
    private fun otherVoiceOnRepeat(text: String): String? {
        wordRepeats = if (text == lastWord) wordRepeats + 1 else 0
        lastWord = text
        if (wordRepeats % 2 == 0) return null
        val usual = cast[null]?.voice
        val other = if (usual != null && usual == cast["M"]?.voice) "F" else "M"
        // Only when the other one really is another voice; one voice for all keeps its own pitch.
        return other.takeIf { cast[it]?.voice != null && cast[it]?.voice != usual }
    }

    override fun synthesizeToFile(text: String, rate: Float, path: String, onDone: (Boolean) -> Unit) {
        val engine = tts
        if (engine == null || _availability.value != SpeechAvailability.Ready) {
            onDone(false)
            return
        }
        finishAll()
        val id = "nihonjo-file-${utterances++}"
        val file = java.io.File(path)
        // A finished file has more than its 44-byte header.
        pending[id] = { onDone(file.length() > 44) }
        val voice = withOnline(cast[null]?.voice)
        if (voice != null && voice != voiceInUse) {
            if (runCatching { engine.setVoice(voice) }.getOrNull() == TextToSpeech.SUCCESS) voiceInUse = voice
        }
        val anime = animeFor(cast[null]?.voice)
        engine.setSpeechRate(rate * if (anime) AnimeRate else 1f)
        engine.setPitch((cast[null]?.pitch ?: 1f) * if (anime) AnimePitch else 1f)
        if (engine.synthesizeToFile(text, Bundle(), file, id) != TextToSpeech.SUCCESS) finish(id)
    }

    override fun installVoice() {
        val install = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .apply { installEngine?.let(::setPackage) }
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

    /** Whether [voice] is said in anime style: the learner turned it on and it is a woman's voice. */
    private fun animeFor(voice: Voice?): Boolean =
        chosen.animeStyle && voice != null && genderOf(voice) == Gender.Female

    /** The voice a speaker is given, and the pitch; a null [pitch] keeps the one asked for, which tells speakers apart in a shared voice. */
    private class Casting(val voice: Voice?, val pitch: Float?)

    private enum class Gender { Female, Male }

    /** How a voice is kept in settings: Google's three letters, so it holds for its online copy too, or else its name. */
    private fun idOf(voice: Voice): String = googleCode(voice) ?: voice.name

    /** The three letters Google names a voice by: htm in ja-jp-x-htm-local. Null for other engines' voices. */
    private fun googleCode(voice: Voice): String? =
        GoogleVoiceCode.find(voice.name.lowercase())?.groupValues?.get(1)

    /** A voice's gender, by Google's name or by a "female" or "male" in the name; null when it can't be told. */
    private fun genderOf(voice: Voice): Gender? {
        googleCode(voice)?.let { code -> GoogleGenders[code]?.let { return it } }
        val name = voice.name.lowercase()
        return when {
            "female" in name -> Gender.Female
            "male" in name -> Gender.Male
            else -> null
        }
    }

    /** Where [voice] comes in [order]: the voices named there first, in that order, then any other. */
    private fun rank(voice: Voice, order: List<String>): Int {
        val code = googleCode(voice) ?: return order.size
        val index = order.indexOf(code)
        return if (index < 0) order.size else index
    }

    private companion object {
        const val GoogleEngine = "com.google.android.tts"

        val GoogleVoiceCode = Regex("-x-([a-z]{3})(-|$)")

        // Google's Japanese voices, matching its Cloud voices Standard A to D: two women, two men.
        val GoogleGenders = mapOf("htm" to Gender.Female, "jab" to Gender.Female, "jac" to Gender.Male, "jad" to Gender.Male)

        // Hana (F) is htm and Yui (F2) jab; Ren (M) is jac and Sota (M2) jad.
        val FemaleOrder = listOf("htm", "jab")
        val MaleOrder = listOf("jac", "jad")

        const val NarratorPitch = 0.95f
        const val SecondWomanPitch = 1.12f
        const val SecondManPitch = 0.88f

        // Anime style: about a sixth higher and a twentieth quicker. Much higher and the voice
        // starts to sound like a child or a machine.
        const val AnimePitch = 1.17f
        const val AnimeRate = 1.05f
    }

}
