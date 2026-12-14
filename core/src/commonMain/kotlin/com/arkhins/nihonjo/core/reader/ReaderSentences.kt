package com.arkhins.nihonjo.core.reader

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable

/** A sentence a word was saved from, and when (milliseconds), so two devices' sentences can be joined. */
@Serializable
data class SavedSentence(val sentence: String, val savedAt: Long = 0)

/** Every word's saved sentence, by [wordKey]. Kept with backups and sync, like the exam history. */
@Serializable
data class ReaderSentenceBook(val byWord: Map<String, SavedSentence> = emptyMap()) {

    /** Both books together; a word saved on both sides keeps the sentence saved last. */
    fun mergedWith(other: ReaderSentenceBook): ReaderSentenceBook {
        val joined = byWord.toMutableMap()
        other.byWord.forEach { (word, theirs) ->
            val mine = joined[word]
            if (mine == null || theirs.savedAt > mine.savedAt) joined[word] = theirs
        }
        return ReaderSentenceBook(joined)
    }

    companion object {
        fun wordKey(kanji: String?, kana: String) = "${kanji.orEmpty()}|$kana"
    }
}

/**
 * The sentences words were saved from in Read anything, one per word: a card for the word shows
 * its own sentence as its example instead of one from the dictionary.
 *
 * Kept by word (kanji and kana), not by card, as cards have no place for an example: the same word
 * saved to two decks shares its sentence. Kept in a synced setting ([ReaderSentenceBook]), so
 * backups and sync carry them. Up to 1.0.1.7 they were kept apart, one setting per word, on this
 * phone only: those move into the book the first time it is read.
 */
class ReaderSentences(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val dataStore: DataStore<Preferences>
) {

    suspend fun save(kanji: String?, kana: String, sentence: String) {
        val text = sentence.trim()
        if (text.isEmpty()) return
        val book = book()
        val saved = SavedSentence(text, Clock.System.now().toEpochMilliseconds())
        appPreferences.readerSentences.set(
            ReaderSentenceBook(book.byWord + (ReaderSentenceBook.wordKey(kanji, kana) to saved))
        )
    }

    suspend fun get(kanji: String?, kana: String): String? =
        runCatching { book().byWord[ReaderSentenceBook.wordKey(kanji, kana)]?.sentence }
            .getOrNull()?.takeIf { it.isNotBlank() }

    private suspend fun book(): ReaderSentenceBook {
        moveOldSentences()
        return appPreferences.readerSentences.get()
    }

    private var oldSentencesMoved = false

    /** Sentences saved before 1.0.1.8, one setting each, go into the book and their settings are removed. */
    private suspend fun moveOldSentences() {
        if (oldSentencesMoved) return
        val old = dataStore.data.first().asMap().filterKeys { it.name.startsWith(OldKeyPrefix) }
        if (old.isNotEmpty()) {
            val moved = old.mapNotNull { (key, value) ->
                val text = (value as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                key.name.removePrefix(OldKeyPrefix) to SavedSentence(text)
            }.toMap()
            val book = appPreferences.readerSentences.get()
            // One already in the book (saved since) stays.
            appPreferences.readerSentences.set(ReaderSentenceBook(moved + book.byWord))
            dataStore.edit { settings -> old.keys.forEach { settings.remove(it) } }
        }
        oldSentencesMoved = true
    }

    companion object {

        private const val OldKeyPrefix = "reader_sentence:"

        /** Longest sentence kept; a longer one is cut down to the part around the word. */
        private const val MaxLength = 80
        private const val Ends = "。！？!?\n"

        /**
         * The sentence of [text] the word at [start] (of [length]) sits in: from the end of the
         * sentence before to its own 。, ！ or ？, or the line's end.
         */
        fun around(text: String, start: Int, length: Int): String {
            if (start !in text.indices) return ""
            var from = start
            while (from > 0 && text[from - 1] !in Ends) from--
            var to = (start + length).coerceAtMost(text.length)
            while (to < text.length && text[to] !in Ends) to++
            if (to < text.length && text[to] != '\n') to++ // keep its 。
            // Closing quotes after the end belong to it: 「行きます。」
            while (to < text.length && text[to] in "」』）)\"") to++
            var sentence = text.substring(from, to)
            if (sentence.length > MaxLength) {
                // Too long to be an example: the part around the word.
                val wordAt = start - from
                val cutFrom = (wordAt - MaxLength / 2).coerceIn(0, sentence.length - MaxLength)
                sentence = sentence.substring(cutFrom, cutFrom + MaxLength)
            }
            return sentence.trim()
        }
    }
}
