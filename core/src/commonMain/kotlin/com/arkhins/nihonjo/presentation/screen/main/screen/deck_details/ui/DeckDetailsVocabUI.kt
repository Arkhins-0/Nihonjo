package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.srs.SrsItemStatus
import com.arkhins.nihonjo.presentation.common.CollapsibleContainer
import com.arkhins.nihonjo.presentation.common.ExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.ExtraSpacer
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.rememberCollapsibleContainerState
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.DeckDetailsConfigurationRow
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.DeckDetailsScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsVisibleData

@Composable
fun DeckDetailsVocabUI(
    screenState: ScreenState.Loaded.Vocab,
    visibleData: DeckDetailsVisibleData.Vocab,
    extraListSpacerState: ExtraListSpacerState,
    onConfigurationUpdate: (DeckDetailsConfiguration.VocabDeckConfiguration) -> Unit,
    toggleItemSelection: (DeckDetailsListItem.Vocab) -> Unit,
    onCardClick: (DeckDetailsListItem.Vocab) -> Unit
) {

    if (visibleData.items.isEmpty()) {
        Column {
            DeckDetailsConfigurationRow(
                configuration = screenState.configuration.value,
                onConfigurationUpdate = onConfigurationUpdate
            )

            Text(
                text = resolveString { deckDetails.emptyListMessage },
                modifier = Modifier.padding(horizontal = 20.dp)
                    .weight(1f)
                    .fillMaxWidth()
                    .wrapContentSize()
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {

        val collapsibleConfigurationContainerState = rememberCollapsibleContainerState()

        CollapsibleContainer(
            state = collapsibleConfigurationContainerState,
            modifier = Modifier.fillMaxWidth()
        ) {
            DeckDetailsConfigurationRow(
                configuration = screenState.configuration.value,
                onConfigurationUpdate = onConfigurationUpdate
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(340.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
                .padding(horizontal = 16.dp)
                .nestedScroll(collapsibleConfigurationContainerState.nestedScrollConnection)
        ) {

            val selectionMode = screenState.isSelectionModeEnabled.value

            items(
                items = visibleData.items,
                key = { it.key.value }
            ) { vocab ->

                WordItem(
                    vocab = vocab,
                    practiceType = screenState.configuration.value.practiceType,
                    selectionMode = selectionMode,
                    onClick = {
                        if (selectionMode) toggleItemSelection(vocab) else onCardClick(vocab)
                    },
                    // A long press starts picking words to practise, with this one picked.
                    onLongClick = {
                        if (!selectionMode) {
                            screenState.isSelectionModeEnabled.value = true
                            vocab.selected.value = true
                        } else {
                            toggleItemSelection(vocab)
                        }
                    }
                )

            }

            extraListSpacerState.ExtraSpacer(this)

        }

    }
}

/** The colour and name a card's state goes by on the deck page: blue new, red to review, green done. */
fun SrsItemStatus.tint(): StudyTint = when (this) {
    SrsItemStatus.New -> StudyTint.Words
    SrsItemStatus.Review -> StudyTint.Kanji
    SrsItemStatus.Done -> StudyTint.Sentences
}

fun SrsItemStatus.label(): String = when (this) {
    SrsItemStatus.New -> "New"
    SrsItemStatus.Review -> "Review"
    SrsItemStatus.Done -> "Done"
}

/**
 * A word as a card: the word large with its reading over it, the meaning under it, and where it
 * stands as a small coloured label. Picked cards get a red outline and a tick.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WordItem(
    vocab: DeckDetailsListItem.Vocab,
    practiceType: ScreenVocabPracticeType,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val haptic = rememberHaptic()
    val status = vocab.data.srsStatus.getValue(practiceType)
    val tint = status.tint()
    val selected = selectionMode && vocab.selected.value
    val shape = RoundedCornerShape(18.dp)
    val card = vocab.data.card.data
    val word = card.kanjiReading ?: card.kanaReading
    val reading = card.kanaReading.takeIf { card.kanjiReading != null && it != card.kanjiReading }

    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                else MaterialTheme.colorScheme.surfaceContainerLow
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                shape = shape
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = { haptic(Haptic.Tick); onLongClick() }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            if (reading != null) {
                Text(
                    text = reading,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = word,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = vocab.data.meaning,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (selectionMode) {
            SelectionMark(selected)
        } else {
            StatusLabel(tint, status.label())
        }
    }

}

/** Where a card stands, as a small label in its colour. */
@Composable
fun StatusLabel(tint: StudyTint, text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = tint.color,
        maxLines = 1,
        modifier = modifier.clip(RoundedCornerShape(8.dp))
            .background(tint.soft)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    )
}

/** A round mark for picking: an empty ring, or filled red with a tick once picked. */
@Composable
fun SelectionMark(selected: Boolean, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier.size(24.dp).clip(CircleShape)
            .then(
                if (selected) Modifier.background(primary)
                else Modifier.border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(16.dp)
        )
    }
}
