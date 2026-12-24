package com.arkhins.nihonjo.core.course

import kotlin.math.ceil

/**
 * How much of a text has to be known to read it with ease: about 95% of its running words
 * (Laufer and Ravenhorst-Kalovski, 2010). Below that, reading turns into decoding.
 */
const val ReadableShare = 0.95

/**
 * How many more kanji must be met before [text] can be read: it opens once [ReadableShare] of
 * its kanji, each counted every time it is written, are in [met]. Only kanji in [taught] count;
 * the kanji of harder levels are read from their furigana, as on the test papers. The kanji
 * written most often are counted first, so this is the fewest that would open it.
 */
fun kanjiToGoBeforeReading(text: String, met: Set<Char>, taught: Set<Char>): Int =
    kanjiThatOpenReading(text, met, taught).size

/**
 * The kanji [kanjiToGoBeforeReading] counts: the fewest unmet kanji that open [text], the one
 * written most often first. Empty when it can be read already.
 */
fun kanjiThatOpenReading(text: String, met: Set<Char>, taught: Set<Char>): List<Char> {
    val counted = stripFuriganaMarkup(text).filter { it in taught }
    if (counted.isEmpty()) return emptyList()
    val needed = ceil(counted.length * ReadableShare).toInt()
    var known = counted.count { it in met }
    if (known >= needed) return emptyList()
    val unmet = counted.filter { it !in met }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
    val opening = mutableListOf<Char>()
    for ((kanji, times) in unmet) {
        known += times
        opening += kanji
        if (known >= needed) break
    }
    return opening
}

/**
 * Reviews a day for each new card a day, once the reviews have built up: the usual rule of
 * thumb for spaced repetition at about 90% recall.
 */
const val ReviewsPerNewCard = 10

/** Never fewer reviews than this make a catch-up day. */
const val CatchUpMinimum = 150

/**
 * New cards wait while this many reviews are due: a day and a half's worth at [newPerDay]
 * new a day. A backlog left to grow is how a course gets dropped, so it is cleared first.
 */
fun catchUpAt(newPerDay: Int): Int = maxOf(CatchUpMinimum, newPerDay * ReviewsPerNewCard * 3 / 2)

/**
 * Minutes a day at [newPerDay] new items once the reviews have built up: about half a minute
 * to learn each new one and eight seconds for each review.
 */
fun dailyMinutes(newPerDay: Int): Int = (newPerDay * 30 + newPerDay * ReviewsPerNewCard * 8 + 59) / 60

/** Above this many minutes a day the pace is called out as hard to keep up. */
const val HeavyDayMinutes = 60
