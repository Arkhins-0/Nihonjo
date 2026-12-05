package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui

import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.CourseKanjiOrder
import com.arkhins.nihonjo.core.course.KanjiTheme
import com.arkhins.nihonjo.core.srs.SrsItemStatus
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.CollapsibleContainer
import com.arkhins.nihonjo.presentation.common.ExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.ExtraSpacer
import com.arkhins.nihonjo.presentation.common.copyCentered
import com.arkhins.nihonjo.presentation.common.rememberCollapsibleContainerState
import com.arkhins.nihonjo.presentation.common.resources.icon.ExtraIcons
import com.arkhins.nihonjo.presentation.common.resources.icon.RadioButtonChecked
import com.arkhins.nihonjo.presentation.common.resources.icon.RadioButtonUnchecked
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.DeckDetailsConfigurationRow
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsVisibleData
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.toColor


private enum class GroupItemState { Default, Selected, Unselected }

@Composable
fun DeckDetailsGroupsUI(
    configuration: DeckDetailsConfiguration.LetterDeckConfiguration,
    visibleData: DeckDetailsVisibleData.Groups,
    selectionModeEnabled: MutableState<Boolean>,
    extraListSpacerState: ExtraListSpacerState,
    onConfigurationUpdate: (DeckDetailsConfiguration.LetterDeckConfiguration) -> Unit,
    selectGroup: (DeckDetailsListItem.Group) -> Unit,
    toggleGroupSelection: (DeckDetailsListItem.Group) -> Unit,
) {

    if (visibleData.items.isEmpty()) {
        Column {
            DeckDetailsConfigurationRow(
                configuration = configuration,
                kanaGroupsMode = visibleData.kanaGroupsMode,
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

        CollapsibleContainer(
            state = collapsibleConfigurationContainerState,
            modifier = Modifier.fillMaxWidth()
        ) {
            DeckDetailsConfigurationRow(
                configuration = configuration,
                kanaGroupsMode = visibleData.kanaGroupsMode,
                onConfigurationUpdate = onConfigurationUpdate
            )
        }

        // Kanji grouped by theme get a header over each theme's groups.
        val themes = remember(visibleData.items) {
            visibleData.items.filter { it.theme != null }.groupBy { it.theme!! }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .wrapContentSize(Alignment.TopCenter)
                .nestedScroll(collapsibleConfigurationContainerState.nestedScrollConnection)
        ) {

            visibleData.items.forEachIndexed { index, group ->
                val theme = group.theme
                if (theme != null && visibleData.items.getOrNull(index - 1)?.theme != theme) {
                    item(
                        key = "theme-$index",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "theme"
                    ) {
                        ThemeHeader(
                            theme = theme,
                            groups = themes[theme].orEmpty(),
                            practiceType = configuration.practiceType,
                            modifier = Modifier.padding(top = if (index == 0) 4.dp else 18.dp)
                        )
                    }
                }

                item(key = group.key.value, contentType = "group") {
                    WordItem(
                        group = group,
                        state = when {
                            !selectionModeEnabled.value -> GroupItemState.Default
                            group.selected.value -> GroupItemState.Selected
                            else -> GroupItemState.Unselected
                        },
                        onClick = {
                            if (selectionModeEnabled.value) {
                                toggleGroupSelection(group)
                            } else {
                                selectGroup(group)
                            }
                        },
                        onLongClick = {
                            if (!selectionModeEnabled.value) {
                                selectionModeEnabled.value = true
                                group.selected.value = true
                            } else {
                                toggleGroupSelection(group)
                            }
                        },
                        modifier = Modifier
                    )
                }

            }

            extraListSpacerState.ExtraSpacer(this)

        }

    }
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WordItem(
    group: DeckDetailsListItem.Group,
    state: GroupItemState,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHaptic()

    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(group.theme?.let { themeTint(it).soft } ?: MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = { haptic(Haptic.Tick); onLongClick() })
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Box(
            modifier = Modifier
                .padding(end = 8.dp)
                .background(group.reviewState.toColor(), CircleShape)
                .size(8.dp)
        )

        Text(
            text = resolveString {
                deckDetails.listGroupTitle(
                    group.index,
                    group.items.joinToString("") { it.character }
                )
            },
            style = MaterialTheme.typography.bodyLarge.copyCentered(),
            maxLines = 1,
            modifier = Modifier.weight(1f),
            overflow = TextOverflow.Ellipsis,
        )

        if (state != GroupItemState.Default) {
            SelectionMark(
                selected = state == GroupItemState.Selected,
                modifier = Modifier.padding(start = 4.dp).size(20.dp)
            )
        }

    }

}


/** Each theme of a level has its own colour, going round the study colours. */
private fun themeTint(theme: KanjiTheme): StudyTint {
    val tints = listOf(
        StudyTint.Sentences, StudyTint.Words, StudyTint.Dialogue, StudyTint.Grammar, StudyTint.Kanji, StudyTint.Skill
    )
    val index = CourseKanjiOrder.levels.firstNotNullOfOrNull { level ->
        level.indexOf(theme).takeIf { it >= 0 }
    } ?: 0
    return tints[index % tints.size]
}

/** A theme over its groups: its first kanji on a tinted tile, its name, and how much is learned. */
@Composable
private fun ThemeHeader(
    theme: KanjiTheme,
    groups: List<DeckDetailsListItem.Group>,
    practiceType: ScreenLetterPracticeType,
    modifier: Modifier = Modifier,
) {
    val tint = themeTint(theme)
    val items = groups.flatMap { it.items }
    val learned = items.count { it.summaryMap.getValue(practiceType).srsItemStatus != SrsItemStatus.New }
    Row(
        modifier = modifier.fillMaxWidth().padding(bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(tint.soft),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = items.firstOrNull()?.character.orEmpty(),
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = tint.color
            )
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                text = resolveString { deckDetails.themeName(theme.name, theme.japaneseName) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = resolveString { deckDetails.themeDetail(items.size, learned) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(
                Modifier.padding(top = 5.dp).fillMaxWidth().height(4.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (items.isNotEmpty() && learned > 0) Box(
                    Modifier.fillMaxWidth(learned.toFloat() / items.size).height(4.dp).clip(CircleShape)
                        .background(tint.color)
                )
            }
        }
    }
}
