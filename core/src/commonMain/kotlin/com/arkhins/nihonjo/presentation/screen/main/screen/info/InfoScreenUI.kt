package com.arkhins.nihonjo.presentation.screen.main.screen.info

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.Shape
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.app_data.Sentence
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.speech.speakTextOfWord
import com.arkhins.nihonjo.core.speech.toSpeakText
import com.arkhins.nihonjo.core.srs.MemoryState
import com.arkhins.nihonjo.info_no_data_copy
import com.arkhins.nihonjo.info_no_data_jisho
import com.arkhins.nihonjo.info_no_data_letter
import com.arkhins.nihonjo.info_no_data_vocab
import com.arkhins.nihonjo.presentation.common.ExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.FuriganaWordHeadline
import com.arkhins.nihonjo.presentation.common.PaginateableState
import com.arkhins.nihonjo.presentation.common.editorial.EditorialBackBar
import com.arkhins.nihonjo.presentation.common.editorial.EditorialCollapsibleSection
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.rememberExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.theme.Dimens
import com.arkhins.nihonjo.presentation.common.theme.neutralButtonColors
import com.arkhins.nihonjo.presentation.common.trackOverlay
import com.arkhins.nihonjo.presentation.common.ui.ClickableFuriganaText
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.info.ui.InfoMemorySection
import com.arkhins.nihonjo.presentation.screen.main.screen.info.ui.LetterInfoUI
import com.arkhins.nihonjo.presentation.screen.main.screen.info.ui.TintedPlayButton
import com.arkhins.nihonjo.presentation.screen.main.screen.info.ui.VocabInfoUI


