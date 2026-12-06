package com.arkhins.nihonjo.core.course

import kotlinx.serialization.Serializable

/**
 * Pitch accent: which morae of a word are said high. The data is course content,
 * files/course/pitch_accents.json: an extract of Kanjium (CC BY-SA 4.0) for the words in the app's
 * decks, for each word the mora after which the pitch falls, 0 when it doesn't fall in it (平板).
 */

/** files/course/pitch_accents.json: "kanji|kana" to its accents. */
@Serializable
data class PitchAccentsFile(val source: String = "", val words: Map<String, List<Int>> = emptyMap())

object PitchAccent {

    /** The accents of a word in [table], the usual one first; empty when it isn't known. */
    fun of(table: Map<String, List<Int>>, kanji: String?, kana: String): List<Int> =
        table[key(kanji, kana)].orEmpty()

    fun key(kanji: String?, kana: String) = "${kanji.orEmpty()}|$kana"

    /** The word split into morae: a small ゃ, ゅ, ょ or ぁ joins the kana before it; っ, ん and ー count alone. */
    fun morae(kana: String): List<String> {
        val out = mutableListOf<String>()
        kana.forEach { c ->
            if (c in SmallKana && out.isNotEmpty()) out[out.lastIndex] = out.last() + c else out += c.toString()
        }
        return out
    }

    /**
     * Whether each mora is high, for a word of [count] morae falling after mora [accent]: 0 rises
     * after the first and stays high; 1 starts high and falls; any other falls after that mora.
     */
    fun highs(count: Int, accent: Int): List<Boolean> = List(count) { i ->
        when {
            accent == 1 -> i == 0
            i == 0 -> false
            accent == 0 -> true
            else -> i < accent
        }
    }

    /** The pattern's name, as dictionaries give it. */
    fun name(count: Int, accent: Int): String = when {
        accent == 0 -> "flat (平板)"
        accent == 1 -> "high first (頭高)"
        accent >= count -> "falls after the word (尾高)"
        else -> "falls in the middle (中高)"
    }

    private val SmallKana = "ゃゅょぁぃぅぇぉゎャュョァィゥェォヮ".toSet()
}
