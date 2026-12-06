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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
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
    val shape = MaterialTheme.shapes.medium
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

                Text(
                    text = resolveString(it.titleResolver),
                    modifier = Modifier.padding(start = 14.dp)
                )

                var showHint by remember { mutableStateOf(false) }

                IconButton(onClick = { showHint = true }) {
                    Icon(ExtraIcons.Help, null)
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
                IconButton(onClick = { selectedLayout = it }) {
                    Icon(
                        imageVector = when (selectedLayout) {
                            it -> Icons.Default.RadioButtonChecked
                            else -> Icons.Default.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = if (selectedLayout == it) StudyTint.Skill.color else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(resolveString(it.titleResolver))
            }
        }

        // Kana groups: an outlined row like the options above, a soft teal card while on.
        val kanaShape = MaterialTheme.shapes.medium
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
                Text(text = resolveString { deckDetails.layoutDialog.kanaGroupsTitle })
                Text(
                    text = resolveString { deckDetails.layoutDialog.kanaGroupsSubtitle },
                    style = MaterialTheme.typography.bodySmall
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

@Composable
private fun SelectableRow(
    isSelected: Boolean,
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit
) {

    // The picked option: a soft teal card (settings are teal), the others only outlined.
    val rowColor by animateColorAsState(if (isSelected) StudyTint.Skill.soft else Color.Transparent)
    val shape = MaterialTheme.shapes.medium

    Row(
        modifier = Modifier
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(rowColor)
            .border(
                1.dp,
                if (isSelected) StudyTint.Skill.color.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
                shape
            )
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )

}
