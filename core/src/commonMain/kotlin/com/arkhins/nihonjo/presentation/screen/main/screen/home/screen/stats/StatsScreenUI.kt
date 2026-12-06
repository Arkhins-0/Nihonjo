package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats

import com.arkhins.nihonjo.presentation.common.editorial.softCard
import com.arkhins.nihonjo.core.srs.SrsPracticeType
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryItem
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.ui.FancyLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.StatsScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.StatTile
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.StatTiles
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.StatsMonthCalendar
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.StreakCard
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.StatsYearCalendar
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

@Composable
fun StatsScreenUI(
    state: State<ScreenState>,
    /** The page title, above the streak card. */
    title: LazyStaggeredGridScope.() -> Unit = {},
    /** Shown under the streak card, before the history. */
    header: LazyStaggeredGridScope.() -> Unit = {}
) {

    AnimatedContent(
        targetState = state.value,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        modifier = Modifier.fillMaxSize()
    ) {

        when (it) {
            ScreenState.Loading -> {
                FancyLoading(modifier = Modifier.fillMaxSize().wrapContentSize())
            }

            is ScreenState.Loaded -> {
                LoadedState(it, title, header)
            }
        }

    }

}

/** The page's sections sit on this margin, the same as the Progress header above them. */
private val SectionMargin = 4.dp

/** One review never counts for more than this, so a card left open doesn't inflate the time. */
private val SingleReviewLimit = 1.minutes

/**
 * Study history in the app's own look: today at a glance, the month and the year as
 * calendars shaded by how much was studied, the reviews coming up, and the totals.
 */
