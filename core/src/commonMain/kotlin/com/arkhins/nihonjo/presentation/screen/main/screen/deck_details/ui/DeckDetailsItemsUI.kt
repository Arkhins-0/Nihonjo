package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui

import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.CollapsibleContainer
import com.arkhins.nihonjo.presentation.common.ExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.ExtraSpacer
import com.arkhins.nihonjo.presentation.common.rememberCollapsibleContainerState
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.DeckDetailsCharacterBox
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.DeckDetailsConfigurationRow
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsVisibleData


@Composable
fun DeckDetailsItemsUI(
    configuration: DeckDetailsConfiguration.LetterDeckConfiguration,
    selectionModeEnabled: MutableState<Boolean>,
    visibleData: DeckDetailsVisibleData.Items,
    extraListSpacerState: ExtraListSpacerState,
    onConfigurationUpdate: (DeckDetailsConfiguration.LetterDeckConfiguration) -> Unit,
    onCharacterClick: (String) -> Unit,
    onSelectionToggled: (DeckDetailsListItem) -> Unit,
) {

    if (visibleData.items.isEmpty()) {
        Column {
            DeckDetailsConfigurationRow(
                configuration = configuration,
                kanaGroupsMode = false,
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

    Column {

        val collapsibleConfigurationContainerState = rememberCollapsibleContainerState()

        CollapsibleContainer(collapsibleConfigurationContainerState) {
            DeckDetailsConfigurationRow(
                configuration = configuration,
                kanaGroupsMode = false,
                onConfigurationUpdate = onConfigurationUpdate
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(300.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
                .padding(horizontal = 12.dp)
                .nestedScroll(collapsibleConfigurationContainerState.nestedScrollConnection)
        ) {

            items(
                items = visibleData.items,
                key = { it.key.value },
            ) {
                LetterListItem(
                    item = it,
                    isSelectionModeEnabled = selectionModeEnabled,
                    configuration = configuration,
                    onCharacterClick = onCharacterClick,
                    onSelectionToggled = onSelectionToggled
                )
            }

            extraListSpacerState.ExtraSpacer(this)

        }

    }

}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LetterListItem(
    item: DeckDetailsListItem.Letter,
    isSelectionModeEnabled: MutableState<Boolean>,
    configuration: DeckDetailsConfiguration.LetterDeckConfiguration,
    onCharacterClick: (String) -> Unit,
    onSelectionToggled: (DeckDetailsListItem.Letter) -> Unit
) {

    val haptic = rememberHaptic()
    // A soft card in the kanji colour, like the other deck layouts.
    val tint = StudyTint.Kanji
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(tint.soft)
            .border(1.dp, tint.color.copy(alpha = 0.22f), shape)
            .combinedClickable(
                onClick = { if (isSelectionModeEnabled.value) onSelectionToggled(item) },
                // A long press starts picking, with this one picked.
                onLongClick = {
                    haptic(Haptic.Tick)
                    if (!isSelectionModeEnabled.value) {
                        isSelectionModeEnabled.value = true
                        item.selected.value = true
                    } else onSelectionToggled(item)
                }
            )
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {

        val summary = item.data.summaryMap.getValue(configuration.practiceType)

        DeckDetailsCharacterBox(
            character = item.data.character,
            srsStatus = summary.srsItemStatus,
            onClick = { onCharacterClick(item.data.character) }
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {

            val strings = resolveString { deckDetails }

            Text(
                text = strings.expectedReviewDate(summary.expectedReviewDate),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = strings.lastReviewDate(summary.lastReviewDate),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = strings.repetitions(summary.repeats) + " · " + strings.lapses(summary.lapses),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isSelectionModeEnabled.value) {
            SelectionMark(item.selected.value, Modifier.padding(top = 4.dp))
        }

    }

}
