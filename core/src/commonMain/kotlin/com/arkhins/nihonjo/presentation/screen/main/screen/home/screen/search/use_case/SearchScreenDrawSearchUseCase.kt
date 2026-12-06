package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.use_case

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.arkhins.nihonjo.core.PointF
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.handwriting.HandwritingReference
import com.arkhins.nihonjo.core.handwriting.KanjiHandwriting
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract

/**
 * Draw to search: the kanji closest to the drawn strokes. The stroke data is read one stroke
 * count at a time, only for the counts near the drawing, and kept for the next strokes.
 */
class SearchScreenDrawSearchUseCase(
    private val appDataRepository: AppDataRepository
) : SearchScreenContract.DrawSearchUseCase {

    private val mutex = Mutex()
    private val referencesByCount = mutableMapOf<Int, List<HandwritingReference>>()

    override suspend fun search(strokes: List<List<PointF>>): List<String> {
        val drawn = strokes.mapNotNull { KanjiHandwriting.shapeOf(it) }
        if (drawn.isEmpty()) return emptyList()

        val references = KanjiHandwriting.strokeCountsToLook(drawn.size)
            .flatMap { referencesWithStrokeCount(it) }

        return KanjiHandwriting.rank(drawn, references)
    }

    private suspend fun referencesWithStrokeCount(count: Int): List<HandwritingReference> = mutex.withLock {
        referencesByCount[count]?.let { return@withLock it }

        val loaded = appDataRepository.getCharactersWithStrokeCount(count)
            .asSequence()
            .filter { isKanji(it.character) }
            .mapNotNull { character ->
                val shapes = character.strokes.map { KanjiHandwriting.shapeOfSvg(it) ?: return@mapNotNull null }
                HandwritingReference(character.character, shapes, character.frequency)
            }
            .toList()

        referencesByCount[count] = loaded
        loaded
    }

    /** One CJK ideograph: the stroke data also has kana, which this search leaves out. */
    private fun isKanji(character: String): Boolean {
        if (character.length != 1) return false
        val c = character[0]
        return c in '一'..'鿿' || c in '㐀'..'䶿' || c == '々'
    }

}
