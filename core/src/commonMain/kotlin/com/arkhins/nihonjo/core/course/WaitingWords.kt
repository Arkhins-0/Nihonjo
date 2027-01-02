package com.arkhins.nihonjo.core.course

import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.japanese.isKanji
import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.srs.VocabPracticeType
import com.arkhins.nihonjo.core.user_data.database.VocabPracticeRepository
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/** A learned course word still in kana: [missing] are the kanji of it not learned yet. */
data class WaitingWord(
    val cardId: Long,
    val deckId: Long,
    val dictionaryId: Long?,
    val kanji: String,
    val kana: String,
    val meaning: String,
    val missing: List<Char>
)

/**
 * A kanji not learned yet, and the learned words waiting for it. [opens] of them need only this
 * kanji: learning it turns them to kanji and sends them to the word quiz.
 */
data class WaitingKanji(
    val kanji: Char,
    val meaning: String,
    /** The course level that teaches it ("N5"), or null when no level of the course does. */
    val level: String?,
    /** Its deck when it can be learned now (its level is reached and it is still new), else null. */
    val learnDeckId: Long?,
    val words: List<WaitingWord>,
    val opens: Int
)

data class WaitingReport(
    val words: List<WaitingWord>,
    val kanji: List<WaitingKanji>,
    /** New kanji are learned by writing them (else on flashcards): how "Learn it now" teaches one. */
    val writes: Boolean = true
)

/** The kanji of [written] that are not in [known], each once, in the order they are written. */
fun missingKanji(written: String, known: Set<Char>): List<Char> =
    written.filter { it.isKanji() && it !in known }.toList().distinct()

/**
 * How many waiting words each kanji would open by itself: the words whose only kanji not learned
 * yet is that one. [waiting] are the words' kanji forms.
 */
fun wordsOpenedBy(waiting: Collection<String>, known: Set<Char>): Map<Char, Int> =
    waiting.mapNotNull { missingKanji(it, known).singleOrNull() }.groupingBy { it }.eachCount()

/**
 * The words learned in kana that wait for a kanji, and the kanji they wait for: the page behind
 * "Waiting for kanji" on Progress. A course word with a kanji not learned yet is taught and asked
 * in kana, and stays out of the word quiz until every kanji of it is learned (CourseWordForms).
 */
class WaitingWords(
    private val courseWordForms: CourseWordForms,
    private val courseManager: CourseManager,
    private val vocabRepository: VocabPracticeRepository,
    private val srsCardRepository: SrsCardRepository,
    private val letterSrsManager: LetterSrsManager,
    private val appDataRepository: AppDataRepository,
    private val appPreferences: PreferencesContract.AppPreferences
) {

    /** How many learned words wait, and for how many kanji: the line on Progress. */
    suspend fun count(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val words = words()
        words.size to words.flatMap { it.missing }.distinct().size
    }

    suspend fun report(): WaitingReport = withContext(Dispatchers.IO) {
        val words = words()
        if (words.isEmpty()) return@withContext WaitingReport(emptyList(), emptyList())
        val settings = appPreferences.courseSettings.get()
        val known = courseWordForms.load()?.known.orEmpty()
        val opened = wordsOpenedBy(words.map { it.kanji }, known)
        // Where the course teaches each kanji, and whether it can be learned today.
        val letterDecks = letterSrsManager.getDecks().decks.associateBy { it.id }
        val locked = courseManager.lockedDecks().letterDeckIds
        val levelOf = HashMap<Char, Pair<String, Long>>()
        settings?.letterDeckIds.orEmpty().forEach { (number, deckId) ->
            val deck = letterDecks[deckId] ?: return@forEach
            deck.items.forEach { item -> item.singleOrNull()?.let { levelOf.getOrPut(it) { "N$number" to deckId } } }
        }
        val kanji = words.flatMap { word -> word.missing.map { it to word } }
            .groupBy({ it.first }, { it.second })
            .map { (char, list) ->
                val place = levelOf[char]
                WaitingKanji(
                    kanji = char,
                    meaning = appDataRepository.getMeanings(char.toString()).take(3).joinToString(", "),
                    level = place?.first,
                    learnDeckId = place?.second?.takeIf { it !in locked },
                    // Those it opens by itself first, then the shortest words.
                    words = list.sortedWith(compareBy({ it.missing.size }, { it.kana.length })),
                    opens = opened[char] ?: 0
                )
            }
            .sortedWith(compareByDescending<WaitingKanji> { it.words.size }.thenByDescending { it.opens }.thenBy { it.kanji })
        WaitingReport(words, kanji, writes = settings?.writes ?: true)
    }

    private suspend fun words(): List<WaitingWord> {
        val view = courseWordForms.load() ?: return emptyList()
        val wordTypes = VocabPracticeType.srsPracticeTypeValues.toSet()
        val learned = srsCardRepository.getAll().keys.asSequence()
            .filter { it.practiceType in wordTypes }
            .mapNotNull { it.itemKey.toLongOrNull() }
            .toSet()
        val marked = appPreferences.knownItems.get().wordCards
        return vocabRepository.getAllCards().mapNotNull { card ->
            val written = card.data.kanjiReading
            if (card.cardId !in learned || card.cardId in marked || !view.isKanaForNow(card.deckId, written)) return@mapNotNull null
            WaitingWord(
                cardId = card.cardId,
                deckId = card.deckId,
                dictionaryId = card.data.dictionaryId,
                kanji = written!!,
                kana = card.data.kanaReading,
                meaning = card.data.meaning.orEmpty(),
                missing = missingKanji(written, view.known)
            )
        }
    }

}
