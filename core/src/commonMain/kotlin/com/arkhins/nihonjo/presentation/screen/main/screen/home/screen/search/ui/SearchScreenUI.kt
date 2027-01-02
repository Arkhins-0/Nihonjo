package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.ModalBottomSheetLayout
import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.rememberModalBottomSheetState
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.app_data.WordOfTheDay
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.japanese.Romaji
import com.arkhins.nihonjo.core.japanese.englishWordPattern
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeakText
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.core.speech.speakTextOfWord
import com.arkhins.nihonjo.presentation.common.CollapsibleContainer
import com.arkhins.nihonjo.presentation.common.CollapsibleContainerState
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.ColorBlock
import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.isNearListEnd
import com.arkhins.nihonjo.presentation.common.rememberCollapsibleContainerState
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.trackItemPosition
import com.arkhins.nihonjo.presentation.dialog.SaveWordDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.DictionaryHome
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.DictionaryWord
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.data.RadicalSearchState

/** The dark ink of the words on the white search field. */
private val FieldInk = Color(0xFF1E1A1C)

@Composable
fun SearchScreenUI(
    state: State<ScreenState>,
    radicalsState: State<RadicalSearchState>,
    home: State<DictionaryHome>,
    showHeader: Boolean,
    onSubmitInput: (String) -> Unit,
    onShowLevel: (String) -> Unit,
    onRememberSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onRadicalsSectionExpanded: () -> Unit,
    onRadicalsSelected: (Set<String>) -> Unit,
    onCharacterClick: (String) -> Unit,
    onWordClick: (JapaneseWord) -> Unit,
    onScrolledToEnd: () -> Unit,
    onWordFeedback: (JapaneseWord) -> Unit,
    drawState: State<SearchScreenContract.DrawSearchState> = rememberUpdatedState(SearchScreenContract.DrawSearchState()),
    onDrawStrokes: (List<Path>) -> Unit = {}
) {

    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(initialValue = ModalBottomSheetValue.Hidden)

    val inputState = rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    val selectedRadicalsState = rememberSaveable() {
        mutableStateOf(emptySet<String>())
    }

    // Draw to search: the pad under the field, and what is drawn on it.
    val isDrawOpen = rememberSaveable { mutableStateOf(false) }
    val drawnStrokes = remember { mutableStateOf(emptyList<Path>()) }
    val clearDrawing = {
        drawnStrokes.value = emptyList()
        onDrawStrokes(emptyList())
    }

    LaunchedEffect(Unit) {
        var first = true
        snapshotFlow { inputState.value.text }
            .distinctUntilChanged()
            .onEach { text ->
                // Coming back to the page with a level's list open keeps that list.
                val keepLevel = first && text.isBlank() && state.value.level != null
                first = false
                if (!keepLevel) onSubmitInput(text)
            }
            .launchIn(this)
        snapshotFlow { selectedRadicalsState.value }
            .onEach { onRadicalsSelected(it) }
            .launchIn(this)
    }

    val searchText = inputState.value.text
    val rememberCurrentSearch = { if (searchText.isNotBlank()) onRememberSearch(searchText.trim()) }

    ModalBottomSheetLayout(
        sheetState = sheetState,
        sheetContent = {
            Surface {
                RadicalSearch(
                    state = radicalsState,
                    selectedRadicals = selectedRadicalsState,
                    onCharacterClick = {
                        inputState.value = inputState.value.run {
                            TextFieldValue(
                                text = text + it,
                                selection = TextRange(text.length + 1)
                            )
                        }
                    }
                )
            }
        }
    ) {

        Column(
            modifier = Modifier.fillMaxSize()
        ) {

            val searchContainerState = rememberCollapsibleContainerState()

            CollapsibleContainer(searchContainerState) {
                Column(Modifier.fillMaxWidth()) {
                    if (showHeader) {
                        val counts = home.value
                        val jlptWords = counts.levels.sumOf { it.second }
                        EditorialHeader(
                            title = "Dictionary",
                            glyph = "辞",
                            eyebrow = if (counts.wordCount > 0) {
                                "${formatCount(counts.wordCount)} words · ${formatCount(jlptWords)} on JLPT lists"
                            } else null,
                            topPadding = 24.dp
                        )
                    }
                    SearchHero(
                        inputState = inputState,
                        onOpenRadicalSearch = {
                            coroutineScope.launch {
                                sheetState.show()
                                onRadicalsSectionExpanded()
                            }
                        },
                        onSearchAction = rememberCurrentSearch,
                        isDrawOpen = isDrawOpen.value,
                        onToggleDraw = {
                            if (isDrawOpen.value) clearDrawing()
                            isDrawOpen.value = !isDrawOpen.value
                        }
                    )
                    LatinHint(searchText)
                }
            }

            // Outside the part that folds away on scrolling, so the pad stays while the words are read.
            AnimatedVisibility(
                visible = isDrawOpen.value,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                DrawSearchPad(
                    strokes = drawnStrokes,
                    state = drawState,
                    onStrokesChanged = onDrawStrokes,
                    onCandidateClick = { character ->
                        // Like a kanji found by its radicals: it goes into the search.
                        inputState.value = inputState.value.run {
                            TextFieldValue(
                                text = text + character,
                                selection = TextRange(text.length + character.length)
                            )
                        }
                        clearDrawing()
                    },
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            ) {
                val isProgressVisible = remember { derivedStateOf { state.value.isLoading } }
                androidx.compose.animation.AnimatedVisibility(
                    visible = isProgressVisible.value,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxSize(),
                        trackColor = MaterialTheme.colorScheme.background
                    )
                }
            }

            val screenState = state.value
            if (searchText.isBlank() && screenState.level == null) {
                DictionaryHomeContent(
                    home = home.value,
                    searchContainerState = searchContainerState,
                    onOpenWord = onWordClick,
                    onRecentClick = { text ->
                        inputState.value = TextFieldValue(text = text, selection = TextRange(text.length))
                        onRememberSearch(text)
                    },
                    onClearRecent = onClearRecentSearches,
                    onShowLevel = onShowLevel
                )
            } else {
                ListContent(
                    screenState = screenState,
                    searchText = searchText,
                    searchContainerState = searchContainerState,
                    onCharacterClick = {
                        rememberCurrentSearch()
                        onCharacterClick(it)
                    },
                    onWordClick = {
                        rememberCurrentSearch()
                        onWordClick(it)
                    },
                    onScrolledToEnd = onScrolledToEnd,
                    onCloseLevel = { onSubmitInput("") }
                )
            }

        }

    }

}