@Composable
fun InfoScreenUI(
    state: State<ScreenState>,
    memory: State<MemoryState?>,
    onSetKnown: (Boolean) -> Unit,
    onUpButtonClick: () -> Unit,
    onLetterClick: (String) -> Unit,
    onWordClick: (JapaneseWord) -> Unit
) {

    val memorySection: @Composable () -> Unit = {
        memory.value?.let { InfoMemorySection(memory = it, onSetKnown = onSetKnown) }
    }

    ScreenLayout(
        state = state,
        onBack = onUpButtonClick,
        letter = { data, listState, listSpacerState ->
            LetterInfoUI(
                letterData = data,
                listState = listState,
                listSpacerState = listSpacerState,
                memory = memorySection,
                onBack = onUpButtonClick,
                onFuriganaClick = onLetterClick,
                onWordClick = onWordClick
            )
        },
        vocab = { data, listState, listSpacerState ->
            VocabInfoUI(
                vocabData = data,
                listState = listState,
                listSpacerState = listSpacerState,
                memory = memorySection,
                onBack = onUpButtonClick,
                onLetterClick = onLetterClick
            )
        },
        noData = {

            val searchTerm: String
            val message: String

            when (it) {
                is InfoScreenData.Letter -> {
                    searchTerm = it.letter
                    message = stringResource(Res.string.info_no_data_letter, it.letter)
                }

                is InfoScreenData.Vocab -> {
                    searchTerm = it.kanjiReading ?: it.kanaReading ?: it.id!!.toString()
                    message = stringResource(Res.string.info_no_data_vocab, searchTerm)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .wrapContentWidth()
                    .width(Dimens.ScreenWidth)
                    .padding(Dimens.ContentPadding)
            ) {

                Text(
                    text = message,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                val clipboardManager = LocalClipboardManager.current
                Button(
                    onClick = { clipboardManager.setText(AnnotatedString(searchTerm)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.neutralButtonColors()
                ) {
                    Text(text = stringResource(Res.string.info_no_data_copy))
                }

                val uriHandler = LocalUriHandler.current
                Button(
                    onClick = {
                        uriHandler.openUri(InfoScreenContract.getJishoSearchUrl(searchTerm))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.neutralButtonColors()
                ) {
                    Text(text = stringResource(Res.string.info_no_data_jisho))
                }
            }

        }
    )

}


/**
 * The page frame. A loaded page carries its back arrow in its coloured hero;
 * loading and "not found" get a plain back bar instead.
 */
@Composable
private fun ScreenLayout(
    state: State<ScreenState>,
    onBack: () -> Unit,
    letter: @Composable (LetterInfoData, LazyListState, ExtraListSpacerState) -> Unit,
    vocab: @Composable (VocabInfoData, LazyListState, ExtraListSpacerState) -> Unit,
    noData: @Composable (InfoScreenData) -> Unit
) {

    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val listState = rememberLazyListState()

    val extraListSpacerState = rememberExtraListSpacerState()

    val shouldShowScrollButton = remember {
        derivedStateOf { listState.firstVisibleItemIndex != 0 }
    }

    Scaffold(
        floatingActionButton = {
            AnimatedVisibility(
                visible = shouldShowScrollButton.value,
                enter = scaleIn(),
                exit = scaleOut(),
                modifier = Modifier.trackOverlay(extraListSpacerState)
            ) {
                FloatingActionButton(
                    onClick = { coroutineScope.launch { listState.scrollToItem(0) } },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = null)
                }
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) {

        AnimatedContent(
            targetState = state.value,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier
                .fillMaxSize()
                .padding(it)
        ) { screenState ->

            when (screenState) {

                ScreenState.Loading -> {
                    Column(Modifier.fillMaxSize()) {
                        EditorialBackBar(onBack)
                        LoadingState()
                    }
                }

                is ScreenState.NoData -> {
                    Column(Modifier.fillMaxSize()) {
                        EditorialBackBar(onBack)
                        noData(screenState.data)
                    }
                }

                is ScreenState.Loaded.Letter -> {
                    letter(screenState.data, listState, extraListSpacerState)
                }

                is ScreenState.Loaded.Vocab -> {
                    vocab(screenState.data, listState, extraListSpacerState)
                }
            }

        }

    }


}

@Composable
private fun LoadingState() {
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        CircularProgressIndicator()
    }
}

/**
 * A section that opens and closes, for lists that can run long. Its label is the
 * page's section label: a small kanji in rose and the English in quiet capitals.
 */
@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.infoScreenExpandableSection(
    headerText: String,
    headerCount: Int,
    expanded: MutableState<Boolean>,
    japanese: String = sectionGlyph(headerText),
    expandedContent: LazyListScope.() -> Unit
) {

    stickyHeader {
        EditorialCollapsibleSection(
            english = headerText,
            japanese = japanese,
            count = headerCount,
            expanded = expanded.value,
            onToggle = { expanded.value = !expanded.value }
        )
    }

    if (expanded.value) {
        expandedContent()
    }

}

private fun <T> LazyListScope.paginateableContent(
    paginateable: PaginateableState<T>,
    item: @Composable (Int, T, Shape) -> Unit
) {
    // The loaded rows read as one grouped list: the first and the last have round outer corners.
    itemsIndexed(paginateable.list) { index, listItem ->
        item(index, listItem, groupShape(first = index == 0, last = index == paginateable.list.lastIndex && !paginateable.canLoadMore))
    }

    if (paginateable.canLoadMore) {
        item {
            CircularProgressIndicator(
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 16.dp)
                    .wrapContentSize()
            )
        }
    }
}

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

/** The kanji set beside each section's English name. */
private fun sectionGlyph(headerText: String): String = when (headerText) {
    "Made of" -> "部"
    "Words with it" -> "語"
    "Sentences" -> "文"
    "Meanings" -> "意"
    "Its kanji" -> "字"
    else -> "項"
}

fun LazyListScope.infoScreenExpandableVocabSection(
    expanded: MutableState<Boolean>,
    paginateable: PaginateableState<JapaneseWord>,
    onWordClick: (JapaneseWord) -> Unit,
    addWordToVocabDeckClick: (JapaneseWord) -> Unit,
    onFuriganaClick: (String) -> Unit
) {

    infoScreenExpandableSection(
        headerText = "Words with it",
        headerCount = paginateable.total,
        expanded = expanded,
        expandedContent = {
            paginateableContent(
                paginateable = paginateable,
                item = { _, word, shape ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = EditorialMargin - 8.dp, vertical = 1.dp)
                            .clip(shape)
                            .background(plainCardColor())
                            .clickable { onWordClick(word) }
                            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(Modifier.weight(1f)) {
                            SelectionContainer {
                                FuriganaWordHeadline(
                                    reading = word.reading,
                                    glossary = word.combinedGlossary(),
                                    onFuriganaClick = onFuriganaClick
                                )
                            }
                        }
                        TintedPlayButton(
                            remember(word) { speakTextOfWord(word.reading.kanaReading, word.reading.kanjiReading) },
                            StudyTint.Words.block
                        )
                        IconButton(onClick = { addWordToVocabDeckClick(word) }) {
                            Icon(Icons.Default.AddCircleOutline, "Add to a deck", tint = StudyTint.Words.color)
                        }
                    }
                }
            )
        }
    )

}

/** Example sentences as rows of one green-marked list, each with its own play button. */
fun LazyListScope.infoScreenExpandableSentenceSection(
    expanded: MutableState<Boolean>,
    paginateable: PaginateableState<Sentence>,
    onFuriganaClick: (String) -> Unit
) {

    infoScreenExpandableSection(
        headerText = "Sentences",
        headerCount = paginateable.total,
        expanded = expanded,
        expandedContent = {
            paginateableContent(
                paginateable = paginateable,
                item = { _, sentence, shape -> SentenceCard(sentence, shape, onFuriganaClick) }
            )
        }
    )

}

@Composable
private fun SentenceCard(sentence: Sentence, shape: Shape, onFuriganaClick: (String) -> Unit) {
    val tint = StudyTint.Sentences
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 1.dp)
            .clip(shape)
            .background(plainCardColor())
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ClickableFuriganaText(
                furiganaString = sentence.furigana,
                onClick = onFuriganaClick
            )
            SelectionContainer {
                Text(
                    text = sentence.translation,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        TintedPlayButton(remember(sentence) { sentence.furigana.toSpeakText() }, tint.block)
    }
}

@Composable
fun InfoScreenPaddedListIndex(i: Int) {
    Text(
        text = (i + 1).toString(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.width(22.dp)
    )
}

/** A numbered row on the info pages: the number quiet on the margin, the content beside it. */
@Composable
fun InfoScreenRow(
    index: Int,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.padding(top = 14.dp)) { InfoScreenPaddedListIndex(index) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
        trailing()
    }
}
