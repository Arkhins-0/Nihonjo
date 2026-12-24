package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.onStart
import kotlinx.datetime.Instant
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.GrammarReviewManager
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.ReadingProgressManager
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.srs.VocabPracticeType
import com.arkhins.nihonjo.core.srs.VocabSrsManager
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.EditorialTabs
import com.arkhins.nihonjo.presentation.common.editorial.PartCard
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.WideColumnGap
import com.arkhins.nihonjo.presentation.common.ui.WideLayout
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseContentMaxWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.data.DeckPickerScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.DeckCardHeader
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.DeckCardSurface
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.deckTint
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.lastStudiedSince
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreen
import kotlin.math.roundToInt

enum class LibrarySection(val label: String) {
    Course("Course"),
    MyDecks("My decks"),
    Dictionary("Dictionary")
}

/**
 * Everything to study or look up, each in one place: the course by level,
 * the decks you make yourself, and the dictionary.
 */
@Composable
fun LibraryScreen(mainNavigationState: MainNavigationState) {
    var section by rememberSaveable { mutableStateOf(LibrarySection.Course) }
    val stateHolder = rememberSaveableStateHolder()

    // Header, tabs and content share one frame, so on a wide window they line up
    // instead of a left-hand header over a centred strip.
    WideLayout { wide ->
        Column(Modifier.fillMaxSize()) {
            EditorialHeader(title = "Library", glyph = "書", eyebrow = "Course, your decks, dictionary")
            EditorialTabs(
                options = LibrarySection.entries,
                selected = section,
                label = { it.label },
                onSelect = { section = it }
            )
            Box(Modifier.fillMaxWidth().weight(1f)) {
                stateHolder.SaveableStateProvider(section.name) {
                    when (section) {
                        LibrarySection.Course -> CourseSection(mainNavigationState, wide)
                        LibrarySection.MyDecks -> MyDecksSection(mainNavigationState, wide)
                        LibrarySection.Dictionary -> SearchScreen(mainNavigationState = mainNavigationState)
                    }
                }
            }
        }
    }
}

/** One column on a phone; two on a wide window, where each level or deck takes a cell. */
@Composable
private fun LibraryList(wide: Boolean, content: LazyGridScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (wide) 2 else 1),
            modifier = Modifier.fillMaxHeight().then(if (wide) Modifier else Modifier.widthIn(max = CourseContentMaxWidth)),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(if (wide) WideColumnGap / 2 else 0.dp),
            content = content
        )
    }
}

/** An item that runs across every column: notes, section titles, buttons. */
private fun LazyGridScope.fullLine(key: Any? = null, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

// region Course

private data class CourseLevelBlock(
    val level: JlptLevel,
    val state: TileState,
    val isCurrent: Boolean,
    val isGoal: Boolean,
    val letterDeckId: Long?,
    val vocabDeckId: Long?,
    val kanji: Pair<Int, Int>?,
    val words: Pair<Int, Int>?,
    val grammar: Pair<Int, Int>,
    val reading: Pair<Int, Int>
) {
    /** How far the whole level has come, from every part it shows. */
    val fraction: Float
        get() {
            val parts = listOfNotNull(kanji, words, grammar, reading)
            val total = parts.sumOf { it.second }
            return if (total == 0) 0f else parts.sumOf { it.first }.toFloat() / total
        }
}

/** One card per JLPT level: its kanji and word decks, its grammar and its reading. */
@Composable
private fun CourseSection(navigation: MainNavigationState, wide: Boolean) {
    val courseManager = koinInject<CourseManager>()
    val content = koinInject<CourseContentRepository>()
    val grammarReviews = koinInject<GrammarReviewManager>()
    val readingProgress = koinInject<ReadingProgressManager>()

    val blocks by produceState<List<CourseLevelBlock>?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect {
            val dashboard = courseManager.dashboard()
            val started = grammarReviews.learnedIds()
            val scores = readingProgress.scores()
            val progressByLevel = dashboard?.levels?.associateBy { it.level }.orEmpty()
            value = (dashboard?.let { JlptLevel.upTo(it.target) } ?: JlptLevel.entries).map { level ->
                val progress = progressByLevel[level]
                val grammarIds = content.grammar(level).map { it.id }
                val readingIds = content.reading(level).map { it.id }
                val isCurrent = dashboard?.currentLevel == level
                CourseLevelBlock(
                    level = level,
                    state = when {
                        dashboard == null -> TileState.Open
                        level.number < dashboard.currentLevel.number -> TileState.Locked
                        level.number > dashboard.currentLevel.number -> TileState.Done
                        else -> TileState.Open
                    },
                    isCurrent = isCurrent,
                    isGoal = dashboard?.target == level,
                    letterDeckId = dashboard?.settings?.letterDeckIds?.get(level.number),
                    vocabDeckId = dashboard?.settings?.vocabDeckIds?.get(level.number),
                    kanji = progress?.let { it.kanjiStarted to it.kanjiTotal },
                    words = progress?.let { it.vocabStarted to it.vocabTotal },
                    grammar = grammarIds.count { it in started } to grammarIds.size,
                    reading = readingIds.count { it in scores } to readingIds.size
                )
            }
        }
    }

    LibraryList(wide) {
        val list = blocks ?: return@LibraryList
        if (list.none { it.letterDeckId != null }) {
            fullLine {
                EditorialNote(
                    "Start the course on the Study tab to get kanji and word decks for each level. " +
                            "Grammar and reading can be read any time."
                )
            }
        }
        list.forEach { block ->
            // A level is one cell: two levels side by side on a wide window.
            item(key = "level-${block.level.number}") { LevelCard(block, navigation) }
        }
        fullLine {
            EditorialNote(
                "Decks and grammar can be looked through any time. A reading passage opens when the course opens it, " +
                        "once you know its kanji, so its questions stay a real test. New cards only come from the level you are learning now.",
                Modifier.padding(top = 8.dp)
            )
        }
    }
}

