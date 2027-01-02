package com.arkhins.nihonjo.core.srs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.course.CourseWordForms
import com.arkhins.nihonjo.core.course.studyDate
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

/** One kanji or word on the Memory page and in the Memory chart. */
data class MemoryItem(
    val part: ChartPart,
    /** The kanji, or the word's card id. */
    val key: String,
    /** The chance it is still remembered a month from now with no more reviews, in percent. */
    val percent: Int,
    /** The chance it is remembered today, in percent. */
    val nowPercent: Int,
    val band: MemoryBand,
    /** The practice of its weakest card: reviewing that one is what lifts it. */
    val weakest: SrsPracticeType,
    val nextReview: Instant?,
    /** A deck holding it, to practise it from. Set with details only. */
    val deckId: Long = 0,
    /** The kanji, or the word as it is written now (in kana while one of its kanji is still to learn). */
    val written: String = key,
    /** The word's reading, when [written] has kanji. */
    val reading: String? = null,
    /** The kanji's meanings, or the word's. */
    val meaning: String = "",
    val word: SavedVocabCard? = null
)

data class MemoryReport(
    /** The weakest first. */
    val items: List<MemoryItem>,
    /**
     * The forgetting curve: the average chance, in tenths of a percent, that a part's items are still remembered on
     * each of the next [StudyMemory.MemoryHorizonDays] days with no more reviews, today first. Parts with
     * no items are missing.
     */
    val curve: Map<ChartPart, List<Int>>
)

/** One card due on a day of the Reviews ahead page. */
data class DueCard(
    val type: SrsPracticeType,
    /** The kanji, or the word's card id. */
    val key: String,
    val deckId: Long,
    /** The kanji, or the word as it is written now. */
    val written: String,
    val reading: String? = null,
    val meaning: String,
    val word: SavedVocabCard? = null,
    val due: Instant
)