// region Search field

/**
 * The search is the hero: a solid accent block with a big white field, and under it the other ways
 * to search as pills, 部 for radicals and 書 to draw a kanji. A clear button shows while typing.
 */
@Composable
private fun SearchHero(
    inputState: MutableState<TextFieldValue>,
    onOpenRadicalSearch: () -> Unit,
    onSearchAction: () -> Unit,
    isDrawOpen: Boolean,
    onToggleDraw: () -> Unit
) {

    var enteredText by inputState
    val isInputFocused = remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val isHintVisible = remember {
        derivedStateOf { !isInputFocused.value && enteredText.text.isEmpty() }
    }

    HeroBlock(
        color = accentBlockColor(),
        modifier = Modifier
            .padding(horizontal = EditorialMargin - 8.dp)
            .padding(top = 4.dp, bottom = 8.dp)
    ) {
        BlockEyebrow("Search")
        Row(
            modifier = Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .height(58.dp)
                .clip(CircleShape)
                .background(Color.White)
                .padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.Search, null, Modifier.size(24.dp), FieldInk.copy(alpha = 0.55f))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                BasicTextField(
                    value = enteredText,
                    onValueChange = { enteredText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isInputFocused.value = it.isFocused },
                    maxLines = 1,
                    singleLine = true,
                    cursorBrush = SolidColor(FieldInk),
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        color = FieldInk,
                        fontWeight = FontWeight.SemiBold
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        onSearchAction()
                        focusManager.clearFocus()
                    })
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = isHintVisible.value,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Text(
                        text = "English, romaji or 日本語",
                        style = MaterialTheme.typography.titleMedium,
                        color = FieldInk.copy(alpha = 0.45f),
                        maxLines = 1
                    )
                }
            }

            if (enteredText.text.isNotEmpty()) {
                IconButton(
                    onClick = { enteredText = TextFieldValue() },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Default.Close, "Clear", tint = FieldInk.copy(alpha = 0.6f))
                }
            }
        }

        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchToolPill(glyph = "部", label = "Radicals", selected = false, onClick = onOpenRadicalSearch)
            // Draw to search: opens the pad to write a kanji with a finger; solid white while it is open.
            SearchToolPill(
                glyph = "書",
                label = "Draw",
                selected = isDrawOpen,
                onClick = {
                    // The keyboard would cover the pad.
                    if (!isDrawOpen) focusManager.clearFocus()
                    onToggleDraw()
                }
            )
        }
    }

}

