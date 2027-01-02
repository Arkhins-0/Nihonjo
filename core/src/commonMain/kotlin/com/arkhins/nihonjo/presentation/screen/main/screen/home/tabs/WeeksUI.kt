package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.cardSide
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.StudyWeek
import com.arkhins.nihonjo.core.course.StudyWeeks
import com.arkhins.nihonjo.core.course.StudyWeeksLoader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import kotlinx.coroutines.flow.onStart
import org.koin.compose.koinInject

/**
 * This week's reviews against the best week of the last year, with the last weeks as bars, so a
 * strong week shows up as a personal best.
 */
@Composable
fun WeeksSection(margin: Dp) {
    val loader = koinInject<StudyWeeksLoader>()
    val courseManager = koinInject<CourseManager>()
    val weeks by produceState<StudyWeeks?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect { value = loader.load() }
    }
    val data = weeks ?: return
    if (data.top == 0) return
    val tint = StudyTint.Skill
    val thisWeek = data.thisWeek
    val best = data.previousBest
    val shape = RoundedCornerShape(26.dp)

    Column {
        EditorialSection(
            english = "Your weeks",
            japanese = "週",
            margin = margin,
            trailing = { if (data.isPersonalBest) EditorialChip(text = "Personal best", emphasis = true) }
        )
        Column(
            modifier = Modifier.padding(horizontal = cardSide(margin)).fillMaxWidth()
                .plainCard(shape)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // The two numbers first: this week, and the best week to beat.
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Figure(
                    value = "${thisWeek.reviews}",
                    label = if (thisWeek.reviews == 1) "review this week" else "reviews this week",
                    color = tint.color,
                    size = 44.sp
                )
                if (best != null) {
                    Figure(value = "${best.reviews}", label = "best week", size = 44.sp)
                }
            }
            Text(
                text = when {
                    best == null -> "Your first week on the chart. Next week has this one to beat."
                    data.isPersonalBest -> "More than any week in the last year. The old best was " +
                            "${best.reviews}, the week of ${best.start.short()}."
                    thisWeek.reviews == best.reviews -> "Level with your best week. One more review sets a new one."
                    else -> "Best week: ${best.reviews}, the week of ${best.start.short()}. " +
                            "${best.reviews - thisWeek.reviews + 1} more to beat it."
                },
                style = MaterialTheme.typography.bodyMedium
            )
            WeekBars(data.weeks.takeLast(BarsShown), best, data.top)
        }
    }
}

/** The last weeks as bars: this week in colour, the best week marked, the rest faint. */
@Composable
private fun WeekBars(weeks: List<StudyWeek>, best: StudyWeek?, top: Int) {
    val tint = StudyTint.Skill
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        weeks.forEachIndexed { index, week ->
            val isThis = index == weeks.lastIndex
            val color = when {
                isThis -> tint.color
                week == best -> StudyTint.Grammar.color
                else -> tint.color.copy(alpha = 0.25f)
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                Box(
                    Modifier.fillMaxWidth()
                        .fillMaxHeight((week.reviews.toFloat() / top).coerceIn(0.04f, 1f))
                        .clip(RoundedCornerShape(4.dp))
                        .background(color)
                )
            }
        }
    }
    Text(
        text = "Last ${weeks.size} weeks" + if (best != null && best in weeks) " · best week in gold" else "",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private fun kotlinx.datetime.LocalDate.short(): String =
    "${MonthNames[monthNumber - 1]} $dayOfMonth"

private val MonthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private const val BarsShown = 12