/**
 * A level as a card: a strip in the level's colour with its name and where you are,
 * then its four parts as soft tiles. Levels you are not on start folded to the strip;
 * tapping the strip opens them, since everything can still be read.
 */
@Composable
private fun LevelCard(block: CourseLevelBlock, navigation: MainNavigationState) {
    val haptic = rememberHaptic()
    val foldable = block.state != TileState.Open
    var expanded by rememberSaveable(block.level.number) { mutableStateOf(!foldable) }
    val shape = RoundedCornerShape(24.dp)
    val level = block.level
    val color = levelTint(level.label).color
    val percent = (block.fraction * 100).roundToInt()
    val status = when (block.state) {
        TileState.Locked -> if (block.isGoal) {
            val before = JlptLevel.entries.firstOrNull { it.number == level.number + 1 }
            if (before != null) "Your goal · opens after ${before.label}" else "Your goal"
        } else "Later"

        TileState.Done -> "Finished"
        TileState.Open -> when {
            block.isCurrent -> "Learning now · $percent%"
            percent > 0 -> "$percent% started"
            else -> "Open to read"
        }
    }
    val dim = when {
        expanded -> 1f
        block.state == TileState.Locked -> if (block.isGoal) 0.8f else 0.6f
        else -> 0.85f
    }

    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 6.dp)
            .alpha(dim)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .background(color)
                .then(
                    if (foldable) Modifier.clickable { haptic(Haptic.Tick); expanded = !expanded }
                    else Modifier
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = level.label,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = Color.White
            )
            Text(
                text = status,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
            if (foldable) {
                val rotation = animateFloatAsState(if (expanded) 180f else 0f).value
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Fold" else "Open",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = rotation }
                )
            }
        }
        AnimatedVisibility(visible = expanded, enter = expandVertically(), exit = shrinkVertically()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LevelTile(
                        glyph = "字", title = "Kanji", tint = StudyTint.Kanji,
                        counts = block.kanji, noDeck = block.letterDeckId == null,
                        onClick = block.letterDeckId?.let { deckId ->
                            {
                                navigation.navigate(
                                    MainDestination.DeckDetails(DeckDetailsScreenConfiguration.LetterDeck(deckId))
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    LevelTile(
                        glyph = "語", title = "Words", tint = StudyTint.Words,
                        counts = block.words, noDeck = block.vocabDeckId == null,
                        onClick = block.vocabDeckId?.let { deckId ->
                            {
                                navigation.navigate(
                                    MainDestination.DeckDetails(DeckDetailsScreenConfiguration.VocabDeck(deckId))
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LevelTile(
                        glyph = "法", title = "Grammar", tint = StudyTint.Grammar,
                        counts = block.grammar, noDeck = false,
                        onClick = { navigation.navigate(MainDestination.GrammarList(level.number)) },
                        modifier = Modifier.weight(1f)
                    )
                    LevelTile(
                        glyph = "読", title = "Reading", tint = StudyTint.Sentences,
                        counts = block.reading, noDeck = false,
                        onClick = { navigation.navigate(MainDestination.ReadingList(level.number)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** One part of a level: its kanji, name, "x of y" and a thin bar in the part's colour. */
@Composable
private fun LevelTile(
    glyph: String,
    title: String,
    tint: StudyTint,
    counts: Pair<Int, Int>?,
    noDeck: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHaptic()
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier.clip(shape)
            .background(tint.soft)
            .then(if (onClick != null) Modifier.clickable { haptic(Haptic.Tick); onClick() } else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = glyph,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = tint.color
        )
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 2.dp)
        )
        Text(
            text = when {
                counts != null -> "${counts.first} of ${counts.second}"
                noDeck -> "Comes with the course"
                else -> "—"
            },
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val fraction = counts?.let { (done, total) -> if (total == 0) 0f else done.toFloat() / total } ?: 0f
        Box(
            Modifier.padding(top = 6.dp).fillMaxWidth().height(4.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f))
        ) {
            Box(
                Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(4.dp).clip(CircleShape)
                    .background(tint.color)
            )
        }
    }
}

// endregion

// region My decks

private data class OwnDeck(
    val id: Long,
    val title: String,
    val isKanji: Boolean,
    val size: Int,
    val new: Int,
    val due: Int,
    /** Cards started (done or waiting for review) out of all, 0f to 1f. */
    val fraction: Float,
    val lastReview: Instant?
)

/** Decks you make yourself. Course decks live under Course, so nothing shows twice. */
@Composable
private fun MyDecksSection(navigation: MainNavigationState, wide: Boolean) {
    val courseManager = koinInject<CourseManager>()
    val letterSrsManager = koinInject<LetterSrsManager>()
    val vocabSrsManager = koinInject<VocabSrsManager>()

    val decks by produceState<List<OwnDeck>?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect {
            val settings = courseManager.dashboard()?.settings
            val courseLetterIds = settings?.letterDeckIds?.values.orEmpty().toSet()
            val courseVocabIds = settings?.vocabDeckIds?.values.orEmpty().toSet()
            val locked = courseManager.lockedDecks()
            fun startedShare(done: Int, due: Int, new: Int): Float =
                (done + due + new).let { total -> if (total == 0) 0f else (done + due).toFloat() / total }
            val letters = letterSrsManager.getDecks().decks
                .filter { it.id !in courseLetterIds }
                .map { deck ->
                    val progress = deck.progressMap[LetterPracticeType.Reading]
                    OwnDeck(
                        id = deck.id, title = deck.title, isKanji = true, size = deck.items.size,
                        new = if (deck.id in locked.letterDeckIds) 0 else progress?.dailyNew?.size ?: 0,
                        due = progress?.dailyDue?.size ?: 0,
                        fraction = startedShare(progress?.done?.size ?: 0, progress?.due?.size ?: 0, progress?.new?.size ?: 0),
                        lastReview = deck.lastReview
                    )
                }
            val words = vocabSrsManager.getDecks().decks
                .filter { it.id !in courseVocabIds }
                .map { deck ->
                    val progress = deck.progressMap[VocabPracticeType.Flashcard]
                    OwnDeck(
                        id = deck.id, title = deck.title, isKanji = false, size = deck.items.size,
                        new = if (deck.id in locked.vocabDeckIds) 0 else progress?.dailyNew?.size ?: 0,
                        due = progress?.dailyDue?.size ?: 0,
                        fraction = startedShare(progress?.done?.size ?: 0, progress?.due?.size ?: 0, progress?.new?.size ?: 0),
                        lastReview = deck.lastReview
                    )
                }
            value = letters + words
        }
    }

    var choosingNewDeck by rememberSaveable { mutableStateOf(false) }

    LibraryList(wide) {
        val list = decks ?: return@LibraryList
        val kanjiDecks = list.filter { it.isKanji }
        val wordDecks = list.filterNot { it.isKanji }

        if (kanjiDecks.isNotEmpty()) {
            fullLine { EditorialSection("Kanji decks", "字") }
            kanjiDecks.forEach { deck -> item(key = "l${deck.id}") { OwnDeckCard(deck, navigation) } }
        }
        if (wordDecks.isNotEmpty()) {
            fullLine { EditorialSection("Word decks", "語") }
            wordDecks.forEach { deck -> item(key = "v${deck.id}") { OwnDeckCard(deck, navigation) } }
        }

        // One dark pill for a new deck; it opens the choice of a kanji or a word deck.
        fullLine(key = "new-deck") {
            Column(
                modifier = Modifier
                    .then(if (wide) Modifier.widthIn(max = CourseContentMaxWidth) else Modifier)
                    .fillMaxWidth()
                    .padding(top = 14.dp)
            ) {
                NewDeckPill(open = choosingNewDeck, onClick = { choosingNewDeck = !choosingNewDeck })
                AnimatedVisibility(visible = choosingNewDeck, enter = expandVertically(), exit = shrinkVertically()) {
                    Column(Modifier.padding(top = 8.dp)) {
                        PartCard(
                            glyph = "字",
                            title = "Kanji deck",
                            detail = "From a ready list, or kanji you pick",
                            tint = StudyTint.Kanji,
                            onClick = {
                                choosingNewDeck = false
                                navigation.navigate(MainDestination.DeckPicker(DeckPickerScreenConfiguration.Letters))
                            }
                        )
                        PartCard(
                            glyph = "語",
                            title = "Word deck",
                            detail = "From a ready list, or words you pick",
                            tint = StudyTint.Words,
                            onClick = {
                                choosingNewDeck = false
                                navigation.navigate(MainDestination.DeckPicker(DeckPickerScreenConfiguration.Vocab))
                            }
                        )
                    }
                }
            }
        }

        // Every kanji or word deck, the course's included, where they can be sorted and merged.
        fullLine(key = "all-decks") {
            Column(
                modifier = Modifier
                    .then(if (wide) Modifier.widthIn(max = CourseContentMaxWidth) else Modifier)
                    .fillMaxWidth()
                    .padding(top = 18.dp)
            ) {
                EditorialSection("All decks", "全")
                PartCard(
                    glyph = "字",
                    title = "Kanji decks",
                    detail = "Every kanji deck: sort, merge, add",
                    tint = StudyTint.Kanji,
                    onClick = { navigation.navigate(MainDestination.ManageDecks(kanji = true)) }
                )
                PartCard(
                    glyph = "語",
                    title = "Word decks",
                    detail = "Every word deck: sort, merge, add",
                    tint = StudyTint.Words,
                    onClick = { navigation.navigate(MainDestination.ManageDecks(kanji = false)) }
                )
            }
        }
    }
}

/** "New deck · From a list, or your own" as a dark pill, with + turning into × while the choice shows. */
@Composable
private fun NewDeckPill(open: Boolean, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    val container = MaterialTheme.colorScheme.onBackground
    val content = MaterialTheme.colorScheme.background
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin)
            .heightIn(min = 68.dp)
            .clip(CircleShape)
            .background(container)
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(start = 26.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("New deck", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = content)
            Text(
                text = "From a list, or your own",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = content.copy(alpha = 0.8f)
            )
        }
        Box(
            modifier = Modifier.size(48.dp).clip(CircleShape).background(content.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (open) Icons.Rounded.Close else Icons.Rounded.Add,
                contentDescription = if (open) "Close" else "New deck",
                modifier = Modifier.size(24.dp),
                tint = content
            )
        }
    }
}

@Composable
private fun OwnDeckCard(deck: OwnDeck, navigation: MainNavigationState) {
    val tint = deckTint(deck.title, if (deck.isKanji) StudyTint.Kanji else StudyTint.Words)
    DeckCardSurface(tint = tint) {
        DeckCardHeader(
            title = deck.title,
            detail = "${deck.size} ${if (deck.isKanji) "kanji" else "words"} · ${lastStudiedSince(deck.lastReview)}",
            fraction = deck.fraction,
            tint = tint,
            new = deck.new,
            due = deck.due,
            onClick = {
                navigation.navigate(
                    MainDestination.DeckDetails(
                        if (deck.isKanji) DeckDetailsScreenConfiguration.LetterDeck(deck.id)
                        else DeckDetailsScreenConfiguration.VocabDeck(deck.id)
                    )
                )
            }
        )
    }
}

// endregion