/** A way to search other than typing: a kanji and its name in a pill on the accent block. */
@Composable
private fun SearchToolPill(glyph: String, label: String, selected: Boolean, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    val content = if (selected) FieldInk else Color.White
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.22f))
            .clickable {
                haptic(Haptic.Tick)
                onClick()
            }
            .height(42.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = glyph,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = content
        )
        Text(text = label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = content)
    }
}

/** Under the field while typing Latin letters: what is being searched. */
@Composable
private fun LatinHint(text: String) {
    val isLatin = Romaji.isLatin(text)
    val kana = remember(text) { if (isLatin) Romaji.toHiragana(text) else null }
    // A long vowel reads as a loanword, so its katakana is shown too: こおひい / コーヒー.
    val loanword = remember(kana) { kana?.let { Romaji.toKatakana(it) }?.takeIf { 'ー' in it } }
    AnimatedVisibility(
        visible = isLatin,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        val japaneseFont = MaterialTheme.japaneseFontFamily
        val hint = buildAnnotatedString {
            if (kana != null) {
                append("Searching meanings in English, and the reading ")
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontFamily = japaneseFont))
                append(kana)
                if (loanword != null) append(" / $loanword")
                pop()
                append(".")
            } else {
                append("Searching meanings in English. Try romaji too: ")
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append("taberu")
                pop()
                append(".")
            }
        }
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = EditorialMargin - 8.dp, end = EditorialMargin - 8.dp, bottom = 6.dp)
                .plainCard(RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

// endregion

// region Before typing

/** Word of the day, recent searches and the JLPT lists: the dictionary is never blank. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DictionaryHomeContent(
    home: DictionaryHome,
    searchContainerState: CollapsibleContainerState,
    onOpenWord: (JapaneseWord) -> Unit,
    onRecentClick: (String) -> Unit,
    onClearRecent: () -> Unit,
    onShowLevel: (String) -> Unit
) {
    val haptic = rememberHaptic()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(searchContainerState.nestedScrollConnection)
    ) {

        home.wordOfTheDay?.let { wordOfTheDay ->
            item(key = "word_of_the_day") {
                WordOfTheDayCard(
                    wordOfTheDay = wordOfTheDay,
                    onClick = {
                        haptic(Haptic.Tick)
                        onOpenWord(wordOfTheDay.word)
                    }
                )
            }
        }

        if (home.recentSearches.isNotEmpty()) {
            item(key = "recent_title") {
                EditorialSection(english = "Recent", japanese = "近") {
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                haptic(Haptic.Tick)
                                onClearRecent()
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            item(key = "recent") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    home.recentSearches.forEach { search ->
                        RecentChip(search) {
                            haptic(Haptic.Tick)
                            onRecentClick(search)
                        }
                    }
                }
            }
        }

        if (home.levels.isNotEmpty()) {
            item(key = "levels_title") {
                EditorialSection(english = "JLPT word lists", japanese = "級")
            }
            item(key = "levels") {
                // Each level as a block in its colour with its word count big; two to a row.
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    home.levels.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { (label, count) ->
                                ColorBlock(
                                    glyph = label,
                                    title = "words",
                                    detail = null,
                                    color = levelTint(label).block,
                                    figure = formatCount(count),
                                    minHeight = 128.dp,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onShowLevel(label.lowercase())
                                    }
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** A solid blue block with the day's word big, its reading and meaning, and a button to hear it. */
@Composable
private fun WordOfTheDayCard(wordOfTheDay: WordOfTheDay, onClick: () -> Unit) {
    val word = wordOfTheDay.word
    val kanji = word.reading.kanjiReading
    val kana = word.reading.kanaReading
    val speakText = remember(word) { speakTextOfWord(kana, kanji) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp)
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(StudyTint.Words.block)
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(start = 20.dp, end = 72.dp, top = 18.dp, bottom = 18.dp)) {
            BlockEyebrow("Word of the day · ${wordOfTheDay.level}")
            Text(
                text = kanji ?: kana,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontSize = 44.sp,
                lineHeight = 52.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (kanji != null) {
                Text(
                    text = kana,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontSize = 15.sp,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
            Text(
                text = wordOfTheDay.meaning,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        WordOfTheDayPlayButton(speakText, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp))
    }
}

/** A white round play button on the blue card; hidden when the device has no Japanese voice. */
@Composable
private fun WordOfTheDayPlayButton(text: SpeakText, modifier: Modifier) {
    val speech = koinInject<JapaneseSpeech>()
    val haptic = rememberHaptic()
    val availability by speech.availability.collectAsState()
    if (availability != SpeechAvailability.Ready || text.isBlank) return

    val speaking by speech.speaking.collectAsState()
    val isSpeaking = speaking == text

    // Leaving the page ends what this button started.
    DisposableEffect(text) {
        onDispose { if (speech.speaking.value == text) speech.stop() }
    }

    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.22f))
            .clickable {
                haptic(Haptic.Tick)
                speech.toggle(text)
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.PlayArrow,
            contentDescription = if (isSpeaking) "Stop" else "Listen",
            tint = Color.White
        )
    }
}

