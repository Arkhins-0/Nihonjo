package com.arkhins.nihonjo.presentation.dialog

import androidx.compose.material3.ListItemDefaults
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.SheetButton
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.user_data.database.LetterPracticeRepository
import com.arkhins.nihonjo.presentation.common.AppListItem
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.ui.FilledTextField
import com.arkhins.nihonjo.save_letters_dialog_contains
import com.arkhins.nihonjo.save_letters_dialog_title
import com.arkhins.nihonjo.save_word_dialog_button_add
import com.arkhins.nihonjo.save_word_dialog_button_cancel
import com.arkhins.nihonjo.save_word_dialog_completed_state_message
import com.arkhins.nihonjo.save_word_dialog_contains_hint
import com.arkhins.nihonjo.save_word_dialog_create_deck_button
import com.arkhins.nihonjo.save_word_dialog_create_deck_title_hint
import com.arkhins.nihonjo.save_word_dialog_saving_state_message

@Composable
fun SaveLettersDialog(
    letters: List<String>,
    onSaved: () -> Unit,
    onDismissRequest: () -> Unit
) {

    val dialogState = rememberDialogState(letters = letters)

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(Res.string.save_letters_dialog_title)) },
        paddedContent = false,
        content = {
            AnimatedContent(
                targetState = dialogState.state.value,
                modifier = Modifier.fillMaxWidth()
            ) {
                DialogContent(
                    state = it,
                    onSaved = {
                        onDismissRequest()
                        onSaved()
                    },
                    createNewDeck = { dialogState.createNewDeck() }
                )
            }
        },
        buttons = {
            SheetButton(false, onDismissRequest) {
                Text(stringResource(Res.string.save_word_dialog_button_cancel))
            }
            val isAddButtonEnabled = remember {
                derivedStateOf {
                    dialogState.state.value.let {
                        (it is DialogState.SelectingDeck && it.selectedDeck.value != null) ||
                                (it is DialogState.CreateNewDeck && it.title.value.isNotEmpty())
                    }
                }
            }
            SheetButton(true, 
                onClick = { dialogState.save() },
                enabled = isAddButtonEnabled.value
            ) {
                Text(
                    text = stringResource(Res.string.save_word_dialog_button_add)
                )
            }
        }
    )

}

@Composable
private fun DialogContent(
    state: DialogState,
    onSaved: () -> Unit,
    createNewDeck: () -> Unit
) {
    when (state) {
        DialogState.Loading -> {
            CircularProgressIndicator(Modifier.fillMaxWidth().wrapContentWidth())
        }

        is DialogState.SelectingDeck -> {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppListItem(
                    headlineContent = {
                        Text(stringResource(Res.string.save_word_dialog_create_deck_button))
                    },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
                    onClick = createNewDeck,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ListItemDefaults.colors(containerColor = plainCardColor())
                )
                state.decks.forEach { deck ->
                    AppListItem(
                        headlineContent = { Text(deck.title) },
                        supportingContent = if (deck.alreadyContainsLetters.isNotEmpty()) {
                            {
                                Text(
                                    text = stringResource(
                                        Res.string.save_letters_dialog_contains,
                                        deck.alreadyContainsLetters.joinToString()
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            null
                        },
                        trailingContent = {
                            if (deck.id == state.selectedDeck.value?.id)
                                Box(
                                    Modifier.size(26.dp).clip(CircleShape).background(StudyTint.Kanji.block),
                                    contentAlignment = Alignment.Center
                                ) { Icon(Icons.Default.Check, null, Modifier.size(16.dp), Color.White) }
                        },
                        onClick = { state.selectedDeck.value = deck },
                        modifier = Modifier.fillMaxWidth(),
                        // The picked deck in a soft kanji red.
                        colors = ListItemDefaults.colors(
                            containerColor = if (deck.id == state.selectedDeck.value?.id) StudyTint.Kanji.soft
                            else plainCardColor()
                        )
                    )
                }
            }
        }

        is DialogState.CreateNewDeck -> {
            AppListItem(
                headlineContent = {
                    FilledTextField(
                        value = state.title.value,
                        onValueChange = { state.title.value = it },
                        modifier = Modifier.fillMaxWidth(),
                        hintContent = {
                            Text(
                                text = stringResource(Res.string.save_word_dialog_create_deck_title_hint),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    )
                }
            )
        }

        DialogState.Saving -> {
            Text(
                text = stringResource(Res.string.save_word_dialog_saving_state_message),
                modifier = Modifier.fillMaxWidth().wrapContentWidth()
            )
        }

        DialogState.Completed -> {
            Row(
                modifier = Modifier.fillMaxWidth().wrapContentWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(Res.string.save_word_dialog_completed_state_message)
                )
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .background(MaterialTheme.extraColorScheme.success, CircleShape)
                        .size(24.dp)
                        .padding(2.dp)
                )
            }
            LaunchedEffect(Unit) {
                delay(600)
                onSaved()
            }
        }
    }
}

private sealed interface DialogState {

    data object Loading : DialogState

    data class SelectingDeck(
        val decks: List<SaveLetterDeckInfo>,
        val selectedDeck: MutableState<SaveLetterDeckInfo?>
    ) : DialogState

    data class CreateNewDeck(
        val title: MutableState<String>
    ) : DialogState

    data object Saving : DialogState
    data object Completed : DialogState

}

private data class SaveLetterDeckInfo(
    val id: Long,
    val title: String,
    val alreadyContainsLetters: Set<String>
)

@Composable
private fun rememberDialogState(letters: List<String>): SaveLettersDialogState {
    val repository = koinInject<LetterPracticeRepository>()
    val coroutineScope = rememberCoroutineScope()
    return remember {
        SaveLettersDialogState(
            letters = letters,
            repository = repository,
            coroutineScope = coroutineScope
        )
    }
}

private class SaveLettersDialogState(
    private val letters: List<String>,
    private val repository: LetterPracticeRepository,
    private val coroutineScope: CoroutineScope,
) {

    private val _state = mutableStateOf<DialogState>(DialogState.Loading)
    val state: State<DialogState> = _state

    init {
        coroutineScope.launch {
            val lettersSet = letters.toSet()
            _state.value = DialogState.SelectingDeck(
                decks = repository.getDecks().map {
                    val deckLetters = repository.getDeckCharacters(it.id).toSet()
                    SaveLetterDeckInfo(
                        id = it.id,
                        title = it.name,
                        alreadyContainsLetters = lettersSet.intersect(deckLetters)
                    )
                },
                selectedDeck = mutableStateOf(null)
            )
        }
    }

    fun createNewDeck() {
        _state.value = DialogState.CreateNewDeck(
            title = mutableStateOf("")
        )
    }

    fun save() {
        val currentState = _state.value
        coroutineScope.launch {
            when (currentState) {
                is DialogState.CreateNewDeck -> {
                    _state.value = DialogState.Saving
                    repository.createDeck(
                        title = currentState.title.value,
                        characters = letters
                    )
                }

                is DialogState.SelectingDeck -> {
                    val deck = currentState.selectedDeck.value ?: return@launch
                    _state.value = DialogState.Saving
                    repository.updateDeck(
                        id = deck.id,
                        title = deck.title,
                        charactersToAdd = letters,
                        charactersToRemove = emptyList()
                    )
                }

                else -> return@launch
            }
            _state.value = DialogState.Completed
        }
    }

}
