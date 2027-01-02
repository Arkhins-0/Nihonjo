package com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit

import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseBackButton
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.EditorialTabs
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import kotlinx.coroutines.launch
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.border
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.arkhins.nihonjo.presentation.common.ExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.MultiplatformBackHandler
import com.arkhins.nihonjo.presentation.common.rememberExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.resources.icon.ExtraIcons
import com.arkhins.nihonjo.presentation.common.resources.icon.Save
import com.arkhins.nihonjo.presentation.common.resources.string.StringResolveScope
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.ui.FancyLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.DeckEditScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.ui.DeckEditLeaveConfirmationDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.ui.DeckEditUnknownCharactersDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.ui.DeleteDeckDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.ui.LetterDeckEditingUI
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.ui.SaveDeckDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.ui.VocabDeckEditingUI

@Composable
fun DeckEditScreenUI(
    configuration: DeckEditScreenConfiguration,
    state: State<ScreenState>,
    navigateBack: () -> Unit,
    submitSearch: (String) -> Unit,
    dismissSearchResult: () -> Unit,
    onItemClick: (DeckEditListItem) -> Unit,
    toggleRemoval: (DeckEditListItem) -> Unit,
    editItem: (VocabDeckEditListItem) -> Unit,
    saveChanges: () -> Unit,
    deleteDeck: () -> Unit,
    addNewVocabCardClick: () -> Unit,
    onCompleted: (ScreenState.Completed) -> Unit
) {

    val snackbarHostState = remember { SnackbarHostState() }
    val extraListSpacerState = rememberExtraListSpacerState()

    var showLeaveConfirmationDialog by remember { mutableStateOf(false) }
    if (showLeaveConfirmationDialog) {
        DeckEditLeaveConfirmationDialog(
            onDismissRequest = { showLeaveConfirmationDialog = false },
            onConfirmation = navigateBack
        )
    }

    var showDeleteConfirmationDialog by remember { mutableStateOf(false) }
    if (showDeleteConfirmationDialog) {
        DeleteDeckDialog(
            configuration = configuration as DeckEditScreenConfiguration.EditExisting,
            onDismissRequest = { showDeleteConfirmationDialog = false },
            onDeleteConfirmed = {
                deleteDeck()
                showDeleteConfirmationDialog = false
            }
        )
    }

    val shouldHandleBackClick by remember {
        derivedStateOf {
            state.value.let { it as? ScreenState.Loaded }?.confirmExit?.value ?: false
        }
    }

    if (shouldHandleBackClick) {
        MultiplatformBackHandler { showLeaveConfirmationDialog = true }
    }

    Scaffold(
        topBar = {
            Toolbar(
                state = state,
                configuration = configuration,
                navigateUp = {
                    if (shouldHandleBackClick) {
                        showLeaveConfirmationDialog = true
                    } else {
                        navigateBack()
                    }
                },
                onDeleteClick = { showDeleteConfirmationDialog = true }
            )
        },
        bottomBar = {
            val loaded = state.value as? ScreenState.Loaded
            val searching = (loaded as? ScreenState.LetterDeckEditing)?.searching?.value == true
            if (loaded != null && !searching) {
                val coroutineScope = rememberCoroutineScope()
                val count = loaded.getCurrentList().count { it.action.value != DeckEditItemAction.Remove }
                val noun = if (loaded is ScreenState.VocabDeckEditing) "word" else "kanji"
                EditorialStartButton(
                    title = "Save deck",
                    detail = "$count ${if (count == 1 || noun == "kanji") noun else noun + "s"}",
                    onClick = {
                        if (loaded.title.value.isBlank()) {
                            coroutineScope.launch { snackbarHostState.showSnackbar("Give the deck a name first.") }
                        } else saveChanges()
                    },
                    modifier = Modifier.navigationBarsPadding().padding(top = 8.dp, bottom = 12.dp)
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { paddingValues ->

        val transition = updateTransition(
            targetState = state.value,
            label = "State Update Transition"
        )
        transition.AnimatedContent(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentKey = { it::class }
        ) { screenState ->

            when (screenState) {
                ScreenState.Loading,
                ScreenState.Deleting,
                ScreenState.SavingChanges -> FancyLoading(Modifier.fillMaxSize().wrapContentSize())

                is ScreenState.Loaded -> {
                    LoadedState(
                        screenState = screenState,
                        extraListSpacerState = extraListSpacerState,
                        onInputSubmit = submitSearch,
                        dismissSearchResult = dismissSearchResult,
                        onItemClick = onItemClick,
                        toggleRemoval = toggleRemoval,
                        editItem = editItem,
                        addNewVocabCardClick = addNewVocabCardClick
                    )
                }

                is ScreenState.Completed -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().wrapContentWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(resolveString { deckEdit.completeMessage })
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
                        onCompleted(screenState)
                    }
                }

            }

        }

    }

}

/**
 * Back and, for a deck that exists, Delete on one line; then the page title large and the deck's
 * name as a field right on the page.
 */
@Composable
private fun Toolbar(
    state: State<ScreenState>,
    configuration: DeckEditScreenConfiguration,
    navigateUp: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isEditing = configuration is DeckEditScreenConfiguration.EditExisting
    val isVocab = configuration is DeckEditScreenConfiguration.VocabDeck
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CourseBackButton(navigateUp)
            Spacer(Modifier.weight(1f))
            if (isEditing && state.value is ScreenState.Loaded) {
                IconButton(onDeleteClick) {
                    Icon(Icons.Rounded.DeleteOutline, null)
                }
            }
        }
        EditorialHeader(
            title = if (isEditing) "Edit deck" else "New deck",
            glyph = if (isEditing) "編" else "新",
            eyebrow = if (isVocab) "Word deck" else "Kanji deck",
            topPadding = 0.dp
        )
        val loaded = state.value as? ScreenState.Loaded
        if (loaded != null) {
            DeckNameField(loaded.title)
            DeckCounts(loaded, isVocab)
        }
    }
}

