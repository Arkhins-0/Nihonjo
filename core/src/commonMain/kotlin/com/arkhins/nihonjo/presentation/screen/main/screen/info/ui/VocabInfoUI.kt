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
import androidx.compose.ui.graphics.Color
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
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
 * A word's page: one blue block with the word very large, its reading and meaning, and "Add to
 * deck" as the main action; then how well you remember it, its meanings as a numbered list, its
 * kanji as tiles that open their own page, and example sentences.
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
        written.length <= 3 -> 72.sp
        written.length <= 5 -> 56.sp
        else -> 40.sp
    }

    val accent = rememberPitchAccent(reading.kanjiReading, reading.kanaReading)

    InfoHero(
        tint = tint,
        onBack = onBack
    ) {
        BlockEyebrow("Word")
        SelectionContainer {
            Column(Modifier.padding(top = 4.dp)) {
                if (accent != null) {
                    // The reading with its pitch: a line over the high part.
                    PitchKana(kana = reading.kanaReading, accent = accent, color = Color.White)
                } else if (reading.kanjiReading != null) {
                    Text(
                        text = reading.kanaReading,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        fontSize = 16.sp,
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
                Text(
                    text = written,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontSize = bigSize,
                    lineHeight = bigSize * 1.2f,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        val meaning = word.glossary.take(3).joinToString(", ")
        if (meaning.isNotEmpty()) {
            Text(
                text = meaning,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        val facts = listOfNotNull(
            word.partOfSpeechList.firstOrNull()?.takeIf { it.isNotBlank() },
            vocabData.senseList.size.takeIf { it > 1 }?.let { "$it meanings" },
            accent?.let { "Pitch: " + PitchAccent.name(PitchAccent.morae(reading.kanaReading).size, it) }
        )
        if (facts.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                facts.forEach { HeroChip(it) }
            }
        }

        FlowRow(
            modifier = Modifier.padding(top = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeroPill(text = "Add to deck", onClick = { showAddToDeckDialog = true })
            ListenPill(
                text = remember(reading) { speakTextOfWord(reading.kanaReading, reading.kanjiReading) }
            )
            GhostPill(
                text = "Jisho",
                onClick = { uriHandler.openUri(InfoScreenContract.getJishoSearchUrl(written)) },
                icon = { color ->
                    Icon(painterResource(Res.drawable.baseline_open_in_new_24), null, Modifier.size(16.dp), color)
                }
            )
        }
    }
}


/** The word's kanji as tiles (kana as teal ones), two to a row; each opens its own page. */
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = 2
                ) {
                    letters.forEach { letter ->
                        WordLetterTile(letter, onLetterClick, Modifier.weight(1f))
                    }
                }
            }
        }
    )
}

@Composable
private fun WordLetterTile(
    letter: VocabInfoData.WordLetter,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHaptic()
    val tint = if (letter.isKana) StudyTint.Skill else StudyTint.Kanji
    Row(
        modifier = modifier
            .plainCard(RoundedCornerShape(24.dp))
            .clickable { haptic(Haptic.Tick); onClick(letter.character) }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlyphTile(letter.character, tint.block, 56.dp, fontSize = 32.sp)
        Column(Modifier.weight(1f)) {
            Text(
                text = letter.meaning ?: if (letter.isKana) "kana" else "kanji",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            letter.readings?.let {
                Text(
                    text = it,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** The meanings as one numbered list, the number on a blue disc. */
private fun LazyListScope.expandableSenseSection(
    senseList: List<VocabInfoData.Sense>,
    expanded: MutableState<Boolean>
) {
    infoScreenExpandableSection(
        headerText = "Meanings",
        headerCount = senseList.size,
        expanded = expanded,
        expandedContent = {
            item {
                ListGroup {
                    senseList.forEachIndexed { i, sense -> SenseRow(i, sense) }
                }
            }
        }
    )
}

@Composable
private fun SenseRow(index: Int, sense: VocabInfoData.Sense) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.padding(top = 1.dp).size(30.dp).clip(CircleShape)
                .background(StudyTint.Words.block),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = (index + 1).toString(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SelectionContainer {
                Text(
                    text = sense.glossary,
                    fontSize = 17.sp,
                    lineHeight = 24.sp,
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
}
