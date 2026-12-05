package com.arkhins.nihonjo.core.speech

/** A piece of a line to say, then a silence of [pauseMillis] before the next. */
data class SpeechPiece(val text: String, val pauseMillis: Long)

private const val CommaPauseMillis = 250L
private const val StopPauseMillis = 450L

private val Commas = setOf('、', '，', ',')
private val Stops = setOf('。', '．', '！', '？', '!', '?', '…')

/** Closing quotes and brackets stay with the piece they close. */
private val Closers = setOf('」', '』', '）', ')', '】', '〉', '》', '"', '”')

/**
 * The line cut after each 、 and 。, with a short pause after a comma and a longer one after a
 * full stop, so a voice that runs through them still breathes there. Slower speech pauses
 * longer ([rate] below 1). The last piece has no pause after it.
 */
fun speechPieces(text: String, rate: Float = 1f): List<SpeechPiece> {
    val scale = 1f / rate.coerceIn(0.5f, 2f)
    val pieces = mutableListOf<SpeechPiece>()
    val current = StringBuilder()
    var pause = 0L
    var index = 0
    while (index < text.length) {
        val char = text[index]
        current.append(char)
        index++
        val mark = when (char) {
            in Commas -> CommaPauseMillis
            in Stops -> StopPauseMillis
            else -> 0L
        }
        if (mark == 0L) continue
        // Marks in a row (！？, 。」) end one piece; the longest pause wins.
        pause = maxOf(pause, mark)
        while (index < text.length && (text[index] in Closers || text[index] in Commas || text[index] in Stops)) {
            val next = text[index]
            if (next in Stops) pause = maxOf(pause, StopPauseMillis)
            current.append(next)
            index++
        }
        if (current.isNotBlank()) pieces += SpeechPiece(current.toString(), (pause * scale).toLong())
        current.clear()
        pause = 0L
    }
    if (current.isNotBlank()) pieces += SpeechPiece(current.toString(), 0L)
    // Nothing follows the last piece, so it needs no silence.
    if (pieces.isNotEmpty()) pieces[pieces.lastIndex] = pieces.last().copy(pauseMillis = 0L)
    return pieces
}
