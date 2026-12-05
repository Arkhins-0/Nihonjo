package com.arkhins.nihonjo.core.course

/** Kanji of a level that belong together, in the order they're taught: numbers, time, people… */
class KanjiTheme(val name: String, val japaneseName: String, val kanji: String)

/**
 * The order the course teaches each level's kanji in, theme by theme, as textbooks do: numbers,
 * time, people, places, nature, verbs, then the rest. Kanji of one theme work together, so real
 * words open sooner (三千円, 何時, 女の子), and themed sets are learned faster than random or
 * frequency order (Tinkham 1997). Within a theme the more common kanji come first, and
 * look-alikes are kept apart (人 and 入, 右 and 左, 木 and 本, 日 and 白, 大 and 天, 母 and 毎),
 * since items too similar learned together get mixed up (Tinkham 1993, Nation 2000). Numbers are
 * the exception every textbook makes: 一 二 三 build on each other.
 *
 * N5 is ordered by hand; N4 to N1 are made by dictionary/kanji_order.py from the kanji's
 * meanings, look-alikes from their shared parts. N1's kanji used mostly in names come last.
 * Kanji not listed here come after the rest, in their own order.
 */
object CourseKanjiOrder {

    /** Each level's themes, N5 first. */
    val levels: List<List<KanjiTheme>> = with(CourseKanjiOrderData) { listOf(N5, N4, N3, N2, N1) }

    private val themes: Map<String, KanjiTheme> = buildMap {
        levels.flatten().forEach { theme -> theme.kanji.forEach { getOrPut(it.toString()) { theme } } }
    }

    private val rank: Map<String, Int> = buildMap {
        levels.flatten().flatMap { theme -> theme.kanji.map(Char::toString) }
            .forEach { if (it !in this) put(it, size) }
    }

    /** The theme [kanji] is taught in, if any. */
    fun themeOf(kanji: String): KanjiTheme? = themes[kanji]

    /** [kanji] in teaching order. */
    fun sorted(kanji: List<String>): List<String> =
        kanji.withIndex()
            .sortedWith(compareBy<IndexedValue<String>>({ rank[it.value] ?: Int.MAX_VALUE }, { it.index }))
            .map { it.value }

}
