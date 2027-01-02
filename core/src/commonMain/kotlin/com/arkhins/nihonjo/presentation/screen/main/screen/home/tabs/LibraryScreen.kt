package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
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
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.ColorBlock
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.EditorialTabs
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.ProgressRing
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.ui.WideColumnGap
import com.arkhins.nihonjo.presentation.common.ui.WideLayout
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseContentMaxWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.data.DeckPickerScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.DeckRow
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.deckGlyph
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
    val openDictionary = { section = LibrarySection.Dictionary }

    // Header, tabs and content share one frame, so on a wide window they line up
    // instead of a left-hand header over a centred strip.
    WideLayout { wide ->
        Column(Modifier.fillMaxSize()) {
            EditorialHeader(title = "Library", glyph = "書庫", eyebrow = "Course, your decks, dictionary")
            EditorialTabs(
                options = LibrarySection.entries,
                selected = section,
                label = { it.label },
                onSelect = { section = it }
            )
            Box(Modifier.fillMaxWidth().weight(1f)) {
                stateHolder.SaveableStateProvider(section.name) {
                    when (section) {
                        LibrarySection.Course -> CourseSection(mainNavigationState, wide, openDictionary)
                        LibrarySection.MyDecks -> MyDecksSection(mainNavigationState, wide, openDictionary)
                        LibrarySection.Dictionary -> SearchScreen(mainNavigationState = mainNavigationState)
                    }
                }
            }
        }
    }
}

/** One column on a phone; on a wide window the blocks sit in a column of the usual reading width. */
@Composable
private fun LibraryList(content: LazyGridScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            modifier = Modifier.fillMaxHeight().widthIn(max = CourseContentMaxWidth),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            content = content
        )
    }
}

/** An item that runs across the list: blocks, section titles, notes. */
private fun LazyGridScope.fullLine(key: Any? = null, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

/** The hero of the Library's first two tabs: look something up. */
@Composable
private fun LookUpHero(onOpen: () -> Unit) {
    HeroBlock(
        color = accentBlockColor(),
        art = "辞",
        modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp),
        onClick = onOpen
    ) {
        BlockEyebrow("Dictionary")
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Look up a word or kanji",
            fontSize = 28.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "Search in English, romaji or Japanese",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.88f),
            modifier = Modifier.padding(top = 4.dp)
        )
        Spacer(Modifier.height(18.dp))
        HeroPill("Open dictionary")
    }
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

/**
 * The course: a hero to look something up, a pick of level, where that level stands as a ring,
 * and its four kinds of material as colour blocks, each with how many you have started as its figure.
 */