@Composable
private fun RecentChip(text: String, onClick: () -> Unit) {
    val isJapanese = text.any { it.code > 0x2E7F }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Bold,
        fontFamily = if (isJapanese) MaterialTheme.japaneseFontFamily else null,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(plainCardColor())
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    )
}

// endregion

// region Results

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListContent(
    screenState: ScreenState,
    searchText: String,
    searchContainerState: CollapsibleContainerState,
    onCharacterClick: (String) -> Unit,
    onWordClick: (JapaneseWord) -> Unit,
    onScrolledToEnd: () -> Unit,
    onCloseLevel: () -> Unit
) {

    val listState = rememberLazyListState()
    val haptic = rememberHaptic()

    val canLoadMoreWords = remember(screenState) {
        derivedStateOf { screenState.words.value.canLoadMore }
    }

    if (canLoadMoreWords.value) {
        LaunchedEffect(Unit) {
            snapshotFlow { listState.layoutInfo }
                .map { it.isNearListEnd(SearchScreenContract.LoadMoreWordsFromEndThreshold) }
                .filter { it }
                .collect { onScrolledToEnd() }
        }
    }

    // A new list starts at its top.
    LaunchedEffect(screenState.query, screenState.level) {
        if (listState.firstVisibleItemIndex > 0) listState.scrollToItem(0)
    }

    val shouldShowScrollUpButton = remember {
        derivedStateOf { listState.firstVisibleItemIndex > 10 }
    }

    var wordToAddToVocabDeck by remember { mutableStateOf<JapaneseWord?>(null) }
    wordToAddToVocabDeck?.let {
        SaveWordDialog(
            word = it,
            onDismissRequest = { wordToAddToVocabDeck = null }
        )
    }

    Box {

        val contentBottomPadding = remember { mutableStateOf(0.dp) }
        val currentWordsState = screenState.words.value
        val level = screenState.level

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(searchContainerState.nestedScrollConnection)
        ) {

            if (screenState.characters.isNotEmpty()) {
                item {
                    EditorialSection(english = "Kanji", japanese = "字")
                }
                item {
                    Box(
                        Modifier.fillMaxWidth()
                            .padding(horizontal = EditorialMargin - 8.dp)
                            .plainCard()
                    ) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(screenState.characters) {
                                CharacterTile(it) {
                                    haptic(Haptic.Tick)
                                    onCharacterClick(it)
                                }
                            }
                        }
                    }
                }
            }

            val isSearchDone = !screenState.isLoading && screenState.query == searchText
            // No count until the search has finished, so it never flashes "· 0" first.
            val wordCount = if (isSearchDone) " · ${formatCount(currentWordsState.totalCount)}" else ""
            stickyHeader {
                Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
                    if (level != null) {
                        EditorialSection(
                            english = "$level words$wordCount",
                            japanese = "級"
                        ) {
                            Text(
                                text = "Back",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        haptic(Haptic.Tick)
                                        onCloseLevel()
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        EditorialSection(
                            english = "Words$wordCount",
                            japanese = "語"
                        )
                    }
                }
            }

            if (currentWordsState.items.isEmpty() && level == null && isSearchDone && searchText.isNotBlank()) {
                item {
                    NoResults(searchText.trim())
                }
            }

            itemsIndexed(currentWordsState.items) { index, item ->
                DictionaryWordRow(
                    item = item,
                    // The loaded words read as one grouped list: round outer corners, tight inner ones.
                    shape = groupShape(
                        first = index == 0,
                        last = index == currentWordsState.items.lastIndex && !currentWordsState.canLoadMore
                    ),
                    meaning = screenState.meaning,
                    onClick = {
                        haptic(Haptic.Tick)
                        onWordClick(item.word)
                    },
                    onAddToDeck = { wordToAddToVocabDeck = item.word }
                )
            }

            item { Spacer(modifier = Modifier.height(contentBottomPadding.value + 16.dp)) }

        }

        AnimatedVisibility(
            visible = shouldShowScrollUpButton.value,
            enter = scaleIn(),
            exit = scaleOut(),
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(bottom = 16.dp, end = 16.dp)
                .trackItemPosition { contentBottomPadding.value = it.heightFromScreenBottom }
        ) {
            val coroutineScope = rememberCoroutineScope()
            FloatingActionButton(
                onClick = {
                    coroutineScope.launch { listState.scrollToItem(0) }
                    coroutineScope.launch { searchContainerState.expand() }
                },
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.onBackground,
                contentColor = MaterialTheme.colorScheme.background
            ) {
                Icon(Icons.Default.KeyboardArrowUp, null)
            }
        }

    }

}

