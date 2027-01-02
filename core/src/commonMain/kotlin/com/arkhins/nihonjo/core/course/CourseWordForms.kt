package com.arkhins.nihonjo.core.course

import com.arkhins.nihonjo.core.user_data.database.VocabPracticeRepository
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * How a course word is written while it is studied. A word with any kanji not learned yet is
 * taught and asked in kana (午後 as ごご, 月曜日 as げつようび until 曜 is learned too). Once all
 * of its kanji are learned, it is taught once more with them ("Now with its kanji") and from then
 * on shown in kanji.
 *
 * "Met" is [KnownKanji]: the same kanji the furigana help and every course screen go by.
 * Words of the learner's own decks, and any word while no course runs, are left as written.
 */
class CourseWordForms(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val knownKanji: KnownKanji,
    private val vocabRepository: VocabPracticeRepository
) {

    /** What is needed to decide how course words are written now, or null when no course runs. */
    suspend fun load(): CourseWordView? {
        val settings = appPreferences.courseSettings.get() ?: return null
        val known = knownKanji.get() ?: return null
        val progress = appPreferences.courseProgress.get()
        return CourseWordView(
            courseDeckIds = settings.vocabDeckIds.values.toSet(),
            known = known,
            kanaTaught = progress.kanaTaughtWords,
            kanjiRetaught = progress.kanjiRetaughtWords
        )
    }

    /**
     * The course words waiting for a kanji, by card id: learned in kana, and left out of the word
     * quiz until every kanji of theirs is learned ([CourseWordView.isKanaForNow]). Nothing can be
     * asked of them until then, so no count of reviews includes them: counted, the Study page and
     * the Coming up chart showed reviews that a session never had. Empty when no course runs.
     */
    suspend fun heldWords(): Set<Long> {
        val view = load() ?: return emptySet()
        return vocabRepository.getAllCards().asSequence()
            .filter { view.isKanaForNow(it.deckId, it.data.kanjiReading) }
            .map { it.cardId }
            .toSet()
    }

    /** The word was shown in kana: once its kanji are met, it is taught again with them. */
    suspend fun markTaughtInKana(kanji: String, kana: String) = update { progress ->
        val key = courseWordKey(kanji, kana)
        if (key in progress.kanaTaughtWords) null
        else progress.copy(kanaTaughtWords = progress.kanaTaughtWords + key)
    }

    /** The word was taught again with its kanji: from now on it is just shown in kanji. */
    suspend fun markTaughtWithKanji(kanji: String, kana: String) = update { progress ->
        val key = courseWordKey(kanji, kana)
        if (key in progress.kanjiRetaughtWords) null
        else progress.copy(kanjiRetaughtWords = progress.kanjiRetaughtWords + key)
    }

    private suspend fun update(change: (CourseProgress) -> CourseProgress?) {
        writeLock.withLock {
            val progress = appPreferences.courseProgress.get()
            change(progress)?.let { appPreferences.courseProgress.set(it) }
        }
    }

    private companion object {
        val writeLock = Mutex()
    }

}

/** A snapshot of [CourseWordForms]: the course's word decks, the kanji met, and the words taught in kana. */
data class CourseWordView(
    val courseDeckIds: Set<Long>,
    val known: Set<Char>,
    val kanaTaught: Set<String>,
    val kanjiRetaught: Set<String>
) {

    /** A course word with a kanji not learned yet: taught and asked in kana for now. */
    fun isKanaForNow(deckId: Long, kanji: String?): Boolean =
        deckId in courseDeckIds && kanji != null && kanji.hasKanji() && !kanji.allKanjiMet(known)

    /** A course word to write in kana: one of its kanji isn't met yet, so it can't be written. */
    fun writesInKana(deckId: Long, kanji: String?): Boolean =
        deckId in courseDeckIds && kanji != null && kanji.hasUnmetKanji(known)

    /** A word taught in kana with all of its kanji learned now, and not yet taught again with them. */
    fun needsKanjiLesson(deckId: Long, kanji: String?, kana: String): Boolean {
        if (deckId !in courseDeckIds || kanji == null || !kanji.allKanjiMet(known)) return false
        val key = courseWordKey(kanji, kana)
        return key in kanaTaught && key !in kanjiRetaught
    }

}

/** How a course word is kept in [CourseProgress]: its kanji form and its reading, "午後|ごご". */
fun courseWordKey(kanji: String, kana: String): String = "$kanji|$kana"
