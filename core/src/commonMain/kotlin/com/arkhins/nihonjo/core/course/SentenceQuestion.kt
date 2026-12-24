package com.arkhins.nihonjo.core.course

import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.Sentence
import com.arkhins.nihonjo.core.app_data.data.FuriganaStringCompound
import com.arkhins.nihonjo.core.app_data.data.ReadingType
import kotlin.random.Random

/** One of the unit's sentences, asked as on the test when one of its words can be asked. */
data class UnitSentence(
    val sentence: Sentence,
    val question: WordReadingQuestion? = null
)

/**
 * The test's first question (漢字読み): a word of the sentence is underlined and its reading is
 * picked from four. [parts] are the compounds of the sentence's furigana that make the word.
 */
data class WordReadingQuestion(
    val parts: IntRange,
    val answer: String,
    val choices: List<String>
)

/** The word of [sentence] with [kanji] in it, asked for its reading; null when none can be. */
suspend fun readingQuestion(sentence: Sentence, kanji: Char, appData: AppDataRepository): WordReadingQuestion? {
    val compounds = sentence.furigana.compounds
    val index = compounds.indexOfFirst { kanji in it.text && it.annotation != null }
    if (index < 0) return null
    val word = compounds[index]
    val reading = word.annotation ?: return null
    val readings = appData.getReadings(kanji.toString())

    // Only a reading the dictionary agrees with is asked: a few sentences carry a wrong one.
    val stems = readings.keys.map { readingStem(it) }.toSet()
    val bound: Boolean
    if (word.text.length == 1) {
        if (reading !in stems) return null
        // A kun reading with kana after it (ふる.い) is asked with them: 古い, as the test underlines.
        bound = readings.any { (written, type) -> type == ReadingType.KUN && '.' in written && readingStem(written) == reading }
    } else {
        val forms = appData.findWordForms(listOf(word.text))[word.text].orEmpty()
        if (forms.none { it.kana == reading }) return null
        bound = false
    }
    val next = compounds.getOrNull(index + 1)
    val tail = next?.takeIf { bound && it.annotation == null && it.text.length in 1..3 && it.text.all(::isHiragana) }
    val suffix = tail?.text.orEmpty()
    val parts = if (tail != null) index..index + 1 else index..index

    val random = Random(sentence.value.hashCode())
    val wrong = buildList {
        // The test's traps: the kanji's other readings, then the reading a sound off.
        if (word.text.length == 1) addAll(stems.filter { it != reading && it.isNotEmpty() }.shuffled(random).take(1))
        addAll(nearReadings(reading).shuffled(random))
        addAll(appData.getCharacterReadingsOfLength(reading.length, 8).map(::readingStem).shuffled(random))
    }.filter { it != reading && it.isNotEmpty() }.distinct().take(3)
    if (wrong.size < 3) return null
    val answer = reading + suffix
    return WordReadingQuestion(
        parts = parts,
        answer = answer,
        choices = (wrong.map { it + suffix } + answer).shuffled(random)
    )
}

/** A dictionary reading (かえ.る, -ふる.す, コ) as written over the kanji: かえ, ふる, こ. */
internal fun readingStem(reading: String): String =
    hiragana(reading.substringBefore('.').replace("-", ""))

private fun hiragana(text: String): String =
    text.map { if (it in 'ァ'..'ヶ') (it.code - 0x60).toChar() else it }.joinToString("")

private fun isHiragana(c: Char) = c in 'ぁ'..'ゖ' || c == 'ー'

private val voiced = mapOf(
    'か' to "が", 'き' to "ぎ", 'く' to "ぐ", 'け' to "げ", 'こ' to "ご",
    'さ' to "ざ", 'し' to "じ", 'す' to "ず", 'せ' to "ぜ", 'そ' to "ぞ",
    'た' to "だ", 'ち' to "ぢ", 'つ' to "づ", 'て' to "で", 'と' to "ど",
    'は' to "ばぱ", 'ひ' to "びぴ", 'ふ' to "ぶぷ", 'へ' to "べぺ", 'ほ' to "ぼぽ"
)
private val unvoiced: Map<Char, Char> = voiced.flatMap { (plain, marked) -> marked.map { it to plain } }.toMap()
private val small = mapOf('ゃ' to 'や', 'ゅ' to 'ゆ', 'ょ' to 'よ')
private const val ORow = "おこごそぞとどのほぼぽもよょろを"
private const val URow = "うくぐすずつづぬふぶぷむゆゅる"
private const val ERow = "えけげせぜてでねへべぺめれ"
/** Kana a small っ can come before. */
private const val Geminates = "かきくけこさしすせそたちつてとぱぴぷぺぽ"

/**
 * Readings a sound away from [reading], the slips the test's wrong answers are made of: a long
 * vowel added or dropped (こう, こ), a sound voiced or not (か, が), a small っ or ゃゅょ or not.
 */
fun nearReadings(reading: String): List<String> {
    val out = linkedSetOf<String>()
    val r = reading
    for (i in r.indices) {
        val c = r[i]
        val after = r.getOrNull(i + 1)
        // Long vowels.
        if ((c in ORow || c in URow) && after == 'う') out += r.removeRange(i + 1, i + 2)
        else if ((c in ORow || c in URow) && after != 'う' && after !in small.keys) out += r.substring(0, i + 1) + "う" + r.substring(i + 1)
        if (c in ERow && after == 'い') out += r.removeRange(i + 1, i + 2)
        // Voiced or not.
        voiced[c]?.forEach { out += r.substring(0, i) + it + r.substring(i + 1) }
        unvoiced[c]?.let { out += r.substring(0, i) + it + r.substring(i + 1) }
        // Small っ.
        if (c == 'っ') out += r.removeRange(i, i + 1)
        else if (i > 0 && c in Geminates && r[i - 1] != 'っ' && r[i - 1] != 'ん') out += r.substring(0, i) + "っ" + r.substring(i)
        // Small ゃゅょ, written full size.
        small[c]?.let { out += r.substring(0, i) + it + r.substring(i + 1) }
        // ん dropped.
        if (c == 'ん' && r.length > 2) out += r.removeRange(i, i + 1)
    }
    out -= reading
    return out.filter { it.isNotEmpty() && it.first() != 'っ' && it.first() != 'ん' }
}

/** For a question's parts: the compounds as they are asked, the word's reading hidden. */
fun List<FuriganaStringCompound>.withHiddenReading(parts: IntRange): List<FuriganaStringCompound> =
    mapIndexed { i, part -> if (i in parts) FuriganaStringCompound(part.text) else part }
