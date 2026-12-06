package com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import com.arkhins.nihonjo.presentation.common.editorial.softCard
import com.arkhins.nihonjo.presentation.common.editorial.SoftNote
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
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
        // Deleting can't be undone: the message on a soft red card.
        content = { SoftNote(strings.deleteMessage(configuration.title), StudyTint.Kanji) },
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
                modifier = Modifier.fillMaxWidth().softCard(StudyTint.Words, MaterialTheme.shapes.small),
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
                    // A soft blue field, like the deck editor's word rows.
                    focusedIndicatorColor = StudyTint.Words.color,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    errorContainerColor = Color.Transparent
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
@OptIn(ExperimentalLayoutApi::class)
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
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = resolveString { deckEdit.unknownMessage(characters.toList()) })
                // The characters that couldn't be added, as soft red tiles.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    characters.forEach {
                        Text(
                            text = it,
                            fontSize = 22.sp,
                            color = StudyTint.Kanji.color,
                            modifier = Modifier.softCard(StudyTint.Kanji, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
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
