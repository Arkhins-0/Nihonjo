package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.PartCard
import androidx.compose.runtime.remember
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.todayIn
import com.arkhins.nihonjo.core.course.CoursePace
import com.arkhins.nihonjo.core.course.KanaPerDay
import com.arkhins.nihonjo.core.course.ReviewDaysChoices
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
    onStartLevelSelected: (JlptLevel) -> Unit,
    onExamDateSelected: (LocalDate) -> Unit,
    onOwnPaceSelected: (CoursePace) -> Unit,
    onKanjiWritingChanged: (Boolean) -> Unit,
    onReviewDaysSelected: (Int) -> Unit,
    onKnowsKanaSelected: (Boolean) -> Unit,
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

            // Everything in the course is written in kana, so this is asked before anything else.
            item { EditorialSection("Kana", "仮名") }
            item {
                Text(
                    text = "Can you read hiragana and katakana?",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = EditorialMargin).padding(bottom = 10.dp)
                )
                FlowRow(
                    modifier = Modifier.padding(horizontal = EditorialMargin),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DateChoice("Yes, I can", state.knowsKana == true) { onKnowsKanaSelected(true) }
                    DateChoice("Not yet", state.knowsKana == false) { onKnowsKanaSelected(false) }
                }
                EditorialNote(
                    text = when (state.knowsKana) {
                        false -> "The course starts with kana: about $KanaPerDay a day, each one taught before it is " +
                                "asked. Kanji, words, grammar and reading open when every kana has been started."
                        true -> "The course starts straight with ${state.startLevel.label} kanji, words and grammar."
                        null -> "Every word and sentence in the course is written with them."
                    },
                    modifier = Modifier.padding(top = 4.dp)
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

            // For a learner who has already done the easier levels: N2 only is "start from N2".
            item { EditorialSection("Start from", "開始") }
            item {
                FlowRow(
                    modifier = Modifier.padding(horizontal = EditorialMargin),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    JlptLevel.upTo(state.target).forEach { level ->
                        DateChoice(level.label, level == state.startLevel) { onStartLevelSelected(level) }
                    }
                }
                EditorialNote(
                    text = if (state.startLevel == JlptLevel.N5) {
                        "Already done some levels? Start from a later one and the earlier ones are skipped."
                    } else {
                        "The levels before ${state.startLevel.label} are skipped: no cards from them, and their " +
                                "kanji count as known. Their grammar and reading stay in the Library."
                    },
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item { EditorialSection("Exam date", "試験") }
            item {
                FlowRow(
                    modifier = Modifier.padding(horizontal = EditorialMargin),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    state.examDates.forEach { date ->
                        DateChoice(date.courseFormat(), state.pace == null && date == state.examDate) { onExamDateSelected(date) }
                    }
                    // Not sitting an exam: study at a pace of your own instead.
                    DateChoice("No exam date", state.pace != null) { onOwnPaceSelected(state.pace ?: CoursePace.Steady) }
                }
                EditorialNote(
                    text = if (state.pace == null) "The JLPT is held on the first Sunday of July and December."
                    else "No date to work towards: you choose how much to study each day.",
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (state.pace != null) {
                item { EditorialSection("Pace", "速度") }
                item {
                    FlowRow(
                        modifier = Modifier.padding(horizontal = EditorialMargin),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CoursePace.entries.forEach { pace ->
                            DateChoice(pace.label, pace == state.pace) { onOwnPaceSelected(pace) }
                        }
                    }
                    EditorialNote(
                        text = "${state.pace.label}: ${state.pace.kanji} kanji, ${state.pace.words} words and " +
                                "${state.pace.grammar} grammar points a day, ${state.pace.time}.",
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            // Review time is counted back from the exam, so it only applies with a date.
            if (state.pace == null) item { EditorialSection("Review time", "復習") }
            if (state.pace == null) item {
                val daysToExam = remember(state.examDate) {
                    Clock.System.todayIn(TimeZone.currentSystemDefault()).daysUntil(state.examDate)
                }
                FlowRow(
                    modifier = Modifier.padding(horizontal = EditorialMargin),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReviewDaysChoices.forEach { days ->
                        DateChoice(
                            label = when (days) {
                                0 -> "None"
                                14 -> "2 weeks"
                                else -> "$days days"
                            },
                            selected = days == state.reviewDays,
                            // Review time can't be longer than the time there is.
                            enabled = days == 0 || days < daysToExam
                        ) { onReviewDaysSelected(days) }
                    }
                }
                EditorialNote(
                    text = "Days kept free before the exam for review and tests. New material is paced to finish before them.",
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item { EditorialSection("Writing", "書") }
            item {
                PartCard(
                    glyph = "書",
                    title = "Learn kanji by writing",
                    detail = "See the strokes, then write each new kanji. Off: flashcards only.",
                    tint = StudyTint.Kanji,
                    onClick = { onKanjiWritingChanged(!state.kanjiWriting) },
                    trailing = { Switch(checked = state.kanjiWriting, onCheckedChange = onKanjiWritingChanged) }
                )
            }

            item { EditorialSection("The plan", "計画") }
            item { PlanSummary(state.startLevel, state.target, state.plan) }

            item {
                Spacer(Modifier.height(24.dp))
                EditorialStartButton(
                    title = when {
                        state.isSaving -> "Setting up decks"
                        state.isEditing -> "Save changes"
                        else -> "Start the course"
                    },
                    detail = when {
                        state.isSaving -> null
                        state.knowsKana == null -> "First answer the kana question at the top"
                        state.knowsKana == false -> "Starts with kana"
                        else -> "Starts with ${state.startLevel.label}"
                    },
                    onClick = onSave,
                    enabled = !state.isSaving && state.knowsKana != null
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
private fun DateChoice(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier.clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
            .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            fontWeight = FontWeight.Bold,
            color = when {
                selected -> MaterialTheme.colorScheme.primary
                !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

@Composable
private fun PlanSummary(start: JlptLevel, target: JlptLevel, plan: CoursePlan?) {
    val levels = JlptLevel.between(start, target)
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
            // A one-level course has no "next level" to open.
            text = (if (levels.size > 1) "${plan.currentLevel.label} comes first: about " else "About ") +
                    "${plan.kanjiPerDay} kanji, ${countOf(plan.vocabPerDay, "word")} and " +
                    "${countOf(plan.grammarPerDay, "grammar point")} a day for ${countOf(plan.levelDaysLeft, "day")}." +
                    (if (levels.size > 1) " The next level opens when it is done." else "") +
                    when {
                        plan.ownPace && levels.size > 1 ->
                            " At this pace everything takes about ${countOf(plan.daysLeft, "day")}."

                        plan.ownPace -> ""

                        plan.reviewDays > 0 && plan.finishDate != null ->
                            " New material finishes by ${plan.finishDate.courseFormat()}, and the last " +
                                    "${countOf(plan.reviewDays, "day")} before the exam are for review."

                        else -> " New material runs up to the exam."
                    },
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
