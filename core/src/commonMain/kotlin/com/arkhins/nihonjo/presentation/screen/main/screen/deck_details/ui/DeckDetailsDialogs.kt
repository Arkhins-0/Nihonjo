package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui

import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.foundation.border
import com.arkhins.nihonjo.presentation.common.SheetButton
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.AppDropdownMenu
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.resources.icon.ExtraIcons
import com.arkhins.nihonjo.presentation.common.resources.icon.Help
import com.arkhins.nihonjo.presentation.common.resources.string.StringResolveScope
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsLayout
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.FilterConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.LettersSortOption


private data class FilterCheckboxRowData(
    val valueState: MutableState<Boolean>,
    val titleResolver: StringResolveScope<String>,
    val dotColor: Color
)

@Composable
fun DeckDetailsFilterDialog(
    filter: FilterConfiguration,
    onDismissRequest: () -> Unit,
    onApplyConfiguration: (FilterConfiguration) -> Unit
) {

    val new = remember { mutableStateOf(filter.showNew) }
    val due = remember { mutableStateOf(filter.showDue) }
    val done = remember { mutableStateOf(filter.showDone) }

    val filterRowsData = listOf(
        FilterCheckboxRowData(
            valueState = new,
            titleResolver = { reviewStateNew },
            dotColor = MaterialTheme.extraColorScheme.new
        ),
        FilterCheckboxRowData(
            valueState = due,
            titleResolver = { reviewStateDue },
            dotColor = MaterialTheme.extraColorScheme.due
        ),
        FilterCheckboxRowData(
            valueState = done,
            titleResolver = { reviewStateDone },
            dotColor = MaterialTheme.extraColorScheme.success
        )
    )

    BaseDialog(
        title = resolveString { deckDetails.filterDialog.title },
        onDismissRequest = onDismissRequest,
        onApplyClick = {
            onApplyConfiguration(
                FilterConfiguration(
                    showNew = new.value,
                    showDue = due.value,
                    showDone = done.value
                )
            )
        }
    ) {
        filterRowsData.forEach { FilterRow(it) }
    }

}

@Composable
private fun FilterRow(data: FilterCheckboxRowData) {
    val shown = data.valueState.value
    val shape = OptionShape
    // A shown state is a soft card in its own colour (new, due, done); a hidden one is only outlined.
    val background by animateColorAsState(if (shown) data.dotColor.copy(alpha = 0.14f) else Color.Transparent)
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, if (shown) data.dotColor.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = { data.valueState.value = !data.valueState.value })
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {

        Box(
            modifier = Modifier
                .alignBy { it.measuredHeight }
                .size(10.dp)
                .clip(CircleShape)
                .background(data.dotColor)
        )

        Text(
            text = resolveString(data.titleResolver),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (shown) FontWeight.Bold else FontWeight.SemiBold,
            color = if (shown) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).alignByBaseline()
        )

        Icon(
            imageVector = when (data.valueState.value) {
                true -> Icons.Default.Visibility
                false -> Icons.Default.VisibilityOff
            },
            contentDescription = null,
            tint = if (shown) data.dotColor else MaterialTheme.colorScheme.onSurfaceVariant
        )

    }
}

