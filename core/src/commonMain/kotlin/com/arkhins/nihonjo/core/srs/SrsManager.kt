package com.arkhins.nihonjo.core.srs

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlin.time.measureTime

abstract class SrsManager<ItemType, PracticeType, Deck>(
    deckChangesFlow: SharedFlow<Unit>,
    srsChangesFlow: SharedFlow<Unit>,
    private val dailyLimitManager: DailyLimitManager,
    private val timeUtils: TimeUtils,
    private val appPreferences: PreferencesContract.AppPreferences,
    coroutineScope: CoroutineScope
) where PracticeType : com.arkhins.nihonjo.core.srs.PracticeType,
        Deck : SrsDeckData<PracticeType, ItemType> {

    private var cache: SrsDecksData<Deck, PracticeType>? = null

    /** The study day [cache] was built for; a new day (past the reset time) rebuilds it. */
    private var cacheDate: LocalDate? = null

    private lateinit var cachedResetTime: LocalTime

    private val srsCardComparator: Comparator<SrsCardData> =
        compareByDescending { (_, srsCardData) -> srsCardData?.lastReview }

    private val _dataChangeFlow = MutableSharedFlow<Unit>()
    val dataChangeFlow: SharedFlow<Unit> = _dataChangeFlow

    init {
        merge(
            deckChangesFlow,
            srsChangesFlow,
            dailyLimitManager.changesFlow,
            appPreferences.dailyResetTime.onModified,
            appPreferences.knownItems.onModified
        )
            .onEach {
                cache = null
                _dataChangeFlow.emit(Unit)
            }
            .launchIn(coroutineScope)
    }

    protected abstract val practiceTypes: List<PracticeType>

    protected abstract suspend fun getDeckDescriptors(): List<SrsDeckDescriptor<ItemType, PracticeType>>
    protected abstract suspend fun getDeckSortConfiguration(): DeckSortConfiguration
    protected abstract suspend fun getDeckLimit(
        configuration: DailyLimitConfiguration,
        newDoneToday: Int,
        dueDoneToday: Int
    ): DeckLimit.EnabledDeckLimit

    abstract suspend fun createDeck(
        deckDescriptor: SrsDeckDescriptor<ItemType, PracticeType>,
        deckLimit: DeckLimit,
        currentSrsDate: LocalDate
    ): Deck

    private suspend fun getDecksComparator(): Comparator<SrsDeckDescriptor<ItemType, PracticeType>> {
        val deckSortConfiguration = getDeckSortConfiguration()
        return when {
            deckSortConfiguration.sortByReviewDate -> compareByDescending { it.lastReview }
            else -> compareByDescending { it.position }
        }
    }

    protected suspend fun getDecksInternal(): SrsDecksData<Deck, PracticeType> {
        // Kept only for the study day it was built on: an app left open overnight used to keep
        // yesterday's new and due lists, showing "done" while today's cards were waiting.
        cache?.let { cached ->
            if (::cachedResetTime.isInitialized && timeUtils.now().toSrsDate() == cacheDate) return cached
        }
        cachedResetTime = appPreferences.dailyResetTime.get()

        val deckDescriptors: List<SrsDeckDescriptor<ItemType, PracticeType>>

        // TODO optimize
        val descriptorsLoadingTime = measureTime {
            deckDescriptors = getDeckDescriptors().sortedWith(getDecksComparator())
        }
        Logger.d("descriptorsLoadingTime[$descriptorsLoadingTime]")

        val cardsMap: Map<SrsCardKey, SrsCardData> = deckDescriptors
            .flatMap { deckDescriptor ->
                deckDescriptor.itemsData.flatMap { (_, data) ->
                    data.itemsData.map { (_, data) -> data }
                }
            }
            .associateBy { it.key }
            .toList()
            .sortedByDescending { (_, data) -> data.lastReview }
            .toMap()

        val currentSrsDate = timeUtils.now().toSrsDate()

        val cardsReviewedToday: Map<SrsCardKey, SrsCardData> = cardsMap
            .filter { (_, cardData) -> cardData.lastReview?.toSrsDate() == currentSrsDate }

        val newCardsReviewedToday: Map<SrsCardKey, SrsCardData> = cardsReviewedToday
            .filter { (_, cardData) -> cardData.firstReview?.toSrsDate() == currentSrsDate }

        val dueCardsReviewedToday: Map<SrsCardKey, SrsCardData> =
            cardsReviewedToday.minus(newCardsReviewedToday.keys)

        val isDailyLimitEnabled = dailyLimitManager.isEnabled()
        val dailyLimitConfiguration = dailyLimitManager.getConfiguration()

        val deckLimit = when {
            !isDailyLimitEnabled -> DeckLimit.Disabled
            else -> when (
                val limit = getDeckLimit(
                    configuration = dailyLimitConfiguration,
                    newDoneToday = newCardsReviewedToday.size,
                    dueDoneToday = dueCardsReviewedToday.size
                )
            ) {
                // The limit is for the day, not for each deck: count what every deck has had.
                is DeckLimit.Separate -> limit.copy(
                    newDoneByType = newCardsReviewedToday.keys.groupingBy { it.practiceType }.eachCount(),
                    dueDoneByType = dueCardsReviewedToday.keys.groupingBy { it.practiceType }.eachCount()
                )

                else -> limit
            }
        }

        val decks = deckDescriptors.map { createDeck(it, deckLimit, currentSrsDate) }

        val dailyProgress: SrsDailyProgress<PracticeType> = getDailyProgress(
            newCardsReviewedToday = newCardsReviewedToday,
            dueCardsReviewedToday = dueCardsReviewedToday,
            decks = decks,
            deckLimit = deckLimit
        )

        return SrsDecksData(
            decks = decks,
            dailyLimitEnabled = isDailyLimitEnabled,
            dailyLimitConfiguration = dailyLimitConfiguration,
            dailyProgress = dailyProgress,
            uniqueCardsCount = decks.flatMap { it.items }.distinct().size
        ).also { cache = it; cacheDate = currentSrsDate }
    }

    protected fun Instant.toSrsDate(): LocalDate {
        val localDateTime = toLocalDateTime(TimeZone.currentSystemDefault())
        return if (localDateTime.time < cachedResetTime) {
            localDateTime.date.minus(1, DateTimeUnit.DAY)
        } else {
            localDateTime.date
        }
    }

    /** An item marked as known is done for good: never new, never due. */
    protected fun getSrsStatus(srsCard: SrsCard?, known: Boolean): SrsItemStatus =
        if (known) SrsItemStatus.Done else getSrsStatus(srsCard)

    protected fun getSrsStatus(srsCard: SrsCard?): SrsItemStatus {
        val expectedReviewTime = srsCard?.run { lastReview?.plus(interval) }
        val expectedReviewDate = expectedReviewTime?.toSrsDate()
        val currentDate = timeUtils.now().toSrsDate()
        return when {
            expectedReviewDate == null -> SrsItemStatus.New
            expectedReviewDate > currentDate -> SrsItemStatus.Done
            else -> SrsItemStatus.Review
        }
    }

    protected fun PracticeTypeDeckData<ItemType>.toProgress(
        deckLimit: DeckLimit,
        practiceType: PracticeType,
        today: LocalDate
    ): SrsDeckProgress<ItemType> {

        val done = mutableListOf<ItemType>()
        val due = mutableListOf<ItemType>()
        val new = mutableListOf<ItemType>()

        itemsData.forEach { (item, cardData) ->
            val list = when (cardData.status) {
                SrsItemStatus.Done -> done
                SrsItemStatus.Review -> due
                SrsItemStatus.New -> new
            }
            list.add(item)
        }

        // What this deck and practice type has had today, whatever the limit mode.
        val startedToday = itemsData.count { it.value.firstReview?.toSrsDate() == today }

        val newToday: Int
        val dueToday: Int

        when (deckLimit) {
            is DeckLimit.Disabled -> {
                newToday = 0
                dueToday = 0
            }

            is DeckLimit.Combined -> {
                newToday = deckLimit.newDone
                dueToday = deckLimit.dueDone
            }

            is DeckLimit.Separate -> {
                // Done today in this practice type in any deck. Counting only this deck let
                // each deck offer a full day's limit, so three decks gave three times as much.
                val typeKey = practiceType.srsPracticeType.value
                newToday = deckLimit.newDoneByType[typeKey] ?: 0
                dueToday = deckLimit.dueDoneByType[typeKey] ?: 0
            }
        }

        val practiceLimit = deckLimit.getLimit(practiceType)
        val newLeft = (practiceLimit.new - newToday).coerceAtLeast(0)
        val dueLeft = (practiceLimit.due - dueToday).coerceAtLeast(0)

        return SrsDeckProgress(
            itemsData = itemsData,
            done = done,
            due = due,
            new = new,
            dailyNew = new.take(newLeft),
            dailyDue = due.take(dueLeft),
            newStartedToday = startedToday
        )
    }

    private fun getDailyProgress(
        newCardsReviewedToday: Map<SrsCardKey, SrsCardData>,
        dueCardsReviewedToday: Map<SrsCardKey, SrsCardData>,
        decks: List<Deck>,
        deckLimit: DeckLimit,
    ): SrsDailyProgress<PracticeType> {
        val leftoversByPracticeTypeMap = practiceTypes.associateWith { practiceType ->
            val limit = deckLimit.getLimit(practiceType)
            val newReviewedByPracticeType = newCardsReviewedToday
                .filter { it.key.practiceType == practiceType.srsPracticeType.value }
            val dueReviewedByPracticeType = dueCardsReviewedToday
                .filter { it.key.practiceType == practiceType.srsPracticeType.value }
            // A combined limit is shared by every practice type: subtract all of today's cards,
            // not just this type's (which let writing start cards the limit no longer allowed).
            val newDone = if (deckLimit is DeckLimit.Combined) deckLimit.newDone else newReviewedByPracticeType.size
            val dueDone = if (deckLimit is DeckLimit.Combined) deckLimit.dueDone else dueReviewedByPracticeType.size
            val newLeft = (limit.new - newDone).coerceAtLeast(0)
            val dueLeft = (limit.due - dueDone).coerceAtLeast(0)
            DailyLeftover(
                new = decks
                    .flatMap { deck -> deck.progressMap.getValue(practiceType).dailyNew }
                    .distinct()
                    .size
                    .coerceAtMost(newLeft),
                due = decks
                    .flatMap { deck -> deck.progressMap.getValue(practiceType).dailyDue }
                    .distinct()
                    .size
                    .coerceAtMost(dueLeft)
            )
        }

        val leftoversList = leftoversByPracticeTypeMap.toList()

        val totalLeftover = when (deckLimit) {
            is DeckLimit.Combined -> DailyLeftover(
                new = leftoversList.sumOf { it.second.new }
                    .coerceAtMost((deckLimit.limit.new - deckLimit.newDone).coerceAtLeast(0)),
                due = leftoversList.sumOf { it.second.due }
                    .coerceAtMost((deckLimit.limit.due - deckLimit.dueDone).coerceAtLeast(0))
            )

            DeckLimit.Disabled,
            is DeckLimit.Separate -> DailyLeftover(
                new = leftoversList.sumOf { (practiceType, leftover) ->
                    val limit = deckLimit.getLimit(practiceType).new
                    leftover.new.coerceAtMost(limit)
                },
                due = leftoversList.sumOf { (practiceType, leftover) ->
                    val limit = deckLimit.getLimit(practiceType).due
                    leftover.due.coerceAtMost(limit)
                }
            )
        }

        return SrsDailyProgress(
            newReviewed = newCardsReviewedToday.size,
            dueReviewed = dueCardsReviewedToday.size,
            leftoversByPracticeTypeMap = leftoversByPracticeTypeMap,
            totalLeftover = totalLeftover
        )
    }

}