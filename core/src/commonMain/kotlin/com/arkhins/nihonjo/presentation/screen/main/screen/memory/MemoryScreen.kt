package com.arkhins.nihonjo.presentation.screen.main.screen.memory

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.onStart
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.srs.ChartPart
import com.arkhins.nihonjo.core.srs.MemoryBand
import com.arkhins.nihonjo.core.srs.MemoryItem
import com.arkhins.nihonjo.core.srs.MemoryReport
import com.arkhins.nihonjo.core.srs.SrsPracticeType
import com.arkhins.nihonjo.core.srs.StudyMemory
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.editorial.EditorialTabs
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.MemoryBandTile
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.RingValue
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.RingsChart
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.tint
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import org.koin.compose.koinInject

/** The most cards one "Review" starts: the weakest of the band, so a session stays short. */
private const val MostPerReview = 40

/**
 * Memory: every kanji and word still reviewed, grouped as the Memory chart is (strong, good, fading,
 * weak, by how much of it would be left in a month), the weakest first. Each opens its own page, and
 * the weakest of a band can be reviewed from here. The list is read again whenever the page comes
 * back, so an item moves up once it has been reviewed.
 */
@Composable
fun MemoryScreen(bandName: String?, mainNavigationState: MainNavigationState) {
    val studyMemory = koinInject<StudyMemory>()
    val courseManager = koinInject<CourseManager>()
    val timeUtils = koinInject<TimeUtils>()
    val report by produceState<MemoryReport?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect { value = studyMemory.memoryReport(details = true) }
    }
    var part by rememberSaveable { mutableStateOf<String?>(null) }
    var band by rememberSaveable { mutableStateOf(bandName) }

    val items = report?.items.orEmpty()
    val parts = ChartPart.entries.filter { p -> items.any { it.part == p } }
    val shownPart = parts.firstOrNull { it.name == part } ?: parts.firstOrNull()
    val ofPart = items.filter { it.part == shownPart }
    val shownBand = MemoryBand.entries.firstOrNull { it.name == band }
    val shown = ofPart.filter { shownBand == null || it.band == shownBand }

    // The practice that lifts them is the one of each item's weakest card; the biggest group goes first,
    // and the rest can be reviewed next time (they are still the weakest when the page comes back).
    val review: Pair<SrsPracticeType, List<MemoryItem>>? = shown.groupBy { it.weakest }
        .maxByOrNull { it.value.size }?.let { (type, list) -> type to list.take(MostPerReview) }

    EditorialPage(
        title = "Memory",
        glyph = "記",
        onBack = { mainNavigationState.navigateBack() },
        eyebrow = "Progress · held a month from now",
        scrollable = false,
        bottomBar = if (review == null) null else {
            {
                val (type, list) = review
                EditorialStartButton(
                    title = "Review ${list.size}",
                    detail = "${if (list.size < shown.size) "The weakest ${list.size}" else "All of these"} · ${practiceName(type)}",
                    onClick = { startReview(mainNavigationState, type, list) }
                )
            }
        }
    ) {
        val loaded = report
        if (loaded == null) {
            Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@EditorialPage
        }
        if (items.isEmpty()) {
            Text(
                "Review a few kanji or words and each shows here, with how firmly you hold it.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 16.dp)
            )
            return@EditorialPage
        }
        if (parts.size > 1) {
            EditorialTabs(
                options = parts,
                selected = shownPart!!,
                label = { p -> "${p.label} ${items.count { it.part == p }}" },
                onSelect = { part = it.name }
            )
        }
        // The bands, as on the chart: tap one to show only it, tap it again to show all.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MemoryBand.entries.forEach { b ->
                MemoryBandTile(
                    band = b,
                    count = ofPart.count { it.band == b },
                    modifier = Modifier.weight(1f),
                    selected = b == shownBand,
                    onClick = { band = if (b == shownBand) null else b.name }
                )
            }
        }
        Text(
            when {
                shown.isEmpty() -> "No ${shownPart!!.label.lowercase()} ${shownBand?.label?.lowercase()?.let { "are $it" } ?: "yet"}. " +
                        "Tap the band again to see them all."
                shownBand == null -> "All ${shown.size}, the weakest first. The ring is what is left in a month with no reviews. Tap a band to show only it."
                else -> "${shown.size} ${shownBand.label.lowercase()}, the weakest first. The ring is what is left in a month with no reviews."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 2.dp)
        )
        val now = remember(loaded) { timeUtils.now() }
        // Grouped by band, weakest first, each group under its name; one band on its own needs no heading.
        val groups = shown.groupBy { it.band }.toList()
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(top = 6.dp, bottom = 12.dp)
        ) {
            groups.forEach { (groupBand, list) ->
                if (shownBand == null) {
                    item(key = "band:${groupBand.name}") {
                        EditorialSection(
                            english = groupBand.label,
                            japanese = when (groupBand) {
                                MemoryBand.Strong -> "強"
                                MemoryBand.Good -> "良"
                                MemoryBand.Fading -> "薄"
                                MemoryBand.Weak -> "弱"
                            },
                            trailing = {
                                Text(
                                    text = list.size.toString(),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = groupBand.tint.color
                                )
                            }
                        )
                    }
                }
                items(list, key = { "${it.part}:${it.key}" }) { item ->
                    MemoryRow(item, now) {
                        mainNavigationState.navigate(MainDestination.Info(infoOf(item)))
                    }
                }
            }
        }
    }
}

