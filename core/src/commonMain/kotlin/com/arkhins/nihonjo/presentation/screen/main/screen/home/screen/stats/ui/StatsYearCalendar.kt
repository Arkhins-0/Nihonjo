package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.RefreshableStats
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.TimePeriodStats
import kotlin.math.ceil

private val MonthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/**
 * A year of study, one square per day in week columns (Sunday at the top), with the month
 * names above. A studied day is green, fuller the more reviews it had; today has an outline.
 * It scrolls sideways and opens near today.
 */
@Composable
fun StatsYearCalendar(
    today: LocalDate,
    stats: RefreshableStats<Int, TimePeriodStats>
) {

    val selectedYear = stats.selectedTimePeriodState.value
    val reviews = stats.statsState.value.dateToReviewsMap
    val most = reviews.values.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1

    val yearStartDate = LocalDate(selectedYear, 1, 1)
    val yearEndDate = LocalDate(selectedYear + 1, 1, 1).minus(1, DateTimeUnit.DAY)

    val daysInYear = yearEndDate.dayOfYear
    // Weeks start on Sunday: Sunday is row 0, Saturday row 6.
    val daysInFirstWeekLastYear = yearStartDate.dayOfWeek.isoDayNumber % 7
    val daysInLastWeekNextYear = 6 - yearEndDate.dayOfWeek.isoDayNumber % 7
    val totalDays = daysInYear + daysInFirstWeekLastYear + daysInLastWeekNextYear

    val weeks = totalDays / 7

    val boxSize = 14.dp
    val margins = 3.dp
    val labelsHeight = 18.dp

    val calendarWidth = boxSize * weeks + margins * (weeks - 1)

    val initialScrollDp = calendarWidth * (today.dayOfYear / totalDays.toFloat()) - 200.dp
    val initialScrollPx = with(LocalDensity.current) { initialScrollDp.roundToPx() }

    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHighest
    // Studied days in green shades, the Sentences colour.
    val studiedColor = StudyTint.Sentences.color
    val todayColor = MaterialTheme.colorScheme.onSurface
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = Modifier.horizontalScroll(rememberScrollState(initialScrollPx))
            .size(
                width = calendarWidth,
                height = labelsHeight + boxSize * 7 + margins * 6
            )
    ) {

        val size = Size(boxSize.toPx(), boxSize.toPx())
        val step = boxSize.toPx() + margins.toPx()
        val top = labelsHeight.toPx()
        var weekStart = yearStartDate

        do {
            val weekIndex = ceil(yearStartDate.daysUntil(weekStart) / 7f)
            val weekDays = (weekStart.dayOfWeek.isoDayNumber % 7..6)
                .mapIndexed { index, _ -> weekStart.plus(index, DateTimeUnit.DAY) }
                .filter { it.year == selectedYear }

            // The month's name over the week its first day falls in.
            weekDays.firstOrNull { it.dayOfMonth == 1 }?.let { first ->
                drawText(
                    textMeasurer = textMeasurer,
                    text = MonthNames[first.monthNumber - 1],
                    style = labelStyle,
                    topLeft = Offset(step * weekIndex, 0f)
                )
            }

            for (day in weekDays) {
                val dayIndex = day.dayOfWeek.isoDayNumber % 7
                val dayOffset = Offset(x = step * weekIndex, y = top + step * dayIndex)
                val count = reviews[day]?.size
                drawRoundRect(
                    // A light day still shows clearly next to an empty one.
                    color = if (count != null) studiedColor.copy(alpha = 0.3f + 0.7f * count / most) else emptyColor,
                    topLeft = dayOffset,
                    size = size,
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
                if (day == today) {
                    // Drawn inside the square: on the square's edge, half the line fell outside
                    // the calendar in the first week of the year and was cut off.
                    val line = 1.5.dp.toPx()
                    drawRoundRect(
                        color = todayColor,
                        topLeft = Offset(dayOffset.x + line / 2, dayOffset.y + line / 2),
                        size = Size(size.width - line, size.height - line),
                        cornerRadius = CornerRadius(3.dp.toPx() - line / 2),
                        style = Stroke(width = line)
                    )
                }
            }

            weekStart = weekStart.plus(7 - weekStart.dayOfWeek.isoDayNumber % 7, DateTimeUnit.DAY)
        } while (weekStart.year == selectedYear)

    }

}
