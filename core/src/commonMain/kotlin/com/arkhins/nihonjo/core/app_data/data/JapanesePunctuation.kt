package com.arkhins.nihonjo.core.app_data.data

/**
 * Japanese text with the ASCII punctuation some example sentences were typed with made
 * Japanese: "のうち, 一人は" becomes "のうち、一人は" and a closing "." becomes "。". A comma or
 * point between digits (1,000 or 1.5) stays, and so does a sentence with Latin letters in it,
 * where the ASCII marks may belong to the English.
 */
fun String.withJapanesePunctuation(): String {
    if (none { it == ',' || it == '.' || it == '?' || it == '!' } || any { it in 'A'..'Z' || it in 'a'..'z' }) return this
    val out = StringBuilder(length)
    var i = 0
    while (i < length) {
        val c = this[i]
        val before = getOrNull(i - 1)
        val after = getOrNull(i + 1)
        val inNumber = before?.isDigit() == true && after?.isDigit() == true
        val mark = when {
            inNumber -> null
            c == ',' -> '、'
            c == '.' -> '。'
            c == '?' -> '？'
            c == '!' -> '！'
            else -> null
        }
        if (mark == null) {
            out.append(c)
            i++
        } else {
            out.append(mark)
            i++
            // The space typed after an ASCII mark has no place after a Japanese one.
            while (i < length && this[i] == ' ') i++
        }
    }
    return out.toString()
}

/**
 * The same, part by part: readings are left alone. Straight quotes typed around speech
 * ("今日…だ" "いいですよ") become 「」 as in the original, with the spaces beside them gone.
 */
fun FuriganaString.withJapanesePunctuation(): FuriganaString {
    val parts = compounds.map { it.copy(text = it.text.withJapanesePunctuation()) }
    val whole = parts.joinToString("") { it.text }
    val quotes = whole.count { it == '"' }
    if (quotes == 0 || quotes % 2 != 0 || whole.any { it in 'A'..'Z' || it in 'a'..'z' }) return FuriganaString(parts)
    var open = true
    val quoted = parts.map { part ->
        if ('"' !in part.text) return@map part
        val out = StringBuilder()
        part.text.forEach { c ->
            when {
                c == '"' -> { out.append(if (open) '「' else '」'); open = !open }
                else -> out.append(c)
            }
        }
        // Spaces next to a 「 or 」 were only there to set the straight quotes apart.
        val text = out.toString()
            .replace(Regex(" *([「」]) *"), "$1")
        part.copy(text = text)
    }.filter { it.text.isNotEmpty() || it.annotation != null }
    return FuriganaString(quoted)
}