@Composable
private fun CourseSection(navigation: MainNavigationState, wide: Boolean, onOpenDictionary: () -> Unit) {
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

    // The level shown: the one picked, else the one being learned, else the first.
    var pickedLevel by rememberSaveable { mutableStateOf<Int?>(null) }

    LibraryList {
        val list = blocks ?: return@LibraryList
        val shown = list.firstOrNull { it.level.number == pickedLevel }
            ?: list.firstOrNull { it.isCurrent }
            ?: list.firstOrNull()

        fullLine(key = "look-up") { LookUpHero(onOpenDictionary) }

        if (list.none { it.letterDeckId != null }) {
            fullLine {
                EditorialNote(
                    "Start the course on the Study tab to get kanji and word decks for each level. " +
                            "Grammar and reading can be read any time."
                )
            }
        }

        fullLine(key = "levels-title") { EditorialSection("Course material", "教材") }
        fullLine(key = "levels") {
            LevelPicker(
                levels = list,
                selected = shown?.level?.number,
                onPick = { pickedLevel = it }
            )
        }
        if (shown != null) {
            fullLine(key = "level-status-${shown.level.number}") { LevelStatus(shown) }
            fullLine(key = "level-blocks-${shown.level.number}") { LevelBlocks(shown, navigation) }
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

/** The levels as pills, the shown one solid in its own colour; every level can be opened. */
@Composable
private fun LevelPicker(levels: List<CourseLevelBlock>, selected: Int?, onPick: (Int) -> Unit) {
    val haptic = rememberHaptic()
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(horizontal = EditorialMargin - 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        levels.forEach { block ->
            val isSelected = block.level.number == selected
            val tint = levelTint(block.level.label)
            Text(
                text = block.level.label,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier
                    .alpha(if (isSelected || block.state != TileState.Locked) 1f else 0.65f)
                    .clip(CircleShape)
                    .background(if (isSelected) tint.block else plainCardColor())
                    .clickable { haptic(Haptic.Tick); onPick(block.level.number) }
                    .padding(horizontal = 22.dp, vertical = 11.dp)
            )
        }
    }
}

/** Where a level stands: its ring with the share started, its name and the status line. */
@Composable
private fun LevelStatus(block: CourseLevelBlock) {
    val level = block.level
    val tint = levelTint(level.label)
    val percent = (block.fraction * 100).roundToInt()
    val status = when (block.state) {
        TileState.Locked -> if (block.isGoal) {
            val before = JlptLevel.entries.firstOrNull { it.number == level.number + 1 }
            if (before != null) "Your goal · opens after ${before.label}" else "Your goal"
        } else "Later"

        TileState.Done -> "Finished"
        TileState.Open -> when {
            block.isCurrent -> "Learning now"
            percent > 0 -> "Started"
            else -> "Open to read"
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp)
            .padding(top = 10.dp)
            .plainCard(RoundedCornerShape(28.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ProgressRing(
            fraction = block.fraction,
            color = tint.block,
            track = MaterialTheme.colorScheme.surfaceContainerHighest,
            size = 72.dp
        ) {
            Text(
                text = "$percent%",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = "JLPT ${level.label}",
                fontSize = 24.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = status,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = tint.color
            )
        }
    }
}

/** A level's four kinds of material, two to a row: kanji red, words blue, grammar amber, reading green. */
@Composable
private fun LevelBlocks(block: CourseLevelBlock, navigation: MainNavigationState) {
    val level = block.level
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp).padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MaterialBlock(
                glyph = "字", title = "Kanji", tint = StudyTint.Kanji,
                counts = block.kanji, noDeck = block.letterDeckId == null,
                onClick = block.letterDeckId?.let { deckId ->
                    {
                        navigation.navigate(
                            MainDestination.DeckDetails(DeckDetailsScreenConfiguration.LetterDeck(deckId))
                        )
                    }
                },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            MaterialBlock(
                glyph = "語", title = "Words", tint = StudyTint.Words,
                counts = block.words, noDeck = block.vocabDeckId == null,
                onClick = block.vocabDeckId?.let { deckId ->
                    {
                        navigation.navigate(
                            MainDestination.DeckDetails(DeckDetailsScreenConfiguration.VocabDeck(deckId))
                        )
                    }
                },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MaterialBlock(
                glyph = "法", title = "Grammar", tint = StudyTint.Grammar,
                counts = block.grammar, noDeck = false,
                onClick = { navigation.navigate(MainDestination.GrammarList(level.number)) },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            MaterialBlock(
                glyph = "読", title = "Reading", tint = StudyTint.Sentences,
                counts = block.reading, noDeck = false,
                onClick = { navigation.navigate(MainDestination.ReadingList(level.number)) },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }
}

/** One kind of material as a colour block: how many are started as the figure, "of" how many under the name. */
@Composable
private fun MaterialBlock(
    glyph: String,
    title: String,
    tint: StudyTint,
    counts: Pair<Int, Int>?,
    noDeck: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    ColorBlock(
        glyph = glyph,
        title = title,
        detail = when {
            counts != null -> "of ${counts.second}"
            noDeck -> "Comes with the course"
            else -> "—"
        },
        color = tint.block,
        modifier = modifier,
        figure = counts?.first?.toString(),
        onClick = onClick
    )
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

/**
 * Decks you make yourself. Course decks live under Course, so nothing shows twice. A hero holds the
 * totals and the new deck action; the decks follow in one grouped list per kind, then every deck's
 * lists, then the dictionary.
 */
@Composable
private fun MyDecksSection(navigation: MainNavigationState, wide: Boolean, onOpenDictionary: () -> Unit) {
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

    LibraryList {
        val list = decks ?: return@LibraryList
        val kanjiDecks = list.filter { it.isKanji }
        val wordDecks = list.filterNot { it.isKanji }

        // The hero: what your own decks hold today, and the way to make another.
        fullLine(key = "summary") {
            HeroBlock(
                color = accentBlockColor(),
                art = "帳",
                modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp),
                onClick = { choosingNewDeck = !choosingNewDeck }
            ) {
                BlockEyebrow("My decks")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    val white = Color.White
                    val soft = Color.White.copy(alpha = 0.82f)
                    Figure(list.size.toString(), "decks", color = white, labelColor = soft, size = 38.sp)
                    Figure(list.sumOf { it.due }.toString(), "to review", color = white, labelColor = soft, size = 38.sp)
                    Figure(list.sumOf { it.new }.toString(), "new", color = white, labelColor = soft, size = 38.sp)
                }
                Spacer(Modifier.height(18.dp))
                HeroPill(if (choosingNewDeck) "Close" else "New deck")
            }
        }

        // The choice of a kanji or a word deck, two blocks that open under the hero.
        fullLine(key = "new-deck") {
            AnimatedVisibility(visible = choosingNewDeck, enter = expandVertically(), exit = shrinkVertically()) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                        .padding(horizontal = EditorialMargin - 8.dp).padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ColorBlock(
                        glyph = "字", title = "Kanji deck", detail = "From a ready list, or kanji you pick",
                        color = StudyTint.Kanji.block, minHeight = 132.dp,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = {
                            choosingNewDeck = false
                            navigation.navigate(MainDestination.DeckPicker(DeckPickerScreenConfiguration.Letters))
                        }
                    )
                    ColorBlock(
                        glyph = "語", title = "Word deck", detail = "From a ready list, or words you pick",
                        color = StudyTint.Words.block, minHeight = 132.dp,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = {
                            choosingNewDeck = false
                            navigation.navigate(MainDestination.DeckPicker(DeckPickerScreenConfiguration.Vocab))
                        }
                    )
                }
            }
        }

        if (kanjiDecks.isNotEmpty()) {
            fullLine { EditorialSection("Kanji decks", "字") }
            fullLine(key = "kanji-decks") {
                ListGroup { kanjiDecks.forEach { deck -> OwnDeckRow(deck, navigation) } }
            }
        }
        if (wordDecks.isNotEmpty()) {
            fullLine { EditorialSection("Word decks", "語") }
            fullLine(key = "word-decks") {
                ListGroup { wordDecks.forEach { deck -> OwnDeckRow(deck, navigation) } }
            }
        }

        // Every kanji or word deck, the course's included, where they can be sorted and merged.
        fullLine(key = "all-decks") {
            Column {
                EditorialSection("All decks", "全")
                ListGroup {
                    ListRow(
                        glyph = "字",
                        title = "Kanji decks",
                        detail = "Every kanji deck: sort, merge, add",
                        color = StudyTint.Kanji.block,
                        onClick = { navigation.navigate(MainDestination.ManageDecks(kanji = true)) }
                    )
                    ListRow(
                        glyph = "語",
                        title = "Word decks",
                        detail = "Every word deck: sort, merge, add",
                        color = StudyTint.Words.block,
                        onClick = { navigation.navigate(MainDestination.ManageDecks(kanji = false)) }
                    )
                }
            }
        }

        // The tool: the dictionary, where words are found and saved to a deck.
        fullLine(key = "tools") {
            Column {
                EditorialSection("Look up", "辞")
                ListGroup {
                    ListRow(
                        glyph = "辞",
                        title = "Dictionary",
                        detail = "Find a word or kanji and save it to a deck",
                        color = StudyTint.Skill.block,
                        onClick = onOpenDictionary
                    )
                }
            }
        }
    }
}

@Composable
private fun OwnDeckRow(deck: OwnDeck, navigation: MainNavigationState) {
    val tint = deckTint(deck.title, if (deck.isKanji) StudyTint.Kanji else StudyTint.Words)
    DeckRow(
        title = deck.title,
        detail = "${deck.size} ${if (deck.isKanji) "kanji" else "words"} · ${lastStudiedSince(deck.lastReview)}",
        glyph = deckGlyph(deck.title),
        tint = tint,
        fraction = deck.fraction,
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

// endregion
