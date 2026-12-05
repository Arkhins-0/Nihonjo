package com.arkhins.nihonjo.core.app_data.data

data class CharacterRadical(
    val character: String,
    val radical: String,
    val startPosition: Int,
    val strokesCount: Int
)

/** A part a kanji is made of and which of the kanji's strokes (from 0) it takes. */
data class KanjiPart(val radical: String, val strokeIndices: Set<Int>) {
    val strokes: Int get() = strokeIndices.size
}

/**
 * The parts [character] is made of, as a learner would name them. The stroke data splits some
 * parts in two (the box of 四 is drawn as strokes 1–2 and then 5) and lists parts inside parts
 * (the ノ of 儿, the 口 of 言), so a piece lying wholly inside another is left out first, and then
 * the pieces of one part are joined: 四 is 囗 (3 strokes) and 儿 (2), not 囗 2, ノ 1 and 儿 2; 語
 * is 言 and 吾.
 */
fun List<CharacterRadical>.kanjiParts(character: String): List<KanjiPart> {
    val pieces = filter { it.radical != character && it.strokesCount > 0 }
        .map { it.radical to (it.startPosition until it.startPosition + it.strokesCount).toSet() }
    val outer = pieces.filterIndexed { index, (radical, strokes) ->
        pieces.withIndex().none { (other, piece) ->
            other != index && piece.first != radical && piece.second.containsAll(strokes) &&
                // Of two parts drawn with the same strokes, the first one stays.
                (piece.second.size > strokes.size || other < index)
        }
    }
    return outer.groupBy({ it.first }, { it.second })
        .map { (radical, strokes) -> KanjiPart(radical, strokes.flatten().toSet()) }
}
