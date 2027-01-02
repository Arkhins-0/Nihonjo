package com.arkhins.nihonjo.core.kanji

import com.arkhins.nihonjo.Res
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** Which old script each kanji's bundled picture is in: o oracle bone, b bronze, g large seal, s small seal. */
@Serializable
data class AncientFormsIndex(val kanji: Map<String, String> = emptyMap())

/**
 * How a kanji was first written: its oldest known form, which for many kanji is still a drawing of
 * the thing. The images are in the public domain, from Wikimedia Commons' Ancient Chinese
 * Characters project. They are the picture for a kanji that has no drawing of its own.
 */
object AncientKanjiForms {

    const val Source = "Ancient form"

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private var index: Map<String, String>? = null

    suspend fun of(kanji: String): BookPicture? {
        val script = mutex.withLock {
            index ?: (read("index.json")?.let { bytes ->
                runCatching { json.decodeFromString<AncientFormsIndex>(bytes.decodeToString()).kanji }.getOrNull()
            } ?: emptyMap()).also { index = it }
        }[kanji] ?: return null
        val image = read(fileOf(kanji)) ?: return null
        return BookPicture(source = Source, image = image, hint = hintOf(script))
    }

    /** The image's file name: the kanji's code point in hex, so "日" is "65e5.png". */
    fun fileOf(kanji: String): String = kanji.firstOrNull()?.code?.toString(16)?.padStart(4, '0') + ".png"

    /** One plain line on what the picture is, with the script's name marked as a book's bold word is. */
    fun hintOf(script: String): String = when (script) {
        "o" -> "How it was first written: carved on **oracle bones**, over 3,000 years ago."
        "b" -> "How it was first written: cast in **bronze**, about 3,000 years ago."
        "g" -> "An early way of writing it: the **large seal** script, about 2,500 years ago."
        else -> "An early way of writing it: the **small seal** script, about 2,200 years ago."
    }

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun read(name: String): ByteArray? =
        runCatching { Res.readBytes("files/kanji_ancient/$name") }.getOrNull()
}
