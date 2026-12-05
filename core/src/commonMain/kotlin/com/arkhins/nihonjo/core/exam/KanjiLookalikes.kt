package com.arkhins.nihonjo.core.exam

/** Kanji that look alike, for the wrong spellings of a 表記 question (休む, 体む). */
internal object KanjiLookalikes {

    private val map: Map<Char, String> by lazy {
        KanjiLookalikeData.entries
            .flatMap { it.split(' ') }
            .filter { it.length >= 2 }
            .associate { it[0] to it.substring(1) }
    }

    fun of(kanji: Char): String = map[kanji].orEmpty()

    /**
     * The word with one kanji swapped for a look-alike: 時間 gives 時問, 待間, 時聞... Turns go round
     * the kanji of the word, closest look-alike first, so the first few don't all change the same one.
     */
    fun misspellings(word: String, shufflePositions: Boolean = true): List<String> {
        val positions = word.indices.filter { of(word[it]).isNotEmpty() }
            .let { if (shufflePositions) it.shuffled() else it }
        if (positions.isEmpty()) return emptyList()
        val longest = positions.maxOf { of(word[it]).length }
        val result = mutableListOf<String>()
        for (rank in 0 until longest) {
            for (position in positions) {
                val alike = of(word[position]).getOrNull(rank) ?: continue
                result += word.substring(0, position) + alike + word.substring(position + 1)
            }
        }
        return result.distinct().filter { it != word }
    }

}
