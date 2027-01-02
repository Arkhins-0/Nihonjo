package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.PartCard
import androidx.compose.runtime.remember
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.todayIn
import com.arkhins.nihonjo.core.course.CoursePace
import com.arkhins.nihonjo.core.course.DailyMost
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxWidth
import kotlinx.datetime.Instant
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import com.arkhins.nihonjo.presentation.common.InvertedButton
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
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
import androidx.compose.foundation.layout.heightIn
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
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable as clickableBlock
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
    onOwnDeadlineSelected: (LocalDate) -> Unit,
    onDailyMostChanged: (DailyMost) -> Unit,
    onOwnPaceSelected: (CoursePace) -> Unit,
    onKanjiWritingChanged: (Boolean) -> Unit,
    onReviewDaysSelected: (Int) -> Unit,
    onKnowsKanaSelected: (Boolean) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    var pickingDate by remember { mutableStateOf(false) }
    if (pickingDate) {
        OwnDatePicker(
            initial = state.examDate.takeIf { state.ownDeadline },
            onPicked = { pickingDate = false; onOwnDeadlineSelected(it) },
            onDismiss = { pickingDate = false }
        )
    }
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
                Row(
                    modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PickBlock("Yes, I can", StudyTint.Skill, state.knowsKana == true, Modifier.weight(1f)) { onKnowsKanaSelected(true) }
                    PickBlock("Not yet", StudyTint.Skill, state.knowsKana == false, Modifier.weight(1f)) { onKnowsKanaSelected(false) }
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
                Row(
                    modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    JlptLevel.entries.forEach { level ->
                        PickBlock(level.label, levelTint(level.label), level == state.target, Modifier.weight(1f), big = true) {
                            onTargetSelected(level)
                        }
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
                        DateChoice(
                            date.courseFormat(),
                            state.pace == null && !state.ownDeadline && date == state.examDate
                        ) { onExamDateSelected(date) }
                    }
                    // A date of your own to finish by.
                    DateChoice(
                        if (state.ownDeadline && state.pace == null) "Your date · ${state.examDate.courseFormat()}" else "Pick a date",
                        state.ownDeadline && state.pace == null
                    ) { pickingDate = true }
                    // Not sitting an exam: study at a pace of your own instead.
                    DateChoice("No exam date", state.pace != null) { onOwnPaceSelected(state.pace ?: CoursePace.Steady) }
                }
                EditorialNote(
                    text = when {
                        state.pace != null -> "No date to work towards: you choose how much to study each day."
                        state.ownDeadline -> "Your own date: everything is paced to be learned by then."
                        else -> "The JLPT is held on the first Sunday of July and December."
                    },
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (state.pace != null) {
                item { EditorialSection("Pace", "速度") }
                item {
                    Row(
                        modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CoursePace.entries.forEach { pace ->
                            PickBlock(pace.label, StudyTint.Skill, pace == state.pace, Modifier.weight(1f)) { onOwnPaceSelected(pace) }
                        }
                    }
                    EditorialNote(
                        text = "${state.pace.label}: ${state.pace.kanji} kanji, ${state.pace.words} words and " +
                                "${state.pace.grammar} grammar points a day, ${state.pace.time}.",
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            // Review time is counted back from the exam, so it only applies with an exam date.
            if (state.pace == null && !state.ownDeadline) item { EditorialSection("Review time", "復習") }
            if (state.pace == null && !state.ownDeadline) item {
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

            item { EditorialSection("Daily most", "上限") }
            item {
                Column(
                    modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp).fillMaxWidth()
                        .plainCard().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    DailyMostRow("New kanji", KanjiMostChoices, state.dailyMost.kanji) {
                        onDailyMostChanged(state.dailyMost.copy(kanji = it))
                    }
                    DailyMostRow("New words", WordsMostChoices, state.dailyMost.words) {
                        onDailyMostChanged(state.dailyMost.copy(words = it))
                    }
                    DailyMostRow("Reading passages", ReadingMostChoices, state.dailyMost.reading) {
                        onDailyMostChanged(state.dailyMost.copy(reading = it))
                    }
                }
                EditorialNote(
                    text = "The most you want a day, whatever the date asks. The plan below shows when you finish at it. " +
                            "Changing it keeps everything you have learned and your streak.",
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
            item { PlanSummary(state.startLevel, state.target, state.plan, state.ownDeadline) }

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

/** A big choice as a block: solid in its colour when picked, a plain card with its colour in the words when not. */
@Composable
private fun PickBlock(
    title: String,
    tint: StudyTint,
    selected: Boolean,
    modifier: Modifier = Modifier,
    big: Boolean = false,
    onClick: () -> Unit
) {
    val haptic = rememberHaptic()
    Box(
        modifier = modifier.clip(RoundedCornerShape(24.dp))
            .background(if (selected) tint.block else plainCardColor())
            .clickableBlock { haptic(Haptic.Tick); onClick() }
            .heightIn(min = if (big) 68.dp else 64.dp)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            fontSize = if (big) 20.sp else 16.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else tint.color,
            maxLines = 1
        )
    }
}

/** A small pill choice: the picked one solid in the accent, the others quiet. */
@Composable
private fun DateChoice(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Box(
        modifier = Modifier.clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else plainCardColor())
            .then(if (enabled) Modifier.clickableBlock { haptic(Haptic.Tick); onClick() } else Modifier)
            .padding(horizontal = 18.dp, vertical = 11.dp)
    ) {
        Text(
            text = label,
            fontWeight = FontWeight.Bold,
            color = when {
                selected -> MaterialTheme.colorScheme.onPrimary
                !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

/** What the choices add up to: one accent hero with the totals, and any warning under it. */
@Composable
private fun PlanSummary(start: JlptLevel, target: JlptLevel, plan: CoursePlan?, ownDeadline: Boolean) {
    val levels = JlptLevel.between(start, target)
    HeroBlock(color = accentBlockColor(), art = "計", modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)) {
        BlockEyebrow("Your plan")
        Text(
            text = if (levels.size == 1) "${target.label} only" else "${levels.first().label} to ${levels.last().label}, in order",
            fontSize = 24.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (plan == null) {
            Text("Counting", color = Color.White.copy(alpha = 0.86f), modifier = Modifier.padding(top = 8.dp))
            return@HeroBlock
        }
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Figure("${plan.kanjiRemaining}", "kanji", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f))
            Figure("${plan.vocabRemaining}", "words", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f))
            Figure("${plan.grammarRemaining}", "grammar", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f))
        }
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

                        plan.heldByDailyMost && plan.projectedFinish != null ->
                            " At your daily most everything is learned by ${plan.projectedFinish.courseFormat()}, " +
                                    "after ${if (ownDeadline) "your date" else "the planned finish"}."

                        ownDeadline && plan.finishDate != null ->
                            " Everything is learned by ${plan.finishDate.courseFormat()}."

                        plan.reviewDays > 0 && plan.finishDate != null ->
                            " New material finishes by ${plan.finishDate.courseFormat()}, and the last " +
                                    "${countOf(plan.reviewDays, "day")} before the exam are for review."

                        else -> " New material runs up to the exam."
                    },
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White,
            modifier = Modifier.padding(top = 16.dp)
        )
    }
    if (plan != null && (plan.heldByDailyMost || plan.vocabPerDay > 40)) {
        Column(
            modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (plan.heldByDailyMost) {
                Text(
                    text = "To finish by the date, raise the daily most or choose a later date.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (plan.vocabPerDay > 40) {
                Text(
                    text = "That is a heavy pace: three hours or more a day. A later exam date or a lower level makes it lighter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private val KanjiMostChoices = listOf(3, 5, 8, 10, 15)
private val WordsMostChoices = listOf(10, 15, 20, 30, 40)
private val ReadingMostChoices = listOf(1, 2, 3, 5)

/** One kind of new material and its daily most: no limit, or one of [choices]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyMostRow(title: String, choices: List<Int>, value: Int?, onChange: (Int?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DateChoice("No limit", value == null) { onChange(null) }
            choices.forEach { n -> DateChoice("$n", value == n) { onChange(n) } }
        }
    }
}

/** A date of the learner's own, in a pull-up calendar: any day from tomorrow on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OwnDatePicker(initial: LocalDate?, onPicked: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val zone = TimeZone.UTC
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial?.atStartOfDayIn(zone)?.toEpochMilliseconds(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                Instant.fromEpochMilliseconds(utcTimeMillis).toLocalDateTime(zone).date > today
        }
    )
    MultiplatformDialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Your date",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)
            )
            DatePicker(state = pickerState, title = null, headline = null, showModeToggle = false)
            val picked = pickerState.selectedDateMillis?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(zone).date }
            Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                InvertedButton(
                    onClick = { picked?.let(onPicked) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = picked?.let { "Finish by ${it.courseFormat()}" } ?: "Choose a day",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.padding(top = 8.dp)) {
                Text("Cancel", fontWeight = FontWeight.Bold)
            }
        }
    }
}
