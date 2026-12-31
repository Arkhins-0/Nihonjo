package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.use_case

import com.arkhins.nihonjo.core.course.otherStudyDates
import com.arkhins.nihonjo.core.user_data.database.withDays
import com.arkhins.nihonjo.core.user_data.database.withRestDays
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import com.arkhins.nihonjo.core.RefreshableData
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.refreshableDataFlow
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.course.studyDate
import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.srs.VocabPracticeType
import com.arkhins.nihonjo.core.srs.reviewed
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import com.arkhins.nihonjo.core.user_data.database.currentStreak
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.LifecycleState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.DayStats
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ForecastDay
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.StreakStats
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.RefreshableStats
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.StatsData
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.TimePeriodStats
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.TotalStats
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.YearMonth
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

interface SubscribeOnStatsDataUseCase {
    operator fun invoke(lifecycleState: StateFlow<LifecycleState>): Flow<RefreshableData<StatsData>>
}

class DefaultSubscribeOnStatsDataUseCase(
    private val letterSrsManager: LetterSrsManager,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val timeUtils: TimeUtils,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val srsCardRepository: SrsCardRepository
) : SubscribeOnStatsDataUseCase {

    override fun invoke(
        lifecycleState: StateFlow<LifecycleState>
    ): Flow<RefreshableData<StatsData>> {
        return refreshableDataFlow(
            dataChangeFlow = letterSrsManager.dataChangeFlow,
            lifecycleState = lifecycleState,
            valueProvider = { getStats(this) }
        )
    }

    private suspend fun getStats(coroutineScope: CoroutineScope): StatsData {
        Logger.logMethod()

        val resetTime = appPreferences.dailyResetTime.get()
        val currentDateTime = timeUtils.getCurrentTime()
        val today = if (currentDateTime.time < resetTime) {
            currentDateTime.date.minus(1, DateTimeUnit.DAY)
        } else {
            currentDateTime.date
        }

        return StatsData(
            todayStats = getDayStats(today, resetTime),
            monthStats = refreshableStats(
                coroutineScope = coroutineScope,
                initialTimePeriod = YearMonth(today.year, today.month),
                statsProvider = { getMonthStats(it, resetTime) }
            ),
            yearStats = refreshableStats(
                coroutineScope = coroutineScope,
                initialTimePeriod = today.year,
                statsProvider = { getYearStats(it, resetTime) }
            ),
            totalStats = getTotalStats(),
            streak = getStreak(today, resetTime),
            forecast = getForecast(today, resetTime),
            lastWeek = getLastWeek(today, resetTime)
        )
    }

    /** The last seven study days, oldest first: whether each one had any reviews. */
    private suspend fun getLastWeek(today: LocalDate, resetTime: LocalTime): List<Boolean> {
        val first = today.minus(LastWeekDays - 1, DateTimeUnit.DAY)
        val studied = getStatsForPeriod(first, today.plus(1, DateTimeUnit.DAY), resetTime).dateToReviewsMap
        val other = appPreferences.otherStudyDates().toSet()
        return (0 until LastWeekDays).map { offset ->
            val day = first.plus(offset, DateTimeUnit.DAY)
            studied[day].orEmpty().isNotEmpty() || day in other
        }
    }

    private suspend fun getStreak(today: LocalDate, resetTime: LocalTime): StreakStats {
        val streaks = reviewHistoryRepository.getStreaks(resetTime).withDays(appPreferences.otherStudyDates())
            .withRestDays(today)
        return StreakStats(
            current = streaks.currentStreak(today),
            longest = streaks.maxOfOrNull { it.length } ?: 0
        )
    }

    /**
     * The next review of every card still reviewed, by study day; anything already overdue is due
     * today. Cards left behind (grammar, a word's flashcard once its quiz took over) never come up.
     */
    private suspend fun getForecast(today: LocalDate, resetTime: LocalTime): List<ForecastDay> {
        val days = (0 until ForecastDays).map { today.plus(it, DateTimeUnit.DAY) }
        val counts = srsCardRepository.getAll().reviewed(appPreferences.courseSettings.get()).values
            .mapNotNull { it.expectedReview }
            .map { it.studyDate(resetTime).coerceAtLeast(today) }
            .groupingBy { it }
            .eachCount()
        return days.map { ForecastDay(date = it, due = counts[it] ?: 0) }
    }

    private suspend fun getDayStats(
        date: LocalDate,
        resetTime: LocalTime
    ): DayStats {
        val stats = getStatsForPeriod(
            start = date,
            end = date.plus(1, DateTimeUnit.DAY),
            resetTime = resetTime
        )
        val reviews = stats.dateToReviewsMap.entries.firstOrNull()?.value ?: emptyList()
        return DayStats(
            date = date,
            reviews = reviews.size,
            timeSpent = reviews
                .map { it.duration }
                .fold(Duration.ZERO) { acc, duration ->
                    acc.plus(duration.coerceAtMost(SingleReviewDurationLimit))
                }
        )
    }

    private suspend fun <TimePeriod, Stats> refreshableStats(
        coroutineScope: CoroutineScope,
        initialTimePeriod: TimePeriod,
        statsProvider: suspend (TimePeriod) -> Stats
    ): RefreshableStats<TimePeriod, Stats> {

        val timePeriodState = mutableStateOf(initialTimePeriod)
        val statsState = mutableStateOf(statsProvider(initialTimePeriod))
        val isLoading = mutableStateOf(false)

        snapshotFlow { timePeriodState.value }
            .drop(1)
            .onEach {
                isLoading.value = true
                statsState.value = statsProvider(it)
                isLoading.value = false
            }
            .launchIn(coroutineScope)

        return RefreshableStats(
            currentTimePeriod = initialTimePeriod,
            selectedTimePeriodState = timePeriodState,
            isLoading = isLoading,
            statsState = statsState
        )
    }

    private suspend fun getMonthStats(
        month: YearMonth,
        resetTime: LocalTime
    ): TimePeriodStats {
        val monthStart = LocalDate(month.year, month.month, 1)
        val monthEnd = monthStart.plus(1, DateTimeUnit.MONTH)
        return getStatsForPeriod(monthStart, monthEnd, resetTime)
    }

    private suspend fun getYearStats(
        year: Int,
        resetTime: LocalTime
    ): TimePeriodStats {
        val yearStart = LocalDate(year, 1, 1)
        val yearEnd = LocalDate(year + 1, 1, 1)
        return getStatsForPeriod(yearStart, yearEnd, resetTime)

    }

    private suspend fun getTotalStats(): TotalStats {
        return TotalStats(
            reviews = reviewHistoryRepository
                .getTotalReviewsCount()
                .toInt(),
            timeSpent = reviewHistoryRepository
                .getTotalPracticeTime(SingleReviewDurationLimit.inWholeMilliseconds),
            uniqueLettersStudied = reviewHistoryRepository
                .getUniqueReviewItemsCount(LetterPracticeType.srsPracticeTypeValues)
                .toInt(),
            uniqueWordsStudied = reviewHistoryRepository
                .getUniqueReviewItemsCount(VocabPracticeType.srsPracticeTypeValues)
                .toInt()
        )
    }

    private suspend fun getStatsForPeriod(
        start: LocalDate,
        end: LocalDate,
        resetTime: LocalTime
    ): TimePeriodStats {
        val timeZone = TimeZone.currentSystemDefault()
        val resetTimeOffsetDuration = resetTime.toMillisecondOfDay().milliseconds
        val startInstant = start.atStartOfDayIn(timeZone).plus(resetTimeOffsetDuration)
        val endInstant = end.atStartOfDayIn(timeZone).plus(resetTimeOffsetDuration)

        val reviewsToDateMap = reviewHistoryRepository
            .getReviews(startInstant, endInstant)
            .map { historyItem ->
                val adjustedDateTime = historyItem.timestamp
                    .toLocalDateTime(timeZone)
                    .run {
                        if (time < resetTime) {
                            date.minus(1, DateTimeUnit.DAY)
                        } else {
                            date
                        }
                    }
                historyItem to adjustedDateTime
            }

        val dateToReviewsMap = reviewsToDateMap
            .groupBy { (_, date) -> date }
            .toList()
            .associate { (date, items) ->
                date to items.map { (reviewHistoryItem, date) -> reviewHistoryItem }
            }

        return TimePeriodStats(
            dateToReviewsMap = dateToReviewsMap.mapValues { (_, practices) -> practices },
        )
    }

    companion object {
        private val SingleReviewDurationLimit = 1.minutes
        private const val ForecastDays = 7
        private const val LastWeekDays = 7
    }

}