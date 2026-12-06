package com.arkhins.nihonjo.core.reader

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first

/**
 * The sentences words were saved from in Read anything, one per word: a card for the word shows
 * its own sentence as its example instead of one from the dictionary.
 *
 * Kept by word (kanji and kana), not by card, as cards have no place for an example: the same word
 * saved to two decks shares its sentence. Kept with the settings on this phone, outside the card
 * database, so backups and sync don't carry them.
 */
class ReaderSentences(private val dataStore: DataStore<Preferences>) {

    suspend fun save(kanji: String?, kana: String, sentence: String) {
        val text = sentence.trim()
        if (text.isEmpty()) return
        dataStore.edit { it[key(kanji, kana)] = text }
    }

    suspend fun get(kanji: String?, kana: String): String? =
        runCatching { dataStore.data.first()[key(kanji, kana)] }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun key(kanji: String?, kana: String) = stringPreferencesKey("reader_sentence:${kanji.orEmpty()}|$kana")

    companion object {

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