data class ReviewSchedule(
    val today: kotlinx.datetime.LocalDate,
    /** The cards due on each study day, today first; days with nothing due are missing. */
    val byDay: Map<kotlinx.datetime.LocalDate, List<DueCard>>
) {
    val lastDay: kotlinx.datetime.LocalDate get() = byDay.keys.maxOrNull()?.takeIf { it > today } ?: today
}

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
    private val timeUtils: TimeUtils,
    private val appDataRepository: AppDataRepository,
    private val courseWordForms: CourseWordForms,
    private val comingUp: ComingUp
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

    /**
     * Every kanji and word still reviewed, with how firmly it is held a month from now (the Memory chart
     * and the Memory page read the same list, so their counts agree), and the forgetting curve: how
     * much of each part would still be remembered on each of the next days if reviews stopped today.
     * Items marked as known are left out: they are no longer reviewed, so they would only fade.
     *
     * [details] adds what the Memory page shows (meanings, how a word is written now, a deck to practise
     * it from); the chart needs only the figures.
     */
    suspend fun memoryReport(details: Boolean = false): MemoryReport = withContext(Dispatchers.IO) {
        val now = timeUtils.now()
        val known = appPreferences.knownItems.get()
        val cards = srsCardRepository.getAll().reviewed(appPreferences.courseSettings.get())
            .filterKeys { key ->
                when (ChartPart.of(key.practiceType)) {
                    ChartPart.Kanji -> key.itemKey !in known.letters
                    ChartPart.Words -> key.itemKey.toLongOrNull()?.let { it !in known.wordCards } ?: true
                    else -> false
                }
            }
        val horizon = now + MemoryHorizonDays.days
        val byItem = cards.entries.groupBy { (key, _) -> ChartPart.of(key.practiceType)!! to key.itemKey }

        val letterDecks = if (details) letterSrsManager.getDecks().decks else emptyList()
        val wordCards = if (details) vocabRepository.getAllCards().associateBy { it.cardId } else emptyMap()
        val wordView = if (details) courseWordForms.load() else null

        val curve = ChartPart.entries.associateWith { MutableList(MemoryHorizonDays + 1) { 0.0 } }
        val curveCount = ChartPart.entries.associateWith { 0 }.toMutableMap()
        val items = byItem.mapNotNull { (id, entries) ->
            val (part, itemKey) = id
            // An item is as strong as its weakest card.
            val weakest = entries.mapNotNull { (key, card) -> card.fsrsCard.retrievability(horizon)?.let { key to it } }
                .minByOrNull { it.second } ?: return@mapNotNull null
            val nowHeld = entries.mapNotNull { it.value.fsrsCard.retrievability(now) }.minOrNull() ?: return@mapNotNull null
            (0..MemoryHorizonDays).forEach { day ->
                val at = now + day.days
                val held = entries.mapNotNull { it.value.fsrsCard.retrievability(at) }.minOrNull() ?: 0f
                curve.getValue(part)[day] += held.toDouble()
            }
            curveCount[part] = curveCount.getValue(part) + 1
            val percent = (weakest.second * 100).roundToInt()
            val base = MemoryItem(
                part = part,
                key = itemKey,
                percent = percent,
                nowPercent = (nowHeld * 100).roundToInt(),
                band = MemoryBand.of(percent),
                weakest = SrsPracticeType.entries.first { it.value == weakest.first.practiceType },
                nextReview = entries.mapNotNull { it.value.expectedReview }.minOrNull()
            )
            if (!details) return@mapNotNull base
            when (part) {
                ChartPart.Kanji -> {
                    val deck = letterDecks.firstOrNull { itemKey in it.items } ?: return@mapNotNull null
                    base.copy(
                        deckId = deck.id,
                        written = itemKey,
                        meaning = appDataRepository.getMeanings(itemKey).take(3).joinToString(", ")
                    )
                }
                ChartPart.Words -> {
                    val card = itemKey.toLongOrNull()?.let(wordCards::get) ?: return@mapNotNull null
                    val data = card.data
                    val inKana = data.kanjiReading == null || wordView?.isKanaForNow(card.deckId, data.kanjiReading) == true
                    base.copy(
                        deckId = card.deckId,
                        written = if (inKana) data.kanaReading else data.kanjiReading!!,
                        reading = if (inKana) null else data.kanaReading,
                        meaning = data.meaning.orEmpty(),
                        word = card
                    )
                }
                else -> null
            }
        }
        MemoryReport(
            items = items.sortedBy { it.percent },
            curve = curve.mapValues { (part, sums) ->
                val n = curveCount.getValue(part)
                if (n == 0) emptyList() else sums.map { (it * 1000 / n).roundToInt() }
            }.filterValues { it.isNotEmpty() }
        )
    }

    /**
     * Every card still reviewed, on the study day it comes up (see [ComingUp]: anything overdue counts
     * as today, first word quizzes are paced, and a course word waiting for a kanji is on no day), for
     * the Reviews ahead page. Items marked as known are left out, as they are from reviews.
     */
    suspend fun reviewSchedule(): ReviewSchedule = withContext(Dispatchers.IO) {
        val now = timeUtils.now()
        val resetTime = appPreferences.dailyResetTime.get()
        val today = now.studyDate(resetTime)
        val known = appPreferences.knownItems.get()
        val letterDecks = letterSrsManager.getDecks().decks
        val wordCards = vocabRepository.getAllCards().associateBy { it.cardId }
        val wordView = courseWordForms.load()
        val meanings = HashMap<String, String>()
        val due = comingUp.cards().mapNotNull { (key, card, cardDay) ->
            val part = ChartPart.of(key.practiceType) ?: return@mapNotNull null
            val next = card.expectedReview ?: return@mapNotNull null
            val day = if (cardDay < today) today else cardDay
            val type = SrsPracticeType.entries.first { it.value == key.practiceType }
            val item = when (part) {
                ChartPart.Kanji -> {
                    if (key.itemKey in known.letters) return@mapNotNull null
                    val deck = letterDecks.firstOrNull { key.itemKey in it.items } ?: return@mapNotNull null
                    DueCard(
                        type = type,
                        key = key.itemKey,
                        deckId = deck.id,
                        written = key.itemKey,
                        meaning = meanings.getOrPut(key.itemKey) { appDataRepository.getMeanings(key.itemKey).take(3).joinToString(", ") },
                        due = next
                    )
                }
                ChartPart.Words -> {
                    val word = key.itemKey.toLongOrNull()?.let(wordCards::get)?.takeIf { it.cardId !in known.wordCards }
                        ?: return@mapNotNull null
                    val data = word.data
                    val inKana = data.kanjiReading == null || wordView?.isKanaForNow(word.deckId, data.kanjiReading) == true
                    DueCard(
                        type = type,
                        key = key.itemKey,
                        deckId = word.deckId,
                        written = if (inKana) data.kanaReading else data.kanjiReading!!,
                        reading = if (inKana) null else data.kanaReading,
                        meaning = data.meaning.orEmpty(),
                        word = word,
                        due = next
                    )
                }
                else -> null
            } ?: return@mapNotNull null
            day to item
        }
        ReviewSchedule(
            today = today,
            byDay = due.groupBy({ it.first }, { it.second }).mapValues { (_, list) -> list.sortedBy { it.due } }
        )
    }

    companion object {
        /** The Memory chart looks this far ahead: see [ProgressCharts]. */
        const val MemoryHorizonDays = 30
        const val TroubleDays = 30
        const val MinMisses = 3
        const val MostShown = 30
    }
}
