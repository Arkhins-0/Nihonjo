package com.arkhins.nihonjo.core.reader

import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.WordForm
import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.app_data.data.FuriganaStringCompound
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord

/**
 * A piece of a text being read: a word found in the dictionary (with the form it was found as,
 * which may be its dictionary form, and furigana over its kanji) or plain text around it.
 */
data class ReaderPiece(
    val text: String,
    val start: Int,
    val furigana: FuriganaString? = null,
    val match: WordForm? = null
)

/**
 * Reads Japanese text the way a learner's eye does: from each kanji or katakana word it takes
 * the longest piece the dictionary knows, undoing verb and adjective endings (書いて is 書く),
 * and puts the dictionary's reading over its kanji. Hiragana between words stays plain, but any
 * spot can be looked up with [lookUp], so kana words and particles can be tapped too.
 *
 * Readings come from the dictionary, not the sentence, so a word with several readings shows its
 * most common one.
 */
class TextReader(private val appData: AppDataRepository) {

    /** The text as pieces, in order, covering all of it. */
    suspend fun read(text: String): List<ReaderPiece> {
        // Every stretch that might be a word, from each place a word can start, and the forms it may come from.
        val starts = text.indices.filter { isWordStart(text, it) }
        val spans = starts.associateWith { start -> spansFrom(text, start) }
        val forms = spans.values.flatten().flatMap { Deinflection.candidates(it) }
        val found = appData.findWordForms(forms)

        val pieces = mutableListOf<ReaderPiece>()
        val plain = StringBuilder()
        var plainStart = 0
        fun flushPlain() {
            if (plain.isNotEmpty()) pieces += ReaderPiece(plain.toString(), plainStart)
            plain.clear()
        }

        var i = 0
        while (i < text.length) {
            val match = spans[i]?.firstNotNullOfOrNull { span -> bestMatch(span, found)?.let { span to it } }
            if (match == null) {
                if (plain.isEmpty()) plainStart = i
                plain.append(text[i])
                i++
                continue
            }
            flushPlain()
            val (surface, form) = match
            pieces += ReaderPiece(surface, i, furiganaFor(surface, form), form)
            i += surface.length
        }
        flushPlain()
        return pieces
    }

    /** The whole of [text] as one furigana string: readings over its kanji words, the rest plain. */
    suspend fun furigana(text: String): FuriganaString = FuriganaString(
        read(text).flatMap { piece -> piece.furigana?.compounds ?: listOf(FuriganaStringCompound(piece.text)) }
    )

    /**
     * The word starting at [at]: the longest stretch from there that is a word or a form of one,
     * and what it was found as. Null when nothing there is in the dictionary.
     */
    suspend fun lookUp(text: String, at: Int): Pair<String, WordForm>? {
        if (at !in text.indices || !text[at].isJapanese()) return null
        val spans = spansFrom(text, at)
        val found = appData.findWordForms(spans.flatMap { Deinflection.candidates(it) })
        return spans.firstNotNullOfOrNull { span ->
            Deinflection.candidates(span).firstNotNullOfOrNull { form -> found[form]?.firstOrNull() }?.let { span to it }
        }
    }

    /** The word itself and its reading, for the card shown when a word is tapped. */
    suspend fun word(form: WordForm): JapaneseWord? = appData.getWord(
        id = form.entryId,
        kanjiReading = form.form.takeUnless { form.isKana },
        kanaReading = form.kana
    )

    /** The best word for [span], or null: the span itself first, then its dictionary forms. */
    private fun bestMatch(span: String, found: Map<String, List<WordForm>>): WordForm? {
        val kanjiRun = span.takeWhile { it.isKanji() }.length
        // 今日は and 日本では are words or nearly, but in a text the は and では are particles.
        if (kanjiRun > 0 && span.length > kanjiRun) {
            val tail = span.substring(kanjiRun)
            if (tail.length <= 2 && tail.all { it in Particles }) return null
        }
        return Deinflection.candidates(span).firstNotNullOfOrNull { found[it]?.firstOrNull() }
            // A kanji word must be found as one: kana alone (の, は) don't make a kanji word.
            ?.takeIf { kanjiRun == 0 || !it.isKana || it.form == span }
    }

