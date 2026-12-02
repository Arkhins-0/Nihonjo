package com.arkhins.nihonjo.core.course

import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.app_data.data.FuriganaStringCompound

private fun isKanji(c: Char): Boolean =
    c in '一'..'鿿' || c in '㐀'..'䶿' || c == '々' || c == '〆' || c == 'ヶ'

/**
 * Parse course text markup, where a reading in brackets follows the kanji
 * run it belongs to: `私[わたし]は学生[がくせい]です。`
 */
fun parseFuriganaMarkup(text: String): FuriganaString {
    val compounds = mutableListOf<FuriganaStringCompound>()
    val plain = StringBuilder()
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c == '[') {
            val end = text.indexOf(']', i)
            // Take the kanji run just written as the annotated base.
            var start = plain.length
            while (start > 0 && isKanji(plain[start - 1])) start--
            if (end > i && start < plain.length) {
                val base = plain.substring(start)
                plain.setLength(start)
                if (plain.isNotEmpty()) compounds.add(FuriganaStringCompound(plain.toString()))
                plain.setLength(0)
                compounds.add(FuriganaStringCompound(base, text.substring(i + 1, end)))
                i = end + 1
                continue
            }
        }
        plain.append(c)
        i++
    }
    if (plain.isNotEmpty()) compounds.add(FuriganaStringCompound(plain.toString()))
    return FuriganaString(compounds)
}

fun stripFuriganaMarkup(text: String): String =
    parseFuriganaMarkup(text).compounds.joinToString("") { it.text }
