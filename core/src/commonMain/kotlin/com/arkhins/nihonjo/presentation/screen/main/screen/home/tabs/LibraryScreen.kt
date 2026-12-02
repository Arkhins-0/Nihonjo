package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.onStart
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
import com.arkhins.nihonjo.presentation.common.editorial.EditorialRow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.EditorialTabs
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.common.ui.WideColumnGap
import com.arkhins.nihonjo.presentation.common.ui.WideLayout
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseContentMaxWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.data.DeckPickerScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.deckGlyph
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreen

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
            contentPadding = PaddingValues(bottom = 24.dp),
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
    val letterDeckId: Long?,
    val vocabDeckId: Long?,
    val kanji: Pair<Int, Int>?,
    val words: Pair<Int, Int>?,
    val grammar: Pair<Int, Int>,
    val reading: Pair<Int, Int>
)

/** One block per JLPT level: its kanji and word decks, its grammar and its reading. */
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
            item(key = "level-${block.level.number}") {
                Column {
                    EditorialSection(
                        english = when (block.state) {
                            TileState.Locked -> "${block.level.label} · opens later"
                            TileState.Done -> "${block.level.label} · finished"
                            TileState.Open -> if (block.isCurrent) "${block.level.label} · learning now" else block.level.label
                        },
                        japanese = block.level.label
                    )
                    block.letterDeckId?.let { deckId ->
                        EditorialRow(
                            glyph = "字", title = "Kanji",
                            detail = block.kanji?.let { (done, total) -> "$done of $total started" },
                            onClick = {
                                navigation.navigate(MainDestination.DeckDetails(DeckDetailsScreenConfiguration.LetterDeck(deckId)))
                            }
                        )
                    }
                    block.vocabDeckId?.let { deckId ->
                        EditorialRow(
                            glyph = "語", title = "Words",
                            detail = block.words?.let { (done, total) -> "$done of $total started" },
                            onClick = {
                                navigation.navigate(MainDestination.DeckDetails(DeckDetailsScreenConfiguration.VocabDeck(deckId)))
                            }
                        )
                    }
                    EditorialRow(
                        glyph = "文", title = "Grammar",
                        detail = "${block.grammar.first} of ${block.grammar.second} started",
                        onClick = { navigation.navigate(MainDestination.GrammarList(block.level.number)) }
                    )
                    EditorialRow(
                        glyph = "読", title = "Reading",
                        detail = "${block.reading.first} of ${block.reading.second} read",
                        onClick = { navigation.navigate(MainDestination.ReadingList(block.level.number)) }
                    )
                }
            }
        }
        fullLine {
            EditorialNote(
                "Everything here can be opened and read. New cards for practice only come from the level you are learning now."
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
    val due: Int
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
            val letters = letterSrsManager.getDecks().decks
                .filter { it.id !in courseLetterIds }
                .map { deck ->
                    val progress = deck.progressMap[LetterPracticeType.Reading]
                    OwnDeck(
                        id = deck.id, title = deck.title, isKanji = true, size = deck.items.size,
                        new = if (deck.id in locked.letterDeckIds) 0 else progress?.dailyNew?.size ?: 0,
                        due = progress?.dailyDue?.size ?: 0
                    )
                }
            val words = vocabSrsManager.getDecks().decks
                .filter { it.id !in courseVocabIds }
                .map { deck ->
                    val progress = deck.progressMap[VocabPracticeType.Flashcard]
                    OwnDeck(
                        id = deck.id, title = deck.title, isKanji = false, size = deck.items.size,
                        new = if (deck.id in locked.vocabDeckIds) 0 else progress?.dailyNew?.size ?: 0,
                        due = progress?.dailyDue?.size ?: 0
                    )
                }
            value = letters + words
        }
    }

    LibraryList(wide) {
        fullLine {
            Row(
                modifier = Modifier
                    .then(if (wide) Modifier.widthIn(max = CourseContentMaxWidth) else Modifier)
                    .fillMaxWidth()
                    .padding(horizontal = EditorialMargin, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NewDeckButton("New kanji deck", Modifier.weight(1f)) {
                    navigation.navigate(MainDestination.DeckPicker(DeckPickerScreenConfiguration.Letters))
                }
                NewDeckButton("New word deck", Modifier.weight(1f)) {
                    navigation.navigate(MainDestination.DeckPicker(DeckPickerScreenConfiguration.Vocab))
                }
            }
        }

        val list = decks ?: return@LibraryList
        val kanjiDecks = list.filter { it.isKanji }
        val wordDecks = list.filterNot { it.isKanji }

        if (list.isEmpty()) {
            fullLine {
                EditorialNote(
                    "You have no decks of your own yet. Make one from a ready list (school grades, frequency, " +
                            "topics) or from your own choice of kanji and words."
                )
            }
        }
        if (kanjiDecks.isNotEmpty()) {
            fullLine { EditorialSection("Kanji decks", "字") }
            kanjiDecks.forEach { deck -> item(key = "l${deck.id}") { OwnDeckRow(deck, navigation) } }
        }
        if (wordDecks.isNotEmpty()) {
            fullLine { EditorialSection("Word decks", "語") }
            wordDecks.forEach { deck -> item(key = "v${deck.id}") { OwnDeckRow(deck, navigation) } }
        }
        if (list.isNotEmpty()) {
            fullLine {
                EditorialNote(
                    "To learn a deck, open it and tap Study today. While the course is running, " +
                            "your decks' new cards and reviews also join Today on the Study tab."
                )
            }
        }
        fullLine {
            Row(
                modifier = Modifier.padding(horizontal = EditorialMargin - 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(onClick = { navigation.navigate(MainDestination.ManageDecks(kanji = true)) }) {
                    Text("Sort and merge kanji decks")
                }
                TextButton(onClick = { navigation.navigate(MainDestination.ManageDecks(kanji = false)) }) {
                    Text("Word decks")
                }
            }
        }
    }
}

@Composable
private fun NewDeckButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = modifier) {
        Icon(Icons.Rounded.Add, null, Modifier.size(20.dp))
        Text(text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun OwnDeckRow(deck: OwnDeck, navigation: MainNavigationState) {
    EditorialRow(
        glyph = deckGlyph(deck.title),
        title = deck.title,
        detail = buildString {
            append("${deck.size} ${if (deck.isKanji) "kanji" else "words"}")
            if (deck.new > 0) append(" · ${deck.new} new")
            if (deck.due > 0) append(" · ${deck.due} to review")
        },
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

// endregion
