package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryItem
import kotlin.time.Duration


data class StatsData(
    val todayStats: DayStats,
    val monthStats: RefreshableStats<YearMonth, TimePeriodStats>,
    val yearStats: RefreshableStats<Int, TimePeriodStats>,
    val totalStats: TotalStats,
    val streak: StreakStats = StreakStats(0, 0),
    /** Reviews due on each of the next seven study days, today first (overdue counts as today). */
    val forecast: List<ForecastDay> = emptyList(),
    /** The last seven study days, oldest first and today last: true where something was studied. */
    val lastWeek: List<Boolean> = emptyList()
)

/** Study days in a row: the run that includes today or yesterday, and the longest ever. */
data class StreakStats(
    val current: Int,
    val longest: Int
)

data class ForecastDay(
    val date: LocalDate,
    val due: Int
)

data class DayStats(
    val date: LocalDate,
    val reviews: Int,
    val timeSpent: Duration
)

data class YearMonth(
    val monthStart: LocalDate
) {

    val year = monthStart.year
    val month = monthStart.month

    constructor(year: Int, month: Month) : this(LocalDate(year, month, 1))

}

data class RefreshableStats<TimePeriod, StatsData>(
    val currentTimePeriod: TimePeriod,
    val selectedTimePeriodState: MutableState<TimePeriod>,
    val isLoading: State<Boolean>,
    val statsState: State<StatsData>
)

data class TimePeriodStats(
    val dateToReviewsMap: Map<LocalDate, List<ReviewHistoryItem>>
)

data class TotalStats(
    val reviews: Int,
    val timeSpent: Duration,
    val uniqueLettersStudied: Int,
    val uniqueWordsStudied: Int
)