/** A kanji from the search as a big red tile; tapping it opens the kanji. */
@Composable
private fun CharacterTile(character: String, onClick: () -> Unit) {
    GlyphTile(
        glyph = character,
        color = StudyTint.Kanji.block,
        size = 64.dp,
        fontSize = 32.sp,
        modifier = Modifier.clickable(onClick = onClick)
    )
}

/** Nothing matched: a plain card with a quiet kanji, what was searched and what to try. */
@Composable
private fun NoResults(query: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp)
            .plainCard()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        GlyphTile("無", StudyTint.Neutral.block, 60.dp)
        Text(
            text = "No words found for “$query”.",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(
            text = "Try another spelling, or search by radicals.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** The corners of a row in a grouped list: round at the outer ends, tight between rows. */
private fun groupShape(first: Boolean, last: Boolean): Shape {
    val big = 26.dp
    val small = 6.dp
    return RoundedCornerShape(
        topStart = if (first) big else small,
        topEnd = if (first) big else small,
        bottomStart = if (last) big else small,
        bottomEnd = if (last) big else small
    )
}

/**
 * One result as a row of the words list: the reading small above the word, the meaning under it
 * with the searched English marked, the JLPT level as its figure, and a button to save it to a deck.
 */
@Composable
private fun DictionaryWordRow(
    item: DictionaryWord,
    shape: Shape,
    meaning: String?,
    onClick: () -> Unit,
    onAddToDeck: () -> Unit
) {
    val word = item.word
    val kanji = word.reading.kanjiReading
    val kana = word.reading.kanaReading
    val mark = StudyTint.Grammar.soft
    val glossary = remember(word) { word.combinedGlossary() }
    val meaningText = remember(glossary, meaning, mark) { markMeaning(glossary, meaning, mark) }
    // A word's level in its JLPT colour; words outside the JLPT lists in blue.
    val tint = item.level?.let { levelTint(it) } ?: StudyTint.Words

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 1.dp)
            .clip(shape)
            .background(plainCardColor())
            .clickable(onClick = onClick)
            .padding(start = 18.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f)) {
            if (kanji != null) {
                Text(
                    text = kana,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tint.color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = kanji ?: kana,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontSize = 26.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = meaningText,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        item.level?.let {
            Text(
                text = it,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = levelTint(it).color,
                maxLines = 1
            )
        }
        IconButton(onClick = onAddToDeck) {
            Icon(
                Icons.Default.AddCircleOutline,
                "Add to a deck",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// endregion

/** The meaning with each whole-word match of the searched English marked. */
private fun markMeaning(text: String, meaning: String?, mark: Color): AnnotatedString {
    if (meaning.isNullOrBlank()) return AnnotatedString(text)
    val pattern = runCatching { englishWordPattern(meaning) }.getOrNull() ?: return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        pattern.findAll(text).forEach { match ->
            addStyle(SpanStyle(background = mark), match.range.first, match.range.last + 1)
        }
    }
}

/** 1800 → "1,800". */
private fun formatCount(count: Int): String =
    count.toString().reversed().chunked(3).joinToString(",").reversed()