/**
 * What the deck holds as big numbers on one plain card: how many stay, how many are added and how
 * many are set to go, so the effect of saving shows before it is saved.
 */
@Composable
private fun DeckCounts(loaded: ScreenState.Loaded, isVocab: Boolean) {
    val list = loaded.getCurrentList()
    val kept = list.count { it.action.value != DeckEditItemAction.Remove }
    val added = list.count { it.action.value == DeckEditItemAction.Add }
    val removed = list.count { it.action.value == DeckEditItemAction.Remove }
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp)
            .padding(top = 2.dp, bottom = 10.dp)
            .plainCard(RoundedCornerShape(26.dp))
            .padding(horizontal = 22.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Figure(kept.toString(), if (isVocab) "words" else "kanji")
        Figure(added.toString(), "added", color = StudyTint.Sentences.color)
        Figure(removed.toString(), "to remove", color = StudyTint.Kanji.color)
    }
}

/** The deck's name, in a rounded field like the dictionary's search: a text field keeps its outline. */
@Composable
private fun DeckNameField(title: MutableState<String>) {
    val shape = RoundedCornerShape(22.dp)
    val color = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 8.dp)
            .clip(shape)
            .background(plainCardColor())
            .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        BasicTextField(
            value = title.value,
            onValueChange = { title.value = it },
            singleLine = true,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            textStyle = MaterialTheme.typography.titleMedium.copy(color = color),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth()
        )
        if (title.value.isEmpty()) {
            Text(
                text = "Deck name",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun LoadedState(
    screenState: ScreenState.Loaded,
    extraListSpacerState: ExtraListSpacerState,
    onInputSubmit: (String) -> Unit,
    dismissSearchResult: () -> Unit,
    onItemClick: (DeckEditListItem) -> Unit,
    toggleRemoval: (DeckEditListItem) -> Unit,
    editItem: (VocabDeckEditListItem) -> Unit,
    addNewVocabCardClick: () -> Unit
) {

    Box(
        modifier = Modifier.fillMaxSize()
    ) {

        when (screenState) {
            is ScreenState.LetterDeckEditing -> {
                LetterDeckEditingUI(
                    screenState = screenState,
                    extraListSpacerState = extraListSpacerState,
                    submitSearch = onInputSubmit,
                    onItemClick = onItemClick,
                    toggleRemoval = toggleRemoval
                )

                screenState.lastSearchResult.value
                    ?.takeIf { it.unknownCharacters.isNotEmpty() }
                    ?.let {
                        DeckEditUnknownCharactersDialog(
                            characters = it.unknownCharacters,
                            onDismissRequest = dismissSearchResult
                        )
                    }
            }

            is ScreenState.VocabDeckEditing -> {
                VocabDeckEditingUI(
                    screenState = screenState,
                    extraListSpacerState = extraListSpacerState,
                    onItemClick = onItemClick,
                    toggleRemoval = toggleRemoval,
                    editItem = editItem,
                    addWord = addNewVocabCardClick
                )
            }
        }

    }

}

interface DeckEditingMode {
    val icon: ImageVector
    val titleResolver: StringResolveScope<String>
}

@Composable
fun <T : DeckEditingMode> DeckEditingModeSelector(
    selectedMode: MutableState<T>,
    availableOptions: List<T>
) {
    val titles = availableOptions.associateWith { resolveString(it.titleResolver) }
    EditorialTabs(
        options = availableOptions,
        selected = selectedMode.value,
        label = { titles.getValue(it) },
        onSelect = { selectedMode.value = it },
        modifier = Modifier.padding(start = 0.dp)
    )
}

/** What saving will do to a card: a small green plus for added, a red minus for removed. */
@Composable
fun DeckEditItemActionIndicator(
    action: State<DeckEditItemAction>,
    modifier: Modifier = Modifier
) {
    val (tint, icon) = when (action.value) {
        DeckEditItemAction.Nothing -> return
        DeckEditItemAction.Add -> StudyTint.Sentences to Icons.Rounded.Add
        DeckEditItemAction.Remove -> StudyTint.Kanji to Icons.Rounded.Remove
    }
    Box(
        modifier = modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(tint.color),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, Modifier.size(16.dp), MaterialTheme.colorScheme.surface)
    }
}
