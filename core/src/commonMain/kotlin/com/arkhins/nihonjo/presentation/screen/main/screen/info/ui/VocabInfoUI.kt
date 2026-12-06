package com.arkhins.nihonjo.presentation.screen.main.screen.info.ui

import com.arkhins.nihonjo.presentation.common.ui.rememberPitchAccent
import com.arkhins.nihonjo.presentation.common.ui.PitchKana
import com.arkhins.nihonjo.core.course.PitchAccent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.painterResource
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.baseline_open_in_new_24
import com.arkhins.nihonjo.core.speech.speakTextOfWord
import com.arkhins.nihonjo.presentation.common.ExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.ExtraSpacer
import com.arkhins.nihonjo.presentation.common.PaginationLoadLaunchedEffect
import com.arkhins.nihonjo.presentation.common.collectAsState
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.trackList
import com.arkhins.nihonjo.presentation.common.ui.LocalOrientation
import com.arkhins.nihonjo.presentation.common.ui.Orientation
import com.arkhins.nihonjo.presentation.dialog.SaveWordDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.info.VocabInfoData
import com.arkhins.nihonjo.presentation.screen.main.screen.info.infoScreenExpandableSection
import com.arkhins.nihonjo.presentation.screen.main.screen.info.infoScreenExpandableSentenceSection

/*
 * A word's page: a blue hero with the reading, the word, its meaning, facts and
 * the voice; then its meanings numbered, its kanji as red cards, sentences in
 * green and how well you remember it.
 */

@Composable
fun VocabInfoUI(
    vocabData: VocabInfoData,
    listState: LazyListState,
    listSpacerState: ExtraListSpacerState,
    memory: @Composable () -> Unit,
    onBack: () -> Unit,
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

                item { VocabHero(vocabData, onBack) }
                item { memory() }

                expandableSenseSection(
                    senseList = vocabData.senseList,
                    expanded = senseExpanded
                )

                expandableVocabLettersSection(
                    letters = vocabData.letters,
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

            // Two panes: the word on the left, its sentences on the right.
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
                    item { VocabHero(vocabData, onBack) }
                    item { memory() }

                    expandableSenseSection(
                        senseList = vocabData.senseList,
                        expanded = senseExpanded
                    )

                    expandableVocabLettersSection(
                        letters = vocabData.letters,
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

                    item { Spacer(Modifier.height(8.dp)) }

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
private fun VocabHero(vocabData: VocabInfoData, onBack: () -> Unit) {

    val word = vocabData.word
    val tint = StudyTint.Words

    var showAddToDeckDialog by rememberSaveable { mutableStateOf(false) }
    if (showAddToDeckDialog) {
        SaveWordDialog(
            word = word,
            onDismissRequest = { showAddToDeckDialog = false }
        )
    }

    val uriHandler = LocalUriHandler.current
    val reading = word.reading
    val written = reading.kanjiReading ?: reading.kanaReading
    // Long words step down so they stay on one or two lines.
    val bigSize = when {
        written.length <= 3 -> 60.sp
        written.length <= 5 -> 48.sp
        else -> 36.sp
    }

    val accent = rememberPitchAccent(reading.kanjiReading, reading.kanaReading)

    InfoHero(
        tint = tint,
        onBack = onBack,
        actions = {
            HeroPill(text = "+ Add", onClick = { showAddToDeckDialog = true })
        }
    ) {
        SelectionContainer {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (accent != null) {
                    // The reading with its pitch: a line over the high part.
                    PitchKana(kana = reading.kanaReading, accent = accent, color = tint.color)
                } else if (reading.kanjiReading != null) {
                    Text(
                        text = reading.kanaReading,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        fontSize = 15.sp,
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = tint.color,
                        textAlign = TextAlign.Center
                    )
                }
                Text(
                    text = written,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontSize = bigSize,
                    lineHeight = bigSize * 1.2f,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        }

        val meaning = word.glossary.take(3).joinToString(", ")
        if (meaning.isNotEmpty()) {
            Text(
                text = meaning,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        val facts = listOfNotNull(
            word.partOfSpeechList.firstOrNull()?.takeIf { it.isNotBlank() },
            vocabData.senseList.size.takeIf { it > 1 }?.let { "$it meanings" },
            accent?.let { "Pitch: " + PitchAccent.name(PitchAccent.morae(reading.kanaReading).size, it) }
        )
        if (facts.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                facts.forEach { HeroChip(it) }
            }
        }

        FlowRow(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ListenPill(
                text = remember(reading) { speakTextOfWord(reading.kanaReading, reading.kanjiReading) },
                tint = tint
            )
            HeroPill(
                text = "Jisho",
                onClick = { uriHandler.openUri(InfoScreenContract.getJishoSearchUrl(written)) },
                icon = { color ->
                    Icon(painterResource(Res.drawable.baseline_open_in_new_24), null, Modifier.size(16.dp), color)
                }
            )
        }
    }
}


/** The word's kanji as soft red cards (kana as teal ones); each opens its own page. */
@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.expandableVocabLettersSection(
    letters: List<VocabInfoData.WordLetter>,
    onLetterClick: (String) -> Unit,
    expanded: MutableState<Boolean>
) {
    if (letters.isEmpty()) return

    infoScreenExpandableSection(
        headerText = if (letters.any { !it.isKana }) "Its kanji" else "Its kana",
        japanese = "字",
        headerCount = letters.size,
        expanded = expanded,
        expandedContent = {
            item {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = 2
                ) {
                    letters.forEach { letter ->
                        WordLetterCard(letter, onLetterClick, Modifier.weight(1f))
                    }
                }
            }
        }
    )
}

@Composable
private fun WordLetterCard(
    letter: VocabInfoData.WordLetter,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHaptic()
    val tint = if (letter.isKana) StudyTint.Skill else StudyTint.Kanji
    Row(
        modifier = modifier.clip(RoundedCornerShape(18.dp))
            .background(tint.soft)
            .clickable { haptic(Haptic.Tick); onClick(letter.character) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = letter.character,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            color = tint.color
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = letter.meaning ?: if (letter.isKana) "kana" else "kanji",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            letter.readings?.let {
                Text(
                    text = it,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** The meanings as numbered rows, the number in a small blue circle. */
private fun LazyListScope.expandableSenseSection(
    senseList: List<VocabInfoData.Sense>,
    expanded: MutableState<Boolean>
) {
    infoScreenExpandableSection(
        headerText = "Meanings",
        headerCount = senseList.size,
        expanded = expanded,
        expandedContent = {
            itemsIndexed(senseList) { i, sense ->
                SenseRow(i, sense, last = i == senseList.lastIndex)
            }
        }
    )
}

@Composable
private fun SenseRow(index: Int, sense: VocabInfoData.Sense, last: Boolean) {
    val tint = StudyTint.Words
    Column(Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.padding(top = 1.dp).size(24.dp).clip(CircleShape).background(tint.soft),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = (index + 1).toString(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = tint.color
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SelectionContainer {
                    Text(
                        text = sense.glossary,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                sense.pos?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (!last) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
