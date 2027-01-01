package com.arkhins.nihonjo.presentation.screen.main.screen.memory

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.srs.DueCard
import com.arkhins.nihonjo.core.srs.ReviewSchedule
import com.arkhins.nihonjo.core.srs.SrsPracticeType
import com.arkhins.nihonjo.core.srs.StudyMemory
import com.arkhins.nihonjo.presentation.common.InvertedButton
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.softCard
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenData
import org.koin.compose.koinInject

private val WeekdayShort = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val MonthShort = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** At least this many days can be swiped through, even when nothing is due that far yet. */
private const val MinDaysAhead = 60

/** How each kind of review is named and coloured on the page, in the order they are listed. */
private data class ReviewKind(val type: SrsPracticeType, val title: String, val japanese: String, val tint: StudyTint)

private val Kinds = listOf(
    ReviewKind(SrsPracticeType.LetterReading, "Kanji flashcards", "字", StudyTint.Kanji),
    ReviewKind(SrsPracticeType.LetterWriting, "Kanji writing", "書", StudyTint.Kanji),
    ReviewKind(SrsPracticeType.VocabReadingPicker, "Word quiz", "問", StudyTint.Words),
    ReviewKind(SrsPracticeType.VocabFlashcard, "Word flashcards", "語", StudyTint.Words),
    ReviewKind(SrsPracticeType.VocabWriting, "Word writing", "綴", StudyTint.Words)
)

private fun LocalDate.label(): String = "${WeekdayShort[dayOfWeek.ordinal]} $dayOfMonth ${MonthShort[monthNumber - 1]} $year"

private fun LocalDate.relative(today: LocalDate): String = when (today.daysUntil(this)) {
    0 -> "Today"
    1 -> "Tomorrow"
    else -> "In ${today.daysUntil(this)} days"
}

