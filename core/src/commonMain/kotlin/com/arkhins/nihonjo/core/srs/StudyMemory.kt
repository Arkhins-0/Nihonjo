package com.arkhins.nihonjo.core.srs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.core.srs.fsrs.FsrsReviewRating
import com.arkhins.nihonjo.core.srs.fsrs.retrievability
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import com.arkhins.nihonjo.core.user_data.database.SavedVocabCard
import com.arkhins.nihonjo.core.user_data.database.VocabPracticeRepository
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.days

/**
 * Kanji, kana and words the learner marked as known. They are left out of lessons and reviews
 * until the mark is taken off; their review history is kept, so taking it off loses nothing.
 */
@Serializable
data class KnownItems(
    val letters: Set<String> = emptySet(),
    /** Word cards, by card id. */
    val wordCards: Set<Long> = emptySet()
)

/** What the reviews so far say about one kanji or word. */
data class MemoryState(
    /** The chance it is remembered right now, in percent; null before its first review. */
    val strength: Int?,
    val reviews: Int,
    /** When it comes back next; null before its first review. */
    val nextReview: Instant?,
    val known: Boolean
) {
    val label: String?
        get() = strength?.let {
            when {
                it >= 90 -> "Strong"
                it >= 75 -> "Good"
                it >= 50 -> "Fading"
                else -> "Weak"
            }
        }
}

/** A kanji or word that keeps being answered "Again". */
data class TroubleSpot(
    val key: SrsCardKey,
    /** Times answered "Again" in the last [StudyMemory.TroubleDays] days. */
    val misses: Int,
    val strength: Int?,
    /** A deck holding it, to practise it from. */
    val deckId: Long,
    /** The word's card; null for a kanji or kana, whose character is the key. */
    val word: SavedVocabCard? = null
)

data class TroubleSpots(
    /** Kanji and kana, by how they were missed: on flashcards or when writing. */
    val letters: Map<LetterPracticeType, List<TroubleSpot>> = emptyMap(),
    val words: List<TroubleSpot> = emptyList()
) {
    val letterCount: Int get() = letters.values.sumOf { it.size }
    val count: Int get() = letterCount + words.size
}

/**
 * Reads the review schedule the other way round: how well one item is remembered, which
 * items keep slipping, and which the learner has set aside as known.
 */