private fun infoOf(item: MemoryItem): InfoScreenData = when (val word = item.word) {
    null -> InfoScreenData.Letter(item.key)
    else -> InfoScreenData.Vocab(word.data.dictionaryId, word.data.kanjiReading, word.data.kanaReading)
}

private fun practiceName(type: SrsPracticeType): String = when (type) {
    SrsPracticeType.LetterWriting -> "writing"
    SrsPracticeType.LetterReading -> "kanji flashcards"
    SrsPracticeType.VocabReadingPicker -> "reading quiz"
    else -> "word flashcards"
}

/** A normal review: each answer moves the card's schedule, so the item's memory changes with it. */
private fun startReview(navigation: MainNavigationState, type: SrsPracticeType, items: List<MemoryItem>) {
    when (type) {
        SrsPracticeType.LetterWriting, SrsPracticeType.LetterReading -> navigation.navigate(
            MainDestination.LetterPractice(
                LetterPracticeScreenConfiguration(
                    practiceType = if (type == SrsPracticeType.LetterWriting) ScreenLetterPracticeType.Writing else ScreenLetterPracticeType.Reading,
                    cards = items.map { LetterPracticeScreenConfiguration.Card(it.key, it.deckId) },
                    startAtOnce = true
                )
            )
        )
        else -> navigation.navigate(
            MainDestination.VocabPractice(
                VocabPracticeScreenConfiguration(
                    cards = items.mapNotNull { item -> item.key.toLongOrNull()?.let { VocabPracticeScreenConfiguration.Card(it, item.deckId) } },
                    practiceType = if (type == SrsPracticeType.VocabReadingPicker) ScreenVocabPracticeType.ReadingPicker else ScreenVocabPracticeType.Flashcard,
                    startAtOnce = true
                )
            )
        )
    }
}

/**
 * How firmly it is held today and a month from now (the ring's number, which sets its band), and
 * when it comes back next, in plain words. Both figures are named: they are two different days.
 */
private fun nextLine(item: MemoryItem, now: kotlinx.datetime.Instant): String {
    val held = "${item.nowPercent}% today, ${item.percent}% in a month"
    val next = item.nextReview ?: return held
    val days = ((next - now).inWholeHours + 12) / 24
    val due = when {
        days <= 0 -> "due now"
        days == 1L -> "review tomorrow"
        else -> "review in $days days"
    }
    return "$held · $due"
}

@Composable
private fun MemoryRow(item: MemoryItem, now: kotlinx.datetime.Instant, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    val tint = item.band.tint
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 3.dp)
            .plainCard(RoundedCornerShape(22.dp))
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (item.part == ChartPart.Kanji) {
            Box(
                Modifier.size(48.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(item.written, fontFamily = MaterialTheme.japaneseFontFamily, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = MaterialTheme.colorScheme.onSurface)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(
                    item.meaning.ifBlank { item.written },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(nextLine(item, now), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        } else {
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                item.reading?.let {
                    Text(it, fontFamily = MaterialTheme.japaneseFontFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        item.written,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        item.meaning,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp, bottom = 2.dp)
                    )
                }
                Text(nextLine(item, now), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
        // How much of it a month from now, as one ring.
        RingsChart(
            rings = listOf(RingValue(item.band.label, item.percent / 100f, tint.color)),
            modifier = Modifier.width(46.dp).padding(start = 8.dp),
            centre = "${item.percent}",
            centreColor = tint.color,
            centreSize = 12.sp,
            maxStroke = 4.dp
        )
    }
}
