package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import com.arkhins.nihonjo.core.course.CoursePlan
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialRow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseContentMaxWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.countOf
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.courseFormat
import com.arkhins.nihonjo.presentation.screen.main.screen.course.home.CourseScreenContract.ScreenState

/** Pick the level and the exam date; the plan under them shows what that means per day. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CourseSetupUI(
    state: ScreenState.Setup,
    onTargetSelected: (JlptLevel) -> Unit,
    onExamDateSelected: (LocalDate) -> Unit,
    onKanjiWritingChanged: (Boolean) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxHeight().widthIn(max = CourseContentMaxWidth),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {

            item {
                EditorialHeader(
                    title = if (state.isEditing) "Your plan" else "Begin",
                    glyph = "始",
                    eyebrow = "JLPT course"
                )
                EditorialNote(
                    "Kanji, words, grammar and reading, one level at a time from N5 up to the level you are sitting, paced to your exam date."
                )
            }

            item { EditorialSection("Level", "級") }
            item {
                FlowRow(
                    modifier = Modifier.padding(horizontal = EditorialMargin),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    JlptLevel.entries.forEach { level ->
                        LevelChoice(level.label, level == state.target) { onTargetSelected(level) }
                    }
                }
            }

            item { EditorialSection("Exam date", "試験") }
            item {
                FlowRow(
                    modifier = Modifier.padding(horizontal = EditorialMargin),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    state.examDates.forEach { date ->
                        DateChoice(date.courseFormat(), date == state.examDate) { onExamDateSelected(date) }
                    }
                }
                EditorialNote("The JLPT is held on the first Sunday of July and December.", Modifier.padding(top = 4.dp))
            }

            item { EditorialSection("Writing", "書") }
            item {
                EditorialRow(
                    glyph = "書",
                    title = "Practise writing kanji",
                    detail = "The JLPT never asks for handwriting. On adds a writing card per kanji.",
                    onClick = { onKanjiWritingChanged(!state.kanjiWriting) },
                    trailing = { Switch(checked = state.kanjiWriting, onCheckedChange = onKanjiWritingChanged) }
                )
            }

            item { EditorialSection("The plan", "計画") }
            item { PlanSummary(state.target, state.plan) }

            item {
                Spacer(Modifier.height(24.dp))
                EditorialStartButton(
                    title = when {
                        state.isSaving -> "Setting up decks"
                        state.isEditing -> "Save changes"
                        else -> "Start the course"
                    },
                    detail = if (state.isSaving) null else "Starts with ${JlptLevel.N5.label}",
                    onClick = onSave,
                    enabled = !state.isSaving
                )
                if (state.isEditing) {
                    Box(Modifier.padding(horizontal = EditorialMargin - 12.dp, vertical = 8.dp)) {
                        TextButton(onClick = onCancel) { Text("Cancel") }
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier.size(64.dp).clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DateChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier.clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
            .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PlanSummary(target: JlptLevel, plan: CoursePlan?) {
    val levels = JlptLevel.upTo(target)
    Column(
        modifier = Modifier.padding(horizontal = EditorialMargin),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (levels.size == 1) "${target.label} only" else "${levels.first().label} to ${levels.last().label}, in order",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        if (plan == null) {
            Text("Counting", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        Text(
            text = "${plan.kanjiRemaining} kanji · ${countOf(plan.vocabRemaining, "word")} · " +
                    countOf(plan.grammarRemaining, "grammar point"),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "${plan.currentLevel.label} comes first: about ${plan.kanjiPerDay} kanji, " +
                    "${countOf(plan.vocabPerDay, "word")} and ${countOf(plan.grammarPerDay, "grammar point")} a day " +
                    "for ${countOf(plan.levelDaysLeft, "day")}. The next level opens when it is done, and the last " +
                    "${countOf(plan.reviewDays, "day")} before the exam are for review.",
            style = MaterialTheme.typography.bodyLarge
        )
        if (plan.vocabPerDay > 40) {
            Text(
                text = "That is a heavy pace: three hours or more a day. A later exam date or a lower level makes it lighter.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