@Composable
fun DeckDetailsSortDialog(
    onDismissRequest: () -> Unit,
    onApplyClick: (sortOption: LettersSortOption, isDescending: Boolean) -> Unit,
    sortOption: LettersSortOption,
    isDesc: Boolean
) {

    var selectedSortOption by rememberSaveable { mutableStateOf(sortOption) }
    var isDescending by rememberSaveable { mutableStateOf(isDesc) }

    BaseDialog(
        title = resolveString { deckDetails.sortDialog.title },
        onDismissRequest = onDismissRequest,
        onApplyClick = { onApplyClick(selectedSortOption, isDescending) }
    ) {

        LettersSortOption.entries.forEach {

            SelectableRow(
                isSelected = it == selectedSortOption,
                onClick = {
                    if (selectedSortOption == it) isDescending = !isDescending
                    else selectedSortOption = it
                }
            ) {

                OptionTitle(
                    text = resolveString(it.titleResolver),
                    selected = it == selectedSortOption,
                    modifier = Modifier.padding(start = 12.dp)
                )

                var showHint by remember { mutableStateOf(false) }

                IconButton(onClick = { showHint = true }) {
                    Icon(ExtraIcons.Help, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                AppDropdownMenu(
                    expanded = showHint,
                    onDismissRequest = { showHint = false },
                ) {
                    Text(
                        text = resolveString(it.hintResolver),
                        modifier = Modifier
                            .padding(vertical = 8.dp, horizontal = 12.dp)
                            .widthIn(max = 200.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                if (it == selectedSortOption) {
                    val rotation by animateFloatAsState(
                        targetValue = if (isDescending) 90f else 270f
                    )
                    IconButton(onClick = { isDescending = !isDescending }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = StudyTint.Skill.color,
                            modifier = Modifier.graphicsLayer(rotationZ = rotation)
                        )
                    }
                }

            }

        }
    }

}


@Composable
fun DeckDetailsLayoutDialog(
    layout: DeckDetailsLayout,
    kanaGroups: Boolean,
    onDismissRequest: () -> Unit,
    onApplyConfiguration: (layout: DeckDetailsLayout, kanaMode: Boolean) -> Unit
) {

    var selectedLayout by remember { mutableStateOf(layout) }
    var selectedKanaGroups by remember { mutableStateOf(kanaGroups) }

    BaseDialog(
        title = resolveString { deckDetails.layoutDialog.title },
        onDismissRequest = onDismissRequest,
        onApplyClick = { onApplyConfiguration(selectedLayout, selectedKanaGroups) }
    ) {

        DeckDetailsLayout.entries.forEach {
            SelectableRow(isSelected = selectedLayout == it, onClick = { selectedLayout = it }) {
                OptionTitle(
                    text = resolveString(it.titleResolver),
                    selected = selectedLayout == it,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 14.dp)
                )
            }
        }

        // Kana groups: an outlined row like the options above, a soft teal card while on.
        val kanaShape = OptionShape
        val kanaBackground by animateColorAsState(if (selectedKanaGroups) StudyTint.Skill.soft else Color.Transparent)
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 3.dp)
                .clip(kanaShape)
                .background(kanaBackground)
                .border(
                    1.dp,
                    if (selectedKanaGroups) StudyTint.Skill.color.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
                    kanaShape
                )
                .clickable { selectedKanaGroups = !selectedKanaGroups }
                .padding(start = 16.dp, end = 10.dp)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f)) {
                OptionTitle(
                    text = resolveString { deckDetails.layoutDialog.kanaGroupsTitle },
                    selected = selectedKanaGroups
                )
                Text(
                    text = resolveString { deckDetails.layoutDialog.kanaGroupsSubtitle },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = selectedKanaGroups,
                onCheckedChange = { selectedKanaGroups = it },
                colors = SwitchDefaults.colors(checkedTrackColor = StudyTint.Skill.color)
            )
        }

    }

}


@Composable
private fun BaseDialog(
    title: String,
    onDismissRequest: () -> Unit,
    onApplyClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(title) },
        content = content,
        buttons = {
            SheetButton(false, onClick = onDismissRequest) {
                Text(text = resolveString { deckDetails.dialogCommon.buttonCancel })
            }
            SheetButton(true, onClick = onApplyClick) {
                Text(text = resolveString { deckDetails.dialogCommon.buttonApply })
            }
        }
    )

}

/** The rounded card shape every option in these dialogs shares. */
private val OptionShape = RoundedCornerShape(16.dp)

@Composable
private fun SelectableRow(
    isSelected: Boolean,
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit
) {

    // The picked option: a soft teal card (settings are teal) with a teal tick, the others only outlined.
    val rowColor by animateColorAsState(if (isSelected) StudyTint.Skill.soft else Color.Transparent)

    Row(
        modifier = Modifier
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(OptionShape)
            .background(rowColor)
            .border(
                1.dp,
                if (isSelected) StudyTint.Skill.color.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
                OptionShape
            )
            .clickable(onClick = onClick)
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PickMark(isSelected)
        content()
    }

}

/** A round mark for the picked option: filled teal with a white tick, or an empty ring. */
@Composable
private fun PickMark(selected: Boolean) {
    val tint = StudyTint.Skill
    Box(
        modifier = Modifier.size(22.dp).clip(CircleShape)
            .then(
                if (selected) Modifier.background(tint.color)
                else Modifier.border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(15.dp), Color.White)
    }
}

/** An option's name: bold and in the tint once picked. */
@Composable
private fun OptionTitle(text: String, selected: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        color = if (selected) StudyTint.Skill.color else MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    )
}
