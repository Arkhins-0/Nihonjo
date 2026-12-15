package com.arkhins.nihonjo.core.course

import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.japanese.isKanji
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract

/**
 * Which kanji the learner has met, so words and sentences can show furigana over the rest.
 * A kanji counts as met once it has been answered in any kanji practice, or marked as known.
 *
 * Only while the course runs: it teaches the kanji in order, so "not met yet" is known.
 * Without a course (word decks only, kanji learned elsewhere) nothing is assumed unknown,
 * or every word card would give its reading away.
 */
class KnownKanji(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val srsCardRepository: SrsCardRepository,
    private val appDataRepository: AppDataRepository
) {

    /** The kanji met so far, or null when no course is running (then no help is added). */
    suspend fun get(): Set<Char>? {
        val settings = appPreferences.courseSettings.get() ?: return null
        val letterTypes = LetterPracticeType.srsPracticeTypeValues.toSet()
        val studied = srsCardRepository.getAll().keys.asSequence()
            .filter { it.practiceType in letterTypes && it.itemKey.length == 1 }
            .map { it.itemKey.first() }
            .filter { it.isKanji() }
            .toSet()
        // A course that starts past N5 takes the easier levels' kanji as known.
        val skipped = settings.skippedLevels
            .flatMap { appDataRepository.getKanjiForClassification(it.dbValue) }
            .mapNotNull { it.singleOrNull() }
        // And those the learner marked as known.
        val marked = appPreferences.knownItems.get().letters.mapNotNull { it.singleOrNull() }.filter { it.isKanji() }
        return studied + skipped + marked
    }

}

/** True when the text has a kanji that is not in [known]. */
fun String.hasUnmetKanji(known: Set<Char>): Boolean = any { it.isKanji() && it !in known }

/**
 * True when at least half of the text's kanji are in [known]: 月曜日 with 月 and 日 met, but not
 * 火曜日 with only 日. A course word is written in kanji from then on (see CourseWordForms).
 */
fun String.mostKanjiMet(known: Set<Char>): Boolean {
    val kanji = filter { it.isKanji() }
    return kanji.isNotEmpty() && kanji.count { it in known } * 2 >= kanji.length
}

/** True when the text has any kanji at all. */
fun String.hasKanji(): Boolean = any { it.isKanji() }

/**
 * The parts of a furigana text whose reading is shown from the start, because they hold a
 * kanji the learner hasn't met: indices into [FuriganaString.compounds].
 */
fun FuriganaString.unmetKanjiParts(known: Set<Char>?): Set<Int> {
    if (known == null) return emptySet()
    return compounds.withIndex()
        .filter { (_, compound) -> compound.annotation != null && compound.text.hasUnmetKanji(known) }
        .map { it.index }
        .toSet()
}