@Composable
private fun LoadedState(
    screenState: ScreenState.Loaded,
    title: LazyStaggeredGridScope.() -> Unit,
    header: LazyStaggeredGridScope.() -> Unit
) {
    val statsData = screenState.stats
    val strings = resolveString { stats }
    val today = statsData.todayStats.date

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(1),
        modifier = Modifier.fillMaxSize()
            .wrapContentWidth()
            // Wide enough for any phone, so the page lines up with the other tabs; a tablet keeps a column.
            .widthIn(max = 600.dp)
            .padding(horizontal = 20.dp)
    ) {

        title()

        // ---- The streak, warm and first
        item(span = StaggeredGridItemSpan.FullLine) {
            StreakCard(
                current = statsData.streak.current,
                longest = statsData.streak.longest,
                lastWeek = statsData.lastWeek,
                margin = SectionMargin
            )
        }

        header()

        // ---- Today
        item(span = StaggeredGridItemSpan.FullLine) {
            EditorialSection(strings.todayTitle, "今日", margin = SectionMargin)
        }
        item(span = StaggeredGridItemSpan.FullLine) {
            Column {
                StatTiles(
                    tiles = listOf(
                        StatTile(statsData.todayStats.reviews.grouped(), "Reviews", StudyTint.Words),
                        StatTile(statsData.todayStats.timeSpent.short(), "Time", StudyTint.Skill),
                        StatTile(statsData.streak.current.toString(), "Day streak", StudyTint.Grammar)
                    ),
                    margin = SectionMargin
                )
                if (statsData.todayStats.reviews == 0) {
                    QuietLine(
                        when {
                            // Listening, a test or reading today: no card reviews, but studied.
                            statsData.lastWeek.lastOrNull() == true -> "No card reviews yet, but you studied today: the streak is kept."
                            statsData.streak.current > 0 -> "Nothing yet today. Study to keep your streak going."
                            else -> "Nothing yet today."
                        }
                    )
                }
            }
        }

        // ---- This month
        val monthStats = statsData.monthStats
        val selectedMonth = monthStats.selectedTimePeriodState.value
        item(span = StaggeredGridItemSpan.FullLine) {
            EditorialSection(
                english = if (monthStats.currentTimePeriod == selectedMonth) strings.monthTitle
                else strings.monthLabel(selectedMonth.monthStart),
                japanese = "今月",
                margin = SectionMargin,
                trailing = {
                    PeriodArrows(
                        onPrevious = {
                            monthStats.selectedTimePeriodState.value =
                                YearMonth(selectedMonth.monthStart.minus(1, DateTimeUnit.MONTH))
                        },
                        onNext = {
                            monthStats.selectedTimePeriodState.value =
                                YearMonth(selectedMonth.monthStart.plus(1, DateTimeUnit.MONTH))
                        }
                    )
                }
            )
        }
        item(span = StaggeredGridItemSpan.FullLine) {
            // The day tapped in the calendar; its numbers show on the line underneath.
            var selectedDay by remember(selectedMonth) { mutableStateOf<LocalDate?>(null) }
            val days = monthStats.statsState.value.dateToReviewsMap
            Column(Modifier.padding(horizontal = SectionMargin)) {
                StatsMonthCalendar(
                    today = today,
                    monthStats = monthStats,
                    selectedDay = selectedDay,
                    onDaySelected = { selectedDay = if (selectedDay == it) null else it }
                )
                val day = selectedDay
                QuietLine(
                    text = when {
                        day != null -> {
                            val reviews = days[day].orEmpty()
                            "${day.dayOfMonth} ${day.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)} · " +
                                    if (reviews.isEmpty()) "no study" else "${reviews.size.grouped()} reviews · ${reviews.time().short()}"
                        }

                        days.isEmpty() -> "No study days in this month. Tap a day to see it."
                        else -> "${days.size} ${if (days.size == 1) "day" else "days"} studied in this month. Tap a day to see it."
                    },
                    margin = 0.dp
                )
                if (day != null) DayParts(days[day].orEmpty())
            }
        }

        // ---- This year
        val yearStats = statsData.yearStats
        val selectedYear = yearStats.selectedTimePeriodState.value
        item(span = StaggeredGridItemSpan.FullLine) {
            EditorialSection(
                english = if (today.year == selectedYear) strings.yearTitle else selectedYear.toString(),
                japanese = "今年",
                margin = SectionMargin,
                trailing = {
                    PeriodArrows(
                        onPrevious = { yearStats.selectedTimePeriodState.value = selectedYear - 1 },
                        onNext = { yearStats.selectedTimePeriodState.value = selectedYear + 1 }
                    )
                }
            )
        }
        item(span = StaggeredGridItemSpan.FullLine) {
            val yearDays = LocalDate(selectedYear + 1, 1, 1).minus(1, DateTimeUnit.DAY).dayOfYear
            val studied = yearStats.statsState.value.dateToReviewsMap.size
            Column(Modifier.padding(horizontal = SectionMargin)) {
                StatsYearCalendar(today = today, stats = yearStats)
                QuietLine(
                    text = "Studied $studied of $yearDays days" +
                            if (statsData.streak.longest > 1) " · longest streak ${statsData.streak.longest} days" else "",
                    margin = 0.dp
                )
            }
        }

        // ---- Coming up
        if (statsData.forecast.isNotEmpty()) {
            item(span = StaggeredGridItemSpan.FullLine) {
                EditorialSection("Coming up", "予定", margin = SectionMargin)
            }
            item(span = StaggeredGridItemSpan.FullLine) {
                Column {
                    ForecastBars(statsData.forecast, Modifier.padding(horizontal = SectionMargin))
                    QuietLine("Reviews due on each of the next seven days.")
                }
            }
        }

        // ---- Total
        item(span = StaggeredGridItemSpan.FullLine) {
            EditorialSection(strings.totalTitle, "合計", margin = SectionMargin)
        }
        item(span = StaggeredGridItemSpan.FullLine) {
            StatTiles(
                tiles = listOf(
                    StatTile(statsData.totalStats.timeSpent.short(), "Time", StudyTint.Skill),
                    StatTile(statsData.totalStats.reviews.grouped(), "Reviews", StudyTint.Dialogue),
                    StatTile(statsData.totalStats.uniqueLettersStudied.grouped(), "Kanji", StudyTint.Kanji),
                    StatTile(statsData.totalStats.uniqueWordsStudied.grouped(), "Words", StudyTint.Words)
                ),
                columns = 2,
                margin = SectionMargin
            )
        }

        item(span = StaggeredGridItemSpan.FullLine) {
            Spacer(Modifier.height(24.dp))
        }

    }
}

