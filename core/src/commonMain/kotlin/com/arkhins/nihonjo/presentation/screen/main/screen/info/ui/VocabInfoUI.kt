package com.arkhins.nihonjo.presentation.screen.main.screen.info.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.ktor.http.URLProtocol
import io.ktor.http.appendPathSegments
import io.ktor.http.buildUrl
import org.jetbrains.compose.resources.painterResource
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.baseline_open_in_new_24
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.app_data.data.VocabReading
import com.arkhins.nihonjo.core.app_data.data.formattedKanaReading
import com.arkhins.nihonjo.core.speech.speakTextOfWord
import com.arkhins.nihonjo.presentation.common.AppListItem
import com.arkhins.nihonjo.presentation.common.ExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.ExtraSpacer
import com.arkhins.nihonjo.presentation.common.PaginationLoadLaunchedEffect
import com.arkhins.nihonjo.presentation.common.PlayPill
import com.arkhins.nihonjo.presentation.common.collectAsState
import com.arkhins.nihonjo.presentation.common.theme.neutralTextButtonColors
import com.arkhins.nihonjo.presentation.common.trackList
import com.arkhins.nihonjo.presentation.common.ui.FuriganaText
import com.arkhins.nihonjo.presentation.common.ui.LocalOrientation
import com.arkhins.nihonjo.presentation.common.ui.Orientation
import com.arkhins.nihonjo.presentation.common.ui.kanji.HighlightedLetter
import com.arkhins.nihonjo.presentation.dialog.SaveWordDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenPaddedListIndex
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenRow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.screen.main.screen.info.VocabInfoData
import com.arkhins.nihonjo.presentation.screen.main.screen.info.infoScreenExpandableSection
import com.arkhins.nihonjo.presentation.screen.main.screen.info.infoScreenExpandableSentenceSection

@Composable
fun VocabInfoUI(
    vocabData: VocabInfoData,
    listState: LazyListState,
    listSpacerState: ExtraListSpacerState,
    memory: @Composable () -> Unit,
    onLetterClick: (String) -> Unit
) {

    val senseExpanded = rememberSaveable { mutableStateOf(true) }
    val lettersExpanded = rememberSaveable { mutableStateOf(true) }
    val sentencesExpanded = rememberSaveable { mutableStateOf(true) }
    val sentences = vocabData.sentences.collectAsState()

    PaginationLoadLaunchedEffect(
        listState = listState,
        prefetchDistance = InfoScreenContract.ListPrefetchDistance,
        loadMore = { vocabData.sentences.loadMore() }
    )

    when (LocalOrientation.current) {
        Orientation.Portrait -> {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .trackList(listSpacerState)
            ) {

                item { VocabReadingSection(vocabData.word) }
                item { memory() }

                expandableSenseSection(
                    senseList = vocabData.senseList,
                    expanded = senseExpanded
                )

                expandableVocabLettersSection(
                    reading = vocabData.word.reading,
                    onLetterClick = onLetterClick,
                    expanded = lettersExpanded
                )

                infoScreenExpandableSentenceSection(
                    expanded = sentencesExpanded,
                    paginateable = sentences,
                    onFuriganaClick = onLetterClick
                )

                listSpacerState.ExtraSpacer(this)

            }
        }

        Orientation.Landscape -> {

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .trackList(listSpacerState)
            ) {

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    item { VocabReadingSection(vocabData.word) }
                item { memory() }

                    expandableSenseSection(
                        senseList = vocabData.senseList,
                        expanded = senseExpanded
                    )

                    expandableVocabLettersSection(
                        reading = vocabData.word.reading,
                        onLetterClick = onLetterClick,
                        expanded = lettersExpanded
                    )

                    listSpacerState.ExtraSpacer(this)
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {

                    infoScreenExpandableSentenceSection(
                        expanded = sentencesExpanded,
                        paginateable = sentences,
                        onFuriganaClick = onLetterClick
                    )

                    listSpacerState.ExtraSpacer(this)

                }

            }
        }
    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VocabReadingSection(word: JapaneseWord) {

    var showAddToDeckDialog by rememberSaveable { mutableStateOf(false) }
    if (showAddToDeckDialog) {
        SaveWordDialog(
            word = word,
            onDismissRequest = { showAddToDeckDialog = false }
        )
    }

    val uriHandler = LocalUriHandler.current

    val reading = word.reading
    val readingStyle = MaterialTheme.typography.headlineLarge.copy(
        textAlign = TextAlign.Center,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 48.sp
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialMargin)
            .padding(top = 8.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        SelectionContainer {
            when {
                reading.furigana != null -> {
                    FuriganaText(
                        furiganaString = reading.furigana,
                        textStyle = readingStyle
                    )
                }

                reading.kanjiReading != null -> Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = reading.kanjiReading,
                        style = readingStyle
                    )
                    Text(
                        text = formattedKanaReading(reading.kanaReading),
                        textAlign = TextAlign.Center
                    )
                }

                else -> {
                    Text(
                        text = reading.kanaReading,
                        style = readingStyle
                    )
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionPill(
                text = "Add to deck",
                primary = true,
                onClick = { showAddToDeckDialog = true }
            ) { tint -> Icon(Icons.Default.Add, null, Modifier.size(18.dp), tint) }

            PlayPill(
                text = remember(reading) { speakTextOfWord(reading.kanaReading, reading.kanjiReading) },
                label = "Listen"
            )

            ActionPill(
                text = "Jisho",
                primary = false,
                onClick = {
                    val searchTerm = reading.kanjiReading ?: reading.kanaReading
                    uriHandler.openUri(InfoScreenContract.getJishoSearchUrl(searchTerm))
                }
            ) { tint -> Icon(painterResource(Res.drawable.baseline_open_in_new_24), null, Modifier.size(18.dp), tint) }
        }

    }
}


@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.expandableVocabLettersSection(
    reading: VocabReading,
    onLetterClick: (String) -> Unit,
    expanded: MutableState<Boolean>
) {

    val text = reading.kanjiReading ?: reading.kanaReading
    val letters = text.map { it.toString() }.distinct()

    infoScreenExpandableSection(
        headerText = "Letters",
        headerCount = letters.size,
        expanded = expanded,
        expandedContent = {
            item {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EditorialMargin, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    letters.forEach {
                        HighlightedLetter(
                            letter = it,
                            onClick = onLetterClick,
                            modifier = Modifier.size(56.dp)
                        )
                    }
                }
            }
        }
    )
}

private fun LazyListScope.expandableSenseSection(
    senseList: List<VocabInfoData.Sense>,
    expanded: MutableState<Boolean>
) {
    infoScreenExpandableSection(
        headerText = "Sense",
        headerCount = senseList.size,
        expanded = expanded,
        expandedContent = {
            itemsIndexed(senseList) { i, sense ->
                InfoScreenRow(i) {
                    SelectionContainer {
                        Text(
                            text = sense.glossary,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    sense.pos?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    )
}

/** A word's action as a rounded pill: rose for the main one, quiet for the rest. */
@Composable
private fun ActionPill(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit
) {
    val container = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
    val content = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.clip(CircleShape).background(container).clickable(onClick = onClick)
            .padding(start = 18.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = content)
        icon(content)
    }
}
