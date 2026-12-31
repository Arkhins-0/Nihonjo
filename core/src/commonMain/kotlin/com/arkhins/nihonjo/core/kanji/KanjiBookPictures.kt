package com.arkhins.nihonjo.core.kanji

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A kanji's picture from one of the owner's own kanji books, and the book's hint for it. */
class BookPicture(val source: String, val image: ByteArray, val hint: String?)

@Serializable
data class BookPictureEntry(val source: String, val file: String, val hint: String? = null)

@Serializable
data class BookPicturesIndex(val kanji: Map<String, List<BookPictureEntry>> = emptyMap())

/**
 * Pictures from the owner's own kanji books, for the owner's alpha only. The pack is never in the
 * repository or in a release: only the alpha is built with it, and the alpha sets [reader] to read
 * its files. Everywhere else [reader] stays null and no kanji has book pictures.
 */
object KanjiBookPictures {

    /** Reads a file of the pack ("index.json", "kme/4f11.webp"), or null where there is none. */
    var reader: (suspend (String) -> ByteArray?)? = null

    /** Books no longer shown, though a pack downloaded before may still hold their pictures. */
    private val RetiredSources = setOf("SonnaKanji")

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private var index: BookPicturesIndex? = null

    suspend fun of(kanji: String): List<BookPicture> {
        val read = reader ?: return emptyList()
        val entries = mutex.withLock {
            index ?: (read("index.json")?.let { runCatching { json.decodeFromString<BookPicturesIndex>(it.decodeToString()) }.getOrNull() }
                ?: BookPicturesIndex()).also { index = it }
        }.kanji[kanji].orEmpty().filter { it.source !in RetiredSources }
        return entries.mapNotNull { entry -> read(entry.file)?.let { BookPicture(entry.source, it, entry.hint) } }
    }
}
