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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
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
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenData
import org.koin.compose.koinInject

private val WeekdayShort = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val MonthLong = listOf(
    "January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"
)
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
            total = loaded.byDay[selected]?.size ?: 0,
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
                counts = loaded.byDay,
                onPicked = { day -> picking = false; go(today.daysUntil(day)) },
                onDismiss = { picking = false }
            )
        }
    }
}

/**
 * The day at the top as a block: its name and date, the total that comes back on it very big, and
 * the arrows for the day before and after. Tap the block for the calendar.
 */
@Composable
private fun DateBar(
    date: LocalDate,
    today: LocalDate,
    total: Int,
    canGoBack: Boolean,
    canGoOn: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onPick: () -> Unit
) {
    val white = androidx.compose.ui.graphics.Color.White
    HeroBlock(
        color = StudyTint.Sentences.block,
        modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp),
        art = "暦",
        onClick = onPick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BlockEyebrow(date.relative(today))
                Text(
                    date.label(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = white,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ArrowTile(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous day", canGoBack, onBack)
            Spacer(Modifier.size(8.dp))
            ArrowTile(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next day", canGoOn, onNext)
        }
        Row(
            modifier = Modifier.padding(top = 6.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                total.toString(),
                fontSize = 64.sp,
                lineHeight = 68.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-2).sp,
                color = white,
                maxLines = 1
            )
            Text(
                if (total == 1) "review" else "reviews",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = white.copy(alpha = 0.9f),
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }
        Text(
            "Tap to pick a day",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = white.copy(alpha = 0.82f)
        )
    }
}

/** A round arrow on the block: white on a faint white disc, dimmed when there is no day that way. */
@Composable
private fun ArrowTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(androidx.compose.foundation.shape.CircleShape)
            .background(androidx.compose.ui.graphics.Color.White.copy(alpha = if (enabled) 0.22f else 0.1f))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, contentDescription = label,
            tint = androidx.compose.ui.graphics.Color.White.copy(alpha = if (enabled) 1f else 0.4f),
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
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier.weight(1f).clip(shape)
                    .background(if (isSelected) tint.block else if (open) plainCardColor() else MaterialTheme.colorScheme.surfaceContainerLow)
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
                // Today's number is in the colour, so it stands out in the strip.
                Text(
                    day.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (day == today && !isSelected) tint.color else ink
                )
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
        Modifier.size(54.dp),
        contentAlignment = Alignment.Center
    ) {
        GlyphTile(card.written, tint.block, 54.dp, Modifier.clickable { haptic(Haptic.Tick); onClick() }, fontSize = 26.sp)
    }
}

@Composable
private fun WordDueRow(card: DueCard, tint: StudyTint, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Column(
        Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp)
            .plainCard(RoundedCornerShape(22.dp))
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp)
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

/**
 * A pull-up calendar: any day from today to the last one with reviews. Under each date is how
 * many come back on it, small, in the accent colour.
 */
@Composable
private fun ReviewDatePicker(
    initial: LocalDate,
    today: LocalDate,
    last: LocalDate,
    counts: Map<LocalDate, List<DueCard>>,
    onPicked: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = rememberHaptic()
    var picked by remember { mutableStateOf(initial) }
    // The month shown, as its first day.
    var month by remember { mutableStateOf(LocalDate(initial.year, initial.monthNumber, 1)) }
    val firstMonth = LocalDate(today.year, today.monthNumber, 1)
    val lastMonth = LocalDate(last.year, last.monthNumber, 1)
    val accent = MaterialTheme.colorScheme.primary

    MultiplatformDialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Pick a day",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)
            )
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).plainCard().padding(horizontal = 8.dp, vertical = 14.dp)
            ) {
                // The month, how much comes back in it, and the arrows to the months beside it.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val monthTotal = counts.entries.sumOf { (day, cards) ->
                        if (day.year == month.year && day.monthNumber == month.monthNumber) cards.size else 0
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${MonthLong[month.monthNumber - 1]} ${month.year}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when (monthTotal) {
                                0 -> "Nothing comes back this month"
                                1 -> "1 review this month"
                                else -> "$monthTotal reviews this month"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (monthTotal > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    MonthArrow(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Month before", month > firstMonth) {
                        haptic(Haptic.Tick); month = month.plus(-1, DateTimeUnit.MONTH)
                    }
                    MonthArrow(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Month after", month < lastMonth) {
                        haptic(Haptic.Tick); month = month.plus(1, DateTimeUnit.MONTH)
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    WeekdayShort.forEach { name ->
                        Text(
                            text = name.take(1),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                // Weeks start on Monday, as the strip on the page does.
                val lead = month.dayOfWeek.ordinal
                val days = month.daysUntil(month.plus(1, DateTimeUnit.MONTH))
                val weeks = (lead + days + 6) / 7
                for (week in 0 until weeks) {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        for (column in 0 until 7) {
                            val number = week * 7 + column - lead + 1
                            if (number < 1 || number > days) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                val day = LocalDate(month.year, month.monthNumber, number)
                                val open = day >= today && day <= last
                                val isPicked = day == picked
                                val count = counts[day]?.size ?: 0
                                Column(
                                    modifier = Modifier.weight(1f).padding(horizontal = 2.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isPicked) accent else Color.Transparent)
                                        .then(if (open) Modifier.clickable { haptic(Haptic.Tick); picked = day } else Modifier)
                                        .padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = number.toString(),
                                        fontSize = 16.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = if (isPicked || day == today) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            isPicked -> MaterialTheme.colorScheme.onPrimary
                                            !open -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    // How many come back on the day: small, in the accent colour.
                                    Text(
                                        text = if (open && count > 0) count.toString() else " ",
                                        fontSize = 11.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPicked) MaterialTheme.colorScheme.onPrimary else accent,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 16.dp)) {
                InvertedButton(onClick = { onPicked(picked) }, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Show " + picked.relative(today).lowercase().let { r -> if (r.startsWith("in ")) picked.label() else r },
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

/** An arrow to the month before or after: a small round tile, grey when there is none. */
@Composable
private fun MonthArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(13.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, label, Modifier.size(22.dp),
            if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    }
}