/**
 * Reviews ahead: everything that comes back on one day (kanji flashcards, kanji writing, the word quiz
 * and the rest), one day a page. It opens on tomorrow; swipe for the next or previous day, or pick a
 * day from the calendar at the top. Read again whenever the page comes back.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReviewsAheadScreen(mainNavigationState: MainNavigationState) {
    val studyMemory = koinInject<StudyMemory>()
    val courseManager = koinInject<CourseManager>()
    val schedule by produceState<ReviewSchedule?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect { value = studyMemory.reviewSchedule() }
    }
    var picking by remember { mutableStateOf(false) }

    EditorialPage(
        title = "Reviews ahead",
        glyph = "先",
        onBack = { mainNavigationState.navigateBack() },
        eyebrow = "Progress · what comes back each day",
        scrollable = false
    ) {
        val loaded = schedule
        if (loaded == null) {
            Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@EditorialPage
        }
        val today = loaded.today
        val pageCount = maxOf(today.daysUntil(loaded.lastDay), MinDaysAhead) + 1
        val pager = rememberPagerState(initialPage = 1) { pageCount }
        val scope = rememberCoroutineScope()
        val haptic = rememberHaptic()
        val selected = today.plus(pager.currentPage, DateTimeUnit.DAY)
        fun go(page: Int) {
            scope.launch { pager.animateScrollToPage(page.coerceIn(0, pageCount - 1)) }
        }
        LaunchedEffect(pager.currentPage) { haptic(Haptic.Step) }

        DateBar(
            date = selected,
            today = today,
            canGoBack = pager.currentPage > 0,
            canGoOn = pager.currentPage < pageCount - 1,
            onBack = { haptic(Haptic.Tick); go(pager.currentPage - 1) },
            onNext = { haptic(Haptic.Tick); go(pager.currentPage + 1) },
            onPick = { haptic(Haptic.Tick); picking = true }
        )
        WeekStrip(
            selected = selected,
            today = today,
            counts = loaded.byDay,
            onSelect = { day -> haptic(Haptic.Tick); go(today.daysUntil(day)) }
        )
        HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().weight(1f), beyondViewportPageCount = 1) { page ->
            val day = today.plus(page, DateTimeUnit.DAY)
            DayPage(
                day = day,
                today = today,
                cards = loaded.byDay[day].orEmpty(),
                onOpen = { card ->
                    val data = card.word?.data
                    mainNavigationState.navigate(
                        MainDestination.Info(
                            if (data == null) InfoScreenData.Letter(card.key)
                            else InfoScreenData.Vocab(data.dictionaryId, data.kanjiReading, data.kanaReading)
                        )
                    )
                }
            )
        }

        if (picking) {
            ReviewDatePicker(
                initial = selected,
                today = today,
                last = today.plus(pageCount - 1, DateTimeUnit.DAY),
                onPicked = { day -> picking = false; go(today.daysUntil(day)) },
                onDismiss = { picking = false }
            )
        }
    }
}

/** ‹ the day and its date, tap it for the calendar › */
@Composable
private fun DateBar(
    date: LocalDate,
    today: LocalDate,
    canGoBack: Boolean,
    canGoOn: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onPick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArrowTile(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous day", canGoBack, onBack)
        Row(
            Modifier.weight(1f).padding(horizontal = 8.dp).clip(RoundedCornerShape(16.dp))
                .softCard(StudyTint.Sentences, RoundedCornerShape(16.dp))
                .clickable(onClick = onPick)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(34.dp).background(StudyTint.Sentences.color, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("暦", fontFamily = MaterialTheme.japaneseFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = androidx.compose.ui.graphics.Color.White)
            }
            Column(Modifier.padding(start = 12.dp)) {
                Text(date.relative(today), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    date.label() + " · tap to pick a day",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        ArrowTile(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next day", canGoOn, onNext)
    }
}

@Composable
private fun ArrowTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, contentDescription = label,
            tint = if (enabled) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            modifier = Modifier.size(26.dp)
        )
    }
}

/** The week around the day shown, each day with how much comes back on it. */
@Composable
private fun WeekStrip(selected: LocalDate, today: LocalDate, counts: Map<LocalDate, List<DueCard>>, onSelect: (LocalDate) -> Unit) {
    // The week starts on Monday; before today nothing can be picked.
    val monday = selected.plus(-selected.dayOfWeek.ordinal, DateTimeUnit.DAY)
    val tint = StudyTint.Sentences
    Row(
        Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        (0 until 7).forEach { i ->
            val day = monday.plus(i, DateTimeUnit.DAY)
            val open = day >= today
            val isSelected = day == selected
            val n = counts[day]?.size ?: 0
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier.weight(1f).clip(shape)
                    .background(if (isSelected) tint.color else MaterialTheme.colorScheme.surfaceContainerLow)
                    .then(if (day == today && !isSelected) Modifier.border(1.5.dp, tint.color.copy(alpha = 0.6f), shape) else Modifier)
                    .then(if (open) Modifier.clickable { onSelect(day) } else Modifier)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val ink = when {
                    isSelected -> androidx.compose.ui.graphics.Color.White
                    open -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                }
                Text(WeekdayShort[i].take(1), style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.8f))
                Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ink)
                Text(
                    if (!open || n == 0) "–" else n.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) ink else if (n > 0) tint.color else MaterialTheme.colorScheme.outline,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayPage(day: LocalDate, today: LocalDate, cards: List<DueCard>, onOpen: (DueCard) -> Unit) {
    if (cards.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            Text("Nothing comes back", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(
                "No reviews are due on ${day.label()}. Swipe for another day.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        return
    }
    val groups = Kinds.mapNotNull { kind -> cards.filter { it.type == kind.type }.takeIf { it.isNotEmpty() }?.let { kind to it } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text(
                buildString {
                    append("${cards.size} ${if (cards.size == 1) "review" else "reviews"}")
                    append(" · ")
                    append(groups.joinToString(", ") { (kind, list) -> "${list.size} ${kind.title.lowercase()}" })
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 4.dp)
            )
            if (day == today) {
                Text(
                    "Today also holds anything overdue. The daily review limit can move some to the next day.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 2.dp)
                )
            }
        }
        groups.forEach { (kind, list) ->
            item(key = kind.type.name) {
                EditorialSection("${kind.title} · ${list.size}", kind.japanese)
            }
            if (kind.type == SrsPracticeType.LetterReading || kind.type == SrsPracticeType.LetterWriting) {
                // Kanji as tiles, many to a row.
                item(key = "${kind.type.name}-tiles") {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        list.forEach { card -> KanjiDueTile(card, kind.tint) { onOpen(card) } }
                    }
                }
            } else {
                items(list, key = { "${kind.type.name}-${it.key}" }) { card -> WordDueRow(card, kind.tint) { onOpen(card) } }
            }
        }
    }
}

@Composable
private fun KanjiDueTile(card: DueCard, tint: StudyTint, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Box(
        Modifier.size(54.dp).softCard(tint, RoundedCornerShape(15.dp)).clickable { haptic(Haptic.Tick); onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(card.written, fontFamily = MaterialTheme.japaneseFontFamily, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun WordDueRow(card: DueCard, tint: StudyTint, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Column(
        Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp)
            .softCard(tint, RoundedCornerShape(18.dp))
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        card.reading?.let {
            Text(it, fontFamily = MaterialTheme.japaneseFontFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(card.written, fontFamily = MaterialTheme.japaneseFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            Text(
                card.meaning,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 10.dp, bottom = 2.dp)
            )
        }
    }
}

/** A pull-up calendar: any day from today to the last one with reviews. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewDatePicker(initial: LocalDate, today: LocalDate, last: LocalDate, onPicked: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val zone = TimeZone.UTC
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDayIn(zone).toEpochMilliseconds(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                Instant.fromEpochMilliseconds(utcTimeMillis).toLocalDateTime(zone).date.let { it >= today && it <= last }
        }
    )
    MultiplatformDialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Pick a day",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)
            )
            DatePicker(state = pickerState, title = null, headline = null, showModeToggle = false)
            val picked = pickerState.selectedDateMillis?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(zone).date }
            Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                InvertedButton(onClick = { picked?.let(onPicked) }, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = picked?.let { "Show ${it.relative(today).lowercase().let { r -> if (r.startsWith("in ")) it.label() else r }}" } ?: "Choose a day",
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
