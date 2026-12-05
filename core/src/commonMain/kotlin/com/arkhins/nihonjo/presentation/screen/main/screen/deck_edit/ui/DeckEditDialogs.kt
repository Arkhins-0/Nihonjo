package com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.ui

import com.arkhins.nihonjo.presentation.common.SheetButton
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.DeckEditScreenConfiguration


@Composable
fun DeleteDeckDialog(
    configuration: DeckEditScreenConfiguration.EditExisting,
    onDismissRequest: () -> Unit,
    onDeleteConfirmed: () -> Unit
) {

    val strings = resolveString { deckEdit }

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = strings.deleteTitle) },
        content = { Text(text = strings.deleteMessage(configuration.title)) },
        buttons = {
            SheetButton(true, 
                onClick = onDeleteConfirmed
            ) {
                Text(text = strings.deleteButtonDefault)
            }
        }
    )

}

@Composable
fun SaveDeckDialog(
    title: MutableState<String>,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit
) {

    val strings = resolveString { deckEdit }

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = strings.saveTitle) },
        content = {
            TextField(
                value = title.value,
                onValueChange = { title.value = it },
                singleLine = true,
                modifier = Modifier.clip(MaterialTheme.shapes.small)
                    .fillMaxWidth(),
                isError = title.value.isEmpty(),
                trailingIcon = {
                    IconButton(
                        onClick = { title.value = "" }
                    ) {
                        Icon(Icons.Default.Close, null)
                    }
                },
                label = { Text(strings.saveInputHint) },
                colors = TextFieldDefaults.colors(
                    cursorColor = MaterialTheme.colorScheme.onSurface,
                    errorCursorColor = MaterialTheme.colorScheme.onSurface,
                    focusedLabelColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurface,
                    disabledLabelColor = MaterialTheme.colorScheme.onSurface,
                    errorLabelColor = MaterialTheme.colorScheme.onSurface,
                    focusedIndicatorColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedIndicatorColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledIndicatorColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        },
        buttons = {
            SheetButton(true, 
                enabled = title.value.isNotEmpty(),
                onClick = onConfirm,
                modifier = Modifier.animateContentSize()
            ) {
                Text(text = strings.saveButtonDefault)
            }
        }
    )

}

@Composable
fun DeckEditLeaveConfirmationDialog(
    onDismissRequest: () -> Unit,
    onConfirmation: () -> Unit
) {

    val strings = resolveString { deckEdit }

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(strings.leaveConfirmationTitle) },
        content = { Text(strings.leaveConfirmationMessage) },
        buttons = {
            SheetButton(false, onDismissRequest) {
                Text(strings.leaveConfirmationCancel)
            }
            SheetButton(true, onConfirmation) {
                Text(strings.leaveConfirmationAccept)
            }
        }
    )

}

// Test with 丌
@Composable
fun DeckEditUnknownCharactersDialog(
    characters: List<String>,
    onDismissRequest: () -> Unit
) {

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(text = resolveString { deckEdit.unknownTitle })
        },
        content = {
            Text(text = resolveString { deckEdit.unknownMessage(characters.toList()) })
        },
        buttons = {
            SheetButton(true, 
                onClick = onDismissRequest
            ) {
                Text(text = resolveString { deckEdit.unknownButton })
            }
        }
    )

}