class StudyMemory(
    private val srsCardRepository: SrsCardRepository,
    private val letterSrsManager: LetterSrsManager,
    private val vocabRepository: VocabPracticeRepository,
    private val reviewHistory: ReviewHistoryRepository,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val timeUtils: TimeUtils
) {

    /** The state of a kanji or kana, or null when it is in no deck and was never studied. */
    suspend fun letter(letter: String): MemoryState? = withContext(Dispatchers.IO) {
        val cards = reviewedOf(LetterPracticeType.entries.map { it.toSrsKey(letter) })
        val known = letter in appPreferences.knownItems.get().letters
        if (cards.isEmpty() && !known && letterSrsManager.getDecks().decks.none { letter in it.items }) return@withContext null
        state(cards, known)
    }

    /** The state of a dictionary word, or null when no deck holds it. */
    suspend fun word(dictionaryId: Long): MemoryState? = withContext(Dispatchers.IO) {
        val ids = cardsOf(dictionaryId)
        if (ids.isEmpty()) return@withContext null
        val cards = reviewedOf(ids.flatMap { id -> VocabPracticeType.entries.map { it.toSrsKey(id) } })
        state(cards, appPreferences.knownItems.get().wordCards.containsAll(ids))
    }

    suspend fun setLetterKnown(letter: String, known: Boolean) {
        val items = appPreferences.knownItems.get()
        appPreferences.knownItems.set(items.copy(letters = if (known) items.letters + letter else items.letters - letter))
    }

    /** Marks every card of the word, in whichever decks it is. */
    suspend fun setWordKnown(dictionaryId: Long, known: Boolean) {
        val ids = withContext(Dispatchers.IO) { cardsOf(dictionaryId) }
        val items = appPreferences.knownItems.get()
        appPreferences.knownItems.set(items.copy(wordCards = if (known) items.wordCards + ids else items.wordCards - ids))
    }

    /**
     * The cards among [keys] that are still reviewed: one left behind (a word's flashcard once its quiz
     * took over) would show a weak memory and a next review long past that never comes.
     */
    private suspend fun reviewedOf(keys: List<SrsCardKey>): List<SrsCard> =
        keys.mapNotNull { key -> srsCardRepository.get(key)?.let { key to it } }.toMap()
            .reviewed(appPreferences.courseSettings.get()).values.toList()

    private suspend fun cardsOf(dictionaryId: Long): Set<Long> =
        vocabRepository.getAllCards().filter { it.data.dictionaryId == dictionaryId }.map { it.cardId }.toSet()

    // An item with several cards (flashcard and writing) is as strong as its weakest one.
    private fun state(cards: List<SrsCard>, known: Boolean): MemoryState {
        val now = timeUtils.now()
        return MemoryState(
            strength = cards.mapNotNull { it.fsrsCard.retrievability(now) }.minOrNull()?.let { (it * 100).roundToInt() },
            reviews = cards.sumOf { it.fsrsCard.repeats },
            nextReview = cards.mapNotNull { it.expectedReview }.minOrNull(),
            known = known
        )
    }

    /**
     * The items answered "Again" at least [MinMisses] times in the last [TroubleDays] days, the
     * most missed first. Those marked as known or no longer in a deck are left out.
     */
    suspend fun troubleSpots(): TroubleSpots = withContext(Dispatchers.IO) {
        val now = timeUtils.now()
        val misses = reviewHistory.getReviews(now - TroubleDays.days, now)
            .filter { it.grade == FsrsReviewRating.Again.grade }
            .groupingBy { SrsCardKey(it.key, it.practiceType) }.eachCount()
            .filterValues { it >= MinMisses }
        if (misses.isEmpty()) return@withContext TroubleSpots()

        val known = appPreferences.knownItems.get()
        suspend fun spot(key: SrsCardKey, count: Int, deckId: Long, word: SavedVocabCard? = null) = TroubleSpot(
            key = key,
            misses = count,
            strength = srsCardRepository.get(key)?.fsrsCard?.retrievability(now)?.let { (it * 100).roundToInt() },
            deckId = deckId,
            word = word
        )
        val order = compareByDescending<TroubleSpot> { it.misses }.thenBy { it.strength ?: 0 }

        val letterDecks = letterSrsManager.getDecks().decks
        val letters = LetterPracticeType.entries.associateWith { type ->
            misses.filterKeys { it.practiceType == type.srsPracticeType.value && it.itemKey !in known.letters }
                .mapNotNull { (key, count) ->
                    letterDecks.firstOrNull { key.itemKey in it.items }?.let { spot(key, count, it.id) }
                }
                .sortedWith(order).take(MostShown)
        }.filterValues { it.isNotEmpty() }

        // A word missed in more than one kind of practice is listed once, with its misses added up.
        val wordTypes = VocabPracticeType.srsPracticeTypeValues
        val cards = vocabRepository.getAllCards().associateBy { it.cardId }
        val words = misses.filterKeys { it.practiceType in wordTypes }.entries
            .groupBy { it.key.itemKey }
            .mapNotNull { (itemKey, entries) ->
                val card = itemKey.toLongOrNull()?.let(cards::get)?.takeIf { it.cardId !in known.wordCards }
                    ?: return@mapNotNull null
                spot(VocabPracticeType.Flashcard.toSrsKey(card.cardId), entries.sumOf { it.value }, card.deckId, card)
            }
            .sortedWith(order).take(MostShown)

        TroubleSpots(letters, words)
    }

    companion object {
        const val TroubleDays = 30
        const val MinMisses = 3
        const val MostShown = 30
    }
}