    /**
     * The furigana over [surface]: the dictionary form's readings over the kanji the two share,
     * the rest plain (食べました takes た over 食 from 食べる).
     */
    private fun furiganaFor(surface: String, form: WordForm): FuriganaString? {
        if (surface.none { it.isKanji() }) return null
        val dictionary = form.form
        // The kanji part and its kana: the kana after the last kanji are the same in both.
        val lastKanji = dictionary.indexOfLast { it.isKanji() }
        if (lastKanji < 0) return null
        val okurigana = dictionary.substring(lastKanji + 1)
        val stemReading = if (okurigana.isNotEmpty() && form.kana.endsWith(okurigana)) form.kana.dropLast(okurigana.length) else form.kana
        val stem = dictionary.substring(0, lastKanji + 1)
        if (!surface.startsWith(stem)) return null
        // 来る is read こ, き or く by what follows: 来ない, 来ます, 来れば.
        if (dictionary == "来る") {
            val next = surface.getOrNull(1)
            val reading = when (next) {
                'な', 'よ', 'さ', 'ら', 'い' -> "こ"
                'ま', 'た', 'て' -> "き"
                else -> "く"
            }
            return FuriganaString(listOf(FuriganaStringCompound("来", reading)) +
                    surface.substring(1).takeIf { it.isNotEmpty() }?.let { listOf(FuriganaStringCompound(it)) }.orEmpty())
        }
        val compounds = splitReading(stem, stemReading)
        val rest = surface.substring(stem.length)
        return FuriganaString(if (rest.isEmpty()) compounds else compounds + FuriganaStringCompound(rest))
    }

    /**
     * The stem's reading split where kana sit between its kanji (取り扱い: と + り + あつか + い),
     * so each kanji part gets its own reading; the whole stem over one reading otherwise.
     */
    private fun splitReading(stem: String, reading: String): List<FuriganaStringCompound> {
        val parts = mutableListOf<Pair<String, Boolean>>()
        stem.forEach { c ->
            val kanji = c.isKanji()
            if (parts.isNotEmpty() && parts.last().second == kanji) parts[parts.lastIndex] = (parts.last().first + c) to kanji
            else parts += c.toString() to kanji
        }
        if (parts.size == 1) return listOf(FuriganaStringCompound(stem, reading))
        // Find each kana part in the reading, in order, and give the kanji the reading between.
        val result = mutableListOf<FuriganaStringCompound>()
        var at = 0
        parts.forEachIndexed { index, (text, kanji) ->
            if (!kanji) {
                result += FuriganaStringCompound(text)
                at += text.length
                return@forEachIndexed
            }
            val nextKana = parts.getOrNull(index + 1)?.first
            val end = if (nextKana == null) reading.length else reading.indexOf(nextKana, startIndex = at + 1)
            if (end <= at) return listOf(FuriganaStringCompound(stem, reading))
            result += FuriganaStringCompound(text, reading.substring(at, end))
            at = end
        }
        return result
    }

    /** Stretches from [start] that might be a word, longest first, never across punctuation or spaces. */
    private fun spansFrom(text: String, start: Int): List<String> {
        var end = start
        while (end < text.length && end - start < MaxWordLength && text[end].isJapanese()) end++
        return (end downTo start + 1).map { text.substring(start, it) }
    }

    /** A word can start at a kanji, or at katakana that doesn't follow katakana. */
    private fun isWordStart(text: String, at: Int): Boolean {
        val c = text[at]
        return c.isKanji() || (c.isKatakana() && (at == 0 || !text[at - 1].isKatakana()))
    }

    private companion object {
        const val MaxWordLength = 10
        val Particles = setOf('は', 'を', 'の', 'へ', 'も', 'に', 'と', 'で', 'が')
    }
}

private fun Char.isKanji(): Boolean = this in '一'..'鿿' || this in '㐀'..'䶿' || this == '々' || this == '〆'
private fun Char.isKatakana(): Boolean = this in 'ァ'..'ヺ' || this == 'ー'
private fun Char.isHiragana(): Boolean = this in 'ぁ'..'ゖ'
private fun Char.isJapanese(): Boolean = isKanji() || isKatakana() || isHiragana()
