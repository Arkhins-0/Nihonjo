package com.arkhins.nihonjo.core.japanese

/**
 * Typed romaji to kana, for the dictionary: "taberu" finds たべる.
 * Takes Hepburn and the common keyboard spellings (shi/si, chi/ti, tsu/tu, fu/hu, ji/zi,
 * ja/jya/zya), n before a consonant or as n', doubled consonants as っ, and long vowels
 * as typed ("toukyou", "koohii"; a dash becomes ー).
 */
object Romaji {

    private val syllables: Map<String, String> = buildMap {
        // Vowels
        put("a", "あ"); put("i", "い"); put("u", "う"); put("e", "え"); put("o", "お")

        // Plain rows: consonant + vowel
        val rows = mapOf(
            "k" to "かきくけこ", "g" to "がぎぐげご",
            "s" to "さしすせそ", "z" to "ざじずぜぞ",
            "t" to "たちつてと", "d" to "だぢづでど",
            "n" to "なにぬねの", "h" to "はひふへほ",
            "b" to "ばびぶべぼ", "p" to "ぱぴぷぺぽ",
            "m" to "まみむめも", "r" to "らりるれろ",
            "l" to "らりるれろ"
        )
        rows.forEach { (consonant, kana) ->
            "aiueo".forEachIndexed { index, vowel -> put("$consonant$vowel", kana[index].toString()) }
        }
        put("ya", "や"); put("yu", "ゆ"); put("yo", "よ")
        put("wa", "わ"); put("wo", "を"); put("wi", "うぃ"); put("we", "うぇ")

        // Hepburn spellings
        put("shi", "し"); put("chi", "ち"); put("tsu", "つ"); put("fu", "ふ"); put("ji", "じ")
        put("fa", "ふぁ"); put("fi", "ふぃ"); put("fe", "ふぇ"); put("fo", "ふぉ")

        // Contracted sounds: きゃ, しゃ, ちゃ…
        val small = mapOf("a" to "ゃ", "u" to "ゅ", "o" to "ょ")
        val yRows = mapOf(
            "ky" to "き", "gy" to "ぎ", "sy" to "し", "zy" to "じ", "ty" to "ち",
            "cy" to "ち", "dy" to "ぢ", "ny" to "に", "hy" to "ひ", "by" to "び",
            "py" to "ぴ", "my" to "み", "ry" to "り", "ly" to "り",
            "sh" to "し", "ch" to "ち", "j" to "じ", "jy" to "じ"
        )
        yRows.forEach { (start, kana) ->
            small.forEach { (vowel, smallKana) -> put("$start$vowel", kana + smallKana) }
        }
        put("she", "しぇ"); put("che", "ちぇ"); put("je", "じぇ")
    }

    private const val Vowels = "aiueo"

    /** The hiragana for [input], or null when it isn't all romaji ("eat" is not). */
    fun toHiragana(input: String): String? {
        val text = normalized(input).lowercase()
        if (text.isEmpty()) return null
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            val next = text.getOrNull(i + 1)

            if (c == '-') {
                out.append('ー'); i++; continue
            }
            if (c == '\'') {
                i++; continue
            }
            // Hepburn m before b, p or m is ん: shimbun, tempura, sempai
            if (c == 'm' && next != null && next in "bpm") {
                out.append('ん'); i++; continue
            }

            if (c == 'n') {
                when {
                    // n' and a final n are ん
                    next == null -> { out.append('ん'); i++; continue }
                    next == '\'' -> { out.append('ん'); i += 2; continue }
                    // "nn": ん, and the second n starts the next syllable only if a vowel follows
                    next == 'n' -> {
                        val after = text.getOrNull(i + 2)
                        out.append('ん')
                        i += if (after != null && (after in Vowels || after == 'y')) 1 else 2
                        continue
                    }
                    // n before any other consonant is ん
                    next !in Vowels && next != 'y' -> { out.append('ん'); i++; continue }
                }
            }

            // A doubled consonant ("kitte", "matcha") is a small っ
            if (next != null && c !in Vowels && c.isLetter() &&
                (c == next || (c == 't' && next == 'c' && text.getOrNull(i + 2) == 'h'))
            ) {
                out.append('っ'); i++; continue
            }

            val match = (3 downTo 1).firstNotNullOfOrNull { length ->
                if (i + length > text.length) null
                else syllables[text.substring(i, i + length)]?.let { it to length }
            } ?: return null
            out.append(match.first)
            i += match.second
        }
        return out.toString()
    }

    /**
     * The same kana in katakana: たべる → タベル. A vowel that lengthens the one before it
     * becomes ー, as loanwords are written: こおひい → コーヒー. Anything else is left as it is.
     */
    fun toKatakana(hiragana: String): String = buildString {
        hiragana.forEachIndexed { index, c ->
            val before = vowelOf(hiragana.getOrNull(index - 1))
            val long = before != null && c in "あいうえお" &&
                (vowelOf(c) == before || (c == 'う' && before == 'o'))
            append(
                when {
                    long -> 'ー'
                    c in 'ぁ'..'ゖ' -> hiraganaToKatakana(c)
                    else -> c
                }
            )
        }
    }

    private val vowelRows = mapOf(
        'a' to "あかさたなはまやらわがざだばぱ",
        'i' to "いきしちにひみりぎじぢびぴ",
        'u' to "うくすつぬふむゆるぐずづぶぷ",
        'e' to "えけせてねへめれげぜでべぺ",
        'o' to "おこそとのほもよろをごぞどぼぽ"
    )

    /** The vowel a kana ends in; small ゃゅょ give theirs. */
    private fun vowelOf(c: Char?): Char? = when (c) {
        null -> null
        'ゃ' -> 'a'
        'ゅ' -> 'u'
        'ょ' -> 'o'
        else -> vowelRows.entries.firstOrNull { c in it.value }?.key
    }

    /** True when the text is typed in Latin letters, so it may be English or romaji. */
    fun isLatin(input: String): Boolean {
        val text = normalized(input)
        return text.isNotEmpty() && text.any { it in 'a'..'z' || it in 'A'..'Z' } &&
            text.all { it in 'a'..'z' || it in 'A'..'Z' || it == ' ' || it == '\'' || it == '-' }
    }
}

/** Typed text with the curly apostrophe some keyboards insert made plain: kan’i → kan'i. */
private fun normalized(input: String): String = input.trim().replace('’', '\'').replace('‘', '\'')

/** Finds [text] as whole words in English, ignoring case: "eat" in "to eat", not in "great". */
fun englishWordPattern(text: String): Regex =
    Regex("(?<![A-Za-z])" + Regex.escape(text.trim()) + "(?![A-Za-z])", RegexOption.IGNORE_CASE)
