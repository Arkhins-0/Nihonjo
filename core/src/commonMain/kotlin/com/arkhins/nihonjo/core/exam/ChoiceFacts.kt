package com.arkhins.nihonjo.core.exam

import com.arkhins.nihonjo.core.app_data.ImportDeckWord

/**
 * What a wrong choice really is, for the reasons under each choice: the word a reading belongs
 * to, the word a meaning is, or the kanji a look-alike spelling swaps in (体む has 体 'body' where
 * 休む has 休 'rest').
 */
internal class ChoiceFacts(words: List<ImportDeckWord>, kanji: List<KanjiFacts>) {

    private val byKana = words.groupBy { it.kana }
    private val byWriting = words.filter { it.kanji != null }.groupBy { it.kanji!! }
    private val byMeaning = words.groupBy { shortMeaning(it.meaning) }
    private val kanjiByCharacter = kanji.associateBy { it.character }
    private val kanjiByReading = kanji.flatMap { k -> k.readings.map { it to k } }.groupBy({ it.first }, { it.second })
    private val kanjiByMeaning = kanji.groupBy { it.meaning }

    /** 傘（かさ）, or the kana alone for a word without kanji. */
    fun name(word: ImportDeckWord): String = word.kanji?.let { "$it（${word.kana}）" } ?: word.kana

    /** " 'umbrella'" to follow a word, or nothing. */
    fun meaningOf(word: ImportDeckWord): String = shortMeaning(word.meaning)?.let { " '$it'" }.orEmpty()

    fun meaningOf(kanji: KanjiFacts): String = shortMeaning(kanji.meaning)?.let { " '$it'" }.orEmpty()

    fun reading(kana: String): String? = byKana[kana]?.firstOrNull()?.let {
        "$kana is the reading of ${name(it)}${meaningOf(it)}."
    }

    fun spelling(written: String, right: String): String? =
        byWriting[written]?.firstOrNull()?.let { "$written is ${name(it)}${meaningOf(it)}." } ?: swapped(written, right)

    fun meaning(meaning: String): String? = byMeaning[meaning]?.firstOrNull()?.let { "'$meaning' is ${name(it)}." }

    fun word(written: String): String? = (byWriting[written] ?: byKana[written])?.firstOrNull()?.let {
        "${name(it)} means${meaningOf(it).ifEmpty { " something else" }}."
    }

    fun kanjiReading(reading: String): String? = kanjiByReading[reading]?.firstOrNull()?.let {
        "$reading is a reading of ${it.character}${meaningOf(it)}."
    }

    fun kanjiMeaning(meaning: String): String? = kanjiByMeaning[meaning]?.firstOrNull()?.let { "'$meaning' is ${it.character}." }

    /** A spelling one kanji away from the right one: which kanji was swapped for which. */
    private fun swapped(written: String, right: String): String? {
        if (written.length != right.length) return null
        val at = written.indices.filter { written[it] != right[it] }.singleOrNull() ?: return null
        val wrong = written[at].toString()
        val correct = right[at].toString()
        val wrongMeaning = kanjiByCharacter[wrong]?.let(::meaningOf)?.let { " means$it" }.orEmpty()
        return "$wrong$wrongMeaning; this word is written with $correct${kanjiByCharacter[correct]?.let(::meaningOf).orEmpty()}."
    }

}