/** What a tapped day was spent on: kanji, words and grammar, each in its own colour. */
@Composable
private fun DayParts(reviews: List<ReviewHistoryItem>) {
    if (reviews.isEmpty()) return
    val parts = listOf(
        Triple("Kanji", StudyTint.Kanji, listOf(SrsPracticeType.LetterWriting, SrsPracticeType.LetterReading)),
        Triple("Words", StudyTint.Words, listOf(SrsPracticeType.VocabFlashcard, SrsPracticeType.VocabReadingPicker, SrsPracticeType.VocabWriting)),
        Triple("Grammar", StudyTint.Grammar, listOf(SrsPracticeType.Grammar))
    ).mapNotNull { (name, tint, types) ->
        val values = types.map { it.value }
        val count = reviews.count { it.practiceType in values }
        if (count == 0) null else Triple(name, tint, count)
    }
    if (parts.isEmpty()) return
    Row(
        modifier = Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        parts.forEach { (name, tint, count) ->
            Row(
                modifier = Modifier.softCard(tint, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(count.grouped(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = tint.color)
                Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/** Earlier and later, for the month and the year. */
@Composable
private fun PeriodArrows(onPrevious: () -> Unit, onNext: () -> Unit) {
    IconButton(onClick = onPrevious, modifier = Modifier.size(36.dp)) {
        Icon(Icons.AutoMirrored.Default.KeyboardArrowLeft, "Earlier")
    }
    IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
        Icon(Icons.AutoMirrored.Default.KeyboardArrowRight, "Later")
    }
}

/** A small grey line under a card or calendar. */
@Composable
private fun QuietLine(text: String, margin: androidx.compose.ui.unit.Dp = SectionMargin) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = margin, end = margin, top = 8.dp)
    )
}

/** Seven bars, today first: how many reviews fall due on each day. */
@Composable
private fun ForecastBars(days: List<ForecastDay>, modifier: Modifier = Modifier) {
    val most = days.maxOf { it.due }.coerceAtLeast(1)
    // Reviews are the Words colour, blue, like elsewhere in the app.
    val bar = StudyTint.Words.color
    Row(
        modifier = modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEachIndexed { index, day ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = day.due.grouped(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Box(
                    Modifier.fillMaxWidth()
                        .height(4.dp + 60.dp * (day.due.toFloat() / most))
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            when {
                                day.due == 0 -> MaterialTheme.colorScheme.surfaceContainerHighest
                                index == 0 -> bar
                                else -> bar.copy(alpha = 0.45f)
                            }
                        )
                )
                Text(
                    text = if (index == 0) "Today" else day.date.dayOfWeek.name.lowercase()
                        .replaceFirstChar { it.uppercase() }.take(3),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

/** Time counted for a day's reviews, each capped like everywhere else. */
private fun List<ReviewHistoryItem>.time(): Duration =
    fold(Duration.ZERO) { sum, review -> sum + review.duration.coerceAtMost(SingleReviewLimit) }

/** "18 min", "2h 5m", "12 h": short enough to sit beside other figures. */
private fun Duration.short(): String {
    val minutes = inWholeMinutes
    return when {
        minutes >= 600 -> "${minutes / 60} h"
        minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
        minutes >= 1 -> "$minutes min"
        inWholeSeconds > 0 -> "<1 min"
        else -> "0 min"
    }
}

/** 1840 as "1,840". */
private fun Int.grouped(): String =
    toString().reversed().chunked(3).joinToString(",").reversed()
