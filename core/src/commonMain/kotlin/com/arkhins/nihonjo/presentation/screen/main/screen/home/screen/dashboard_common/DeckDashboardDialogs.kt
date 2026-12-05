package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common

import com.arkhins.nihonjo.presentation.common.SheetButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString


@Composable
fun MergeConfirmationDialog(
    decks: List<DeckDashboardItem>,
    listMode: DeckDashboardListMode.MergeMode,
    onDismissRequest: () -> Unit,
    onConfirmed: (DecksMergeRequestData) -> Unit
) {
    val strings = resolveString { commonDashboard }
    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = strings.mergeDialogTitle,
                style = MaterialTheme.typography.titleLarge
            )
        },
        content = {
            val title = listMode.title.value
            val decksIdList = listMode.selected.value.toList()
            val mergedDeckTitles = decks.filter { decksIdList.contains(it.deckId) }.map { it.title }
            Text(
                text = strings.mergeDialogMessage(title, mergedDeckTitles),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        },
        buttons = {
            SheetButton(false, onClick = onDismissRequest) {
                Text(strings.mergeDialogCancelButton)
            }
            SheetButton(true, 
                onClick = {
                    onConfirmed(
                        DecksMergeRequestData(
                            title = listMode.title.value,
                            deckIds = listMode.selected.value.toList()
                        )
                    )
                }
            ) {
                Text(strings.mergeDialogAcceptButton)
            }
        }
    )
}
