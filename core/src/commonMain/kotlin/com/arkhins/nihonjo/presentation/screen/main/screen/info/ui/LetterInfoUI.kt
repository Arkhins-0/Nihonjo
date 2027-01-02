package com.arkhins.nihonjo.presentation.screen.main.screen.info.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.presentation.common.ExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.ExtraSpacer
import com.arkhins.nihonjo.presentation.common.PaginationLoadLaunchedEffect
import com.arkhins.nihonjo.presentation.common.collectAsState
import com.arkhins.nihonjo.presentation.common.trackList
import com.arkhins.nihonjo.presentation.common.ui.LocalOrientation
import com.arkhins.nihonjo.presentation.common.ui.Orientation
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiRadicalTile
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.dialog.SaveWordDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.info.LetterInfoData
import com.arkhins.nihonjo.presentation.screen.main.screen.info.infoScreenExpandableSection
import com.arkhins.nihonjo.presentation.screen.main.screen.info.infoScreenExpandableSentenceSection
import com.arkhins.nihonjo.presentation.screen.main.screen.info.infoScreenExpandableVocabSection

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LetterInfoUI(
    letterData: LetterInfoData,
    listState: LazyListState,
    listSpacerState: ExtraListSpacerState,
    memory: @Composable () -> Unit,
    onBack: () -> Unit,
    onFuriganaClick: (String) -> Unit,
    onWordClick: (JapaneseWord) -> Unit
) {

    var wordToAddToDeck by remember { mutableStateOf<JapaneseWord?>(null) }
    wordToAddToDeck?.let {
        SaveWordDialog(
            word = it,
            onDismissRequest = { wordToAddToDeck = null }
        )
    }

    val vocabExpanded = rememberSaveable { mutableStateOf(true) }
    val sentencesExpanded = rememberSaveable { mutableStateOf(true) }

    val paginateableData = listOf(
        letterData.vocab to vocabExpanded,
        letterData.sentences to sentencesExpanded
    )

    PaginationLoadLaunchedEffect(
        listState = listState,
        prefetchDistance = InfoScreenContract.ListPrefetchDistance,
        paginateableToExpandedStateList = paginateableData
    )

    val vocab = letterData.vocab.collectAsState()
    val sentences = letterData.sentences.collectAsState()

    val letterHeading: LazyListScope.(LetterInfoData) -> Unit

    when (letterData) {
        is LetterInfoData.Kana -> letterHeading = {
            item {
                LetterInfoKanaHeading(
                    data = letterData,
                    onBack = onBack
                )
            }
            item { memory() }
        }


        is LetterInfoData.Kanji -> {
            val radicalsExpanded = rememberSaveable { mutableStateOf(true) }
            letterHeading = {
                item {
                    LetterInfoKanjiHeading(
                        data = letterData,
                        onBack = onBack
                    )
                }
                item { memory() }
                val radicalsData = letterData.radicalsSectionData
                // A kanji with no parts (十) has nothing to show: no empty "Made of 0".
                if (radicalsData.radicals.isNotEmpty()) infoScreenExpandableSection(
                    headerText = "Made of",
                    headerCount = radicalsData.radicals.size,
                    expanded = radicalsExpanded,
                    expandedContent = {
                        item {
                            // The parts as tiles, two to a row; a last odd one takes the whole row.
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                maxItemsInEachRow = 2
                            ) {
                                radicalsData.radicals.forEach {
                                    KanjiRadicalTile(
                                        strokes = radicalsData.strokes,
                                        radicalDetails = it,
                                        onRadicalClick = onFuriganaClick,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                    }
                )
            }
        }
    }

    if (LocalOrientation.current == Orientation.Portrait) {

        LazyColumn(
            state = listState,
            modifier = Modifier.trackList(listSpacerState)
        ) {

            letterHeading(letterData)

            infoScreenExpandableVocabSection(
                expanded = vocabExpanded,
                paginateable = vocab,
                onWordClick = onWordClick,
                onFuriganaClick = onFuriganaClick,
                addWordToVocabDeckClick = { wordToAddToDeck = it }
            )

            infoScreenExpandableSentenceSection(
                expanded = sentencesExpanded,
                paginateable = sentences,
                onFuriganaClick = onFuriganaClick
            )

            listSpacerState.ExtraSpacer(this)

        }
    } else {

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
                letterHeading(letterData)
                listSpacerState.ExtraSpacer(this)
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {

                infoScreenExpandableVocabSection(
                    expanded = vocabExpanded,
                    paginateable = vocab,
                    onWordClick = onWordClick,
                    onFuriganaClick = onFuriganaClick,
                    addWordToVocabDeckClick = { wordToAddToDeck = it }
                )

                infoScreenExpandableSentenceSection(
                    expanded = sentencesExpanded,
                    paginateable = sentences,
                    onFuriganaClick = onFuriganaClick
                )

                listSpacerState.ExtraSpacer(this)

            }
        }

    }

}
