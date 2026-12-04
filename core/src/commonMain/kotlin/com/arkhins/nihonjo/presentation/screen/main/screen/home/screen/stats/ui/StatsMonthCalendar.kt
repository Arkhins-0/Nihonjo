package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.RefreshableStats
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.TimePeriodStats
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.YearMonth


// Weeks start on Sunday.
private val DayLabels = listOf("日", "月", "火", "水", "木", "金", "土")

/**
 * A month of study. A studied day is a green circle, fuller the more reviews it had; today
 * has a green ring; the tapped day a dark one. Tapping a day of the month selects it.
 */
@Composable
fun StatsMonthCalendar(
    today: LocalDate,
    monthStats: RefreshableStats<YearMonth, TimePeriodStats>,
    selectedDay: LocalDate? = null,
    onDaySelected: (LocalDate) -> Unit = {}
) {

    val yearMonth = monthStats.selectedTimePeriodState.value
    val reviews = monthStats.statsState.value.dateToReviewsMap
    val most = reviews.values.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1

    val firstDayOfMonth = yearMonth.monthStart
    val firstDay = firstDayOfMonth.minus(DatePeriod(days = firstDayOfMonth.dayOfWeek.isoDayNumber % 7))
    val lastDayOfMonth = firstDayOfMonth.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
    val lastDay = lastDayOfMonth.plus(6 - lastDayOfMonth.dayOfWeek.isoDayNumber % 7, DateTimeUnit.DAY)

    val days = buildList {
        var day = firstDay
        while (day <= lastDay) {
            add(day)
            day = day.plus(1, DateTimeUnit.DAY)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            DayLabels.forEach {
                Text(
                    text = it,
                    modifier = Modifier.weight(1f).padding(bottom = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        days.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { day ->
                    val inMonth = day.month == yearMonth.month
                    MonthDay(
                        day = day,
                        inMonth = inMonth,
                        // How full the circle is: a light day still shows clearly.
                        strength = reviews[day]?.takeIf { inMonth }?.let { 0.3f + 0.7f * it.size / most },
                        isToday = day == today,
                        isSelected = day == selectedDay,
                        onClick = { onDaySelected(day) }
                    )
                }
            }
        }
    }

}

@Composable
private fun RowScope.MonthDay(
    day: LocalDate,
    inMonth: Boolean,
    strength: Float?,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    // Studied days in green shades, the Sentences colour, like the year.
    val green = StudyTint.Sentences.color
    val fill = strength?.let { green.copy(alpha = it) } ?: Color.Transparent
    val textColor = when {
        !inMonth -> scheme.onSurface.copy(alpha = 0.3f)
        strength != null && strength > 0.6f -> Color.White
        else -> scheme.onSurface
    }
    val ring = when {
        isSelected && inMonth -> scheme.onSurface
        isToday && inMonth -> green
        else -> Color.Transparent
    }
    Box(
        modifier = Modifier.weight(1f),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .sizeIn(maxWidth = 44.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(fill)
                .border(2.dp, ring, CircleShape)
                .then(if (inMonth) Modifier.clickable(onClick = onClick) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = day.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isToday && inMonth) FontWeight.Bold else FontWeight.Medium,
                color = textColor
            )
        }
    }
}
