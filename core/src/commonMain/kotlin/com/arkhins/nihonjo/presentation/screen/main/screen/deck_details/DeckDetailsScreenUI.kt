package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details

import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.softCard
import androidx.compose.foundation.layout.Column
import com.arkhins.nihonjo.presentation.common.ui.LocalOrientation
import com.arkhins.nihonjo.presentation.common.ui.Orientation as ScreenOrientation
import com.arkhins.nihonjo.presentation.screen.main.MainDestination

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material.ModalBottomSheetLayout
import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.rememberModalBottomSheetState
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.arkhins.nihonjo.presentation.common.editorial.EditorialTabs
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.srs.SrsItemStatus
import com.arkhins.nihonjo.presentation.common.ExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.MultiplatformBackHandler
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.common.rememberExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.resources.icon.ExtraIcons
import com.arkhins.nihonjo.presentation.common.resources.icon.RadioButtonChecked
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.ui.FancyLoading
import com.arkhins.nihonjo.presentation.common.ui.kanji.HighlightedLetter
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.DeckDetailsScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsVisibleData
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.FilterConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui.DeckDetailsBottomSheet
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui.DeckDetailsFilterDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui.DeckDetailsGroupsUI
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui.DeckDetailsItemsUI
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui.DeckDetailsLayoutDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui.DeckDetailsSortDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui.DeckDetailsToolbar
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui.DeckDetailsVocabUI

@Composable
fun DeckDetailsScreenUI(
    state: State<ScreenState>,
    studyToday: DeckStudyToday?,
    startStudyToday: (MainDestination) -> Unit,
    navigateUp: () -> Unit,
    navigateToDeckEdit: () -> Unit,
    navigateToCharacterDetails: (String) -> Unit,
    navigateToCardDetails: (DeckDetailsListItem.Vocab) -> Unit,
    startGroupReview: (DeckDetailsListItem.Group) -> Unit,
    startMultiselectReview: () -> Unit,
) {

    var shouldShowVisibilityDialog by remember { mutableStateOf(false) }
    if (shouldShowVisibilityDialog) {
        val loadedState = state.value.let { it as ScreenState.Loaded.Letters }
        val configuration = loadedState.configuration.value
        DeckDetailsLayoutDialog(
            layout = configuration.layout,
            kanaGroups = configuration.kanaGroups,
            onDismissRequest = { shouldShowVisibilityDialog = false },
            onApplyConfiguration = { layout, kanaGroups ->
                shouldShowVisibilityDialog = false
                loadedState.configuration.value = configuration.copy(
                    layout = layout,
                    kanaGroups = kanaGroups
                )
            }
        )
    }

    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val practiceSharer = rememberPracticeSharer(snackbarHostState)
    val bottomSheetState = rememberModalBottomSheetState(ModalBottomSheetValue.Hidden)

    if (bottomSheetState.isVisible) {
        MultiplatformBackHandler { coroutineScope.launch { bottomSheetState.hide() } }
    }

    ModalBottomSheetLayout(
        sheetState = bottomSheetState,
        modifier = Modifier.clipToBounds(),
        sheetBackgroundColor = MaterialTheme.colorScheme.surface,
        sheetShape = MaterialTheme.shapes.large.copy(
            bottomStart = ZeroCornerSize,
            bottomEnd = ZeroCornerSize
        ),
        sheetContent = {
            DeckDetailsBottomSheet(
                state = state,
                onCharacterClick = navigateToCharacterDetails,
                onStudyClick = startGroupReview,
                onDismissRequest = { bottomSheetState.hide() }
            )
        }
    ) {

        Scaffold(
            topBar = {
                Column {
                    DeckDetailsToolbar(
                        state = state,
                        upButtonClick = navigateUp,
                        onVisibilityButtonClick = { shouldShowVisibilityDialog = true },
                        editButtonClick = navigateToDeckEdit,
                        shareButtonClick = { practiceSharer.share(it) }
                    )
                    val selecting = (state.value as? ScreenState.Loaded)?.isSelectionModeEnabled?.value == true
                    if (studyToday != null && !selecting) {
                        DeckStudyTodayButton(studyToday, startStudyToday)
                        DeckLearnAgainButton(
                            today = studyToday,
                            isVocab = state.value is ScreenState.Loaded.Vocab,
                            onClick = { (state.value as? ScreenState.Loaded)?.isSelectionModeEnabled?.value = true }
                        )
                        // Sideways there is too little height to keep the summary above the list.
                        if (LocalOrientation.current == ScreenOrientation.Portrait) {
                            val loaded = state.value as? ScreenState.Loaded
                            DeckProgressSummary(
                                today = studyToday,
                                filter = loaded?.filterConfiguration(),
                                onFilter = { filter -> loaded?.updateFilter(filter) }
                            )
                        }
                    }
                }
            },
            bottomBar = { PickedBar(state, startMultiselectReview) },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { paddingValues ->

            ScreenContent(
                state = state,
                navigateToCharacterDetails = navigateToCharacterDetails,
                onCardClick = navigateToCardDetails,
                showGroupSheet = {
                    coroutineScope.launch { bottomSheetState.show() }
                },
                modifier = Modifier.fillMaxSize().padding(paddingValues),
            )

        }

    }

}

@Composable
private fun ScreenContent(
    state: State<ScreenState>,
    navigateToCharacterDetails: (String) -> Unit,
    onCardClick: (DeckDetailsListItem.Vocab) -> Unit,
    showGroupSheet: () -> Unit,
    modifier: Modifier,
) {

    val extraListSpacerState = rememberExtraListSpacerState()

    val transition = updateTransition(targetState = state.value, label = "State Transition")
    transition.AnimatedContent(
        contentKey = { it::class },
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        modifier = modifier.onGloballyPositioned { extraListSpacerState.updateList(it) }
    ) { screenState ->

        when (screenState) {
            ScreenState.Loading -> {
                FancyLoading(Modifier.fillMaxSize().wrapContentSize())
            }

            is ScreenState.Loaded -> {
                ScreenLoadedState(
                    screenState = screenState,
                    extraListSpacerState = extraListSpacerState,
                    onCharacterClick = navigateToCharacterDetails,
                    showGroupSheet = showGroupSheet,
                    toggleItemSelection = { it.selected.run { value = !value } },
                    onCardClick = onCardClick
                )

                if (screenState.isSelectionModeEnabled.value) {
                    MultiplatformBackHandler(
                        onBack = { screenState.isSelectionModeEnabled.value = false }
                    )
                }
            }
        }

    }

}

@Composable
private fun ScreenLoadedState(
    screenState: ScreenState.Loaded,
    extraListSpacerState: ExtraListSpacerState,
    onCharacterClick: (String) -> Unit,
    showGroupSheet: () -> Unit,
    toggleItemSelection: (DeckDetailsListItem) -> Unit,
    onCardClick: (DeckDetailsListItem.Vocab) -> Unit
) {

    Box(
        modifier = Modifier.fillMaxSize()
    ) {

        AnimatedContent(
            targetState = screenState.visibleDataState.value,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.fillMaxSize()
        ) { visibleData ->

            when (visibleData) {
                is DeckDetailsVisibleData.Groups -> {
                    screenState as ScreenState.Loaded.Letters
                    DeckDetailsGroupsUI(
                        configuration = screenState.configuration.value,
                        selectionModeEnabled = screenState.isSelectionModeEnabled,
                        visibleData = visibleData,
                        extraListSpacerState = extraListSpacerState,
                        onConfigurationUpdate = { screenState.configuration.value = it },
                        selectGroup = {
                            visibleData.selectedItem.value = it
                            showGroupSheet()
                        },
                        toggleGroupSelection = toggleItemSelection
                    )
                }

                is DeckDetailsVisibleData.Items -> {
                    screenState as ScreenState.Loaded.Letters
                    DeckDetailsItemsUI(
                        configuration = screenState.configuration.value,
                        selectionModeEnabled = screenState.isSelectionModeEnabled,
                        visibleData = visibleData,
                        extraListSpacerState = extraListSpacerState,
                        onConfigurationUpdate = { screenState.configuration.value = it },
                        onCharacterClick = onCharacterClick,
                        onSelectionToggled = toggleItemSelection
                    )
                }

                is DeckDetailsVisibleData.Vocab -> {
                    screenState as ScreenState.Loaded.Vocab
                    DeckDetailsVocabUI(
                        screenState = screenState,
                        visibleData = visibleData,
                        extraListSpacerState = extraListSpacerState,
                        onConfigurationUpdate = { screenState.configuration.value = it },
                        toggleItemSelection = toggleItemSelection,
                        onCardClick = onCardClick
                    )
                }
            }

        }

    }

}

@Composable
fun SrsItemStatus.toColor(
    newColor: Color = MaterialTheme.colorScheme.surfaceVariant
): Color = when (this) {
    SrsItemStatus.Done -> MaterialTheme.extraColorScheme.success
    SrsItemStatus.Review -> MaterialTheme.extraColorScheme.due
    SrsItemStatus.New -> newColor
}

@Composable
fun DeckDetailsConfigurationRow(
    configuration: DeckDetailsConfiguration.LetterDeckConfiguration,
    kanaGroupsMode: Boolean,
    onConfigurationUpdate: (DeckDetailsConfiguration.LetterDeckConfiguration) -> Unit,
) {

    var showFilterOptionDialog by remember { mutableStateOf(false) }
    if (showFilterOptionDialog) {
        DeckDetailsFilterDialog(
            filter = configuration.filterConfiguration,
            onDismissRequest = { showFilterOptionDialog = false },
            onApplyConfiguration = {
                showFilterOptionDialog = false
                onConfigurationUpdate(configuration.copy(filterConfiguration = it))
            }
        )
    }

    var showSortDialog by remember { mutableStateOf(false) }
    if (showSortDialog) {
        DeckDetailsSortDialog(
            sortOption = configuration.sortOption,
            isDesc = configuration.isDescending,
            onDismissRequest = { showSortDialog = false },
            onApplyClick = { sort, isDesc ->
                showSortDialog = false
                onConfigurationUpdate(configuration.copy(sortOption = sort, isDescending = isDesc))
            }
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Learn (by writing, as in the course) and Review (on flashcards).
        EditorialTabs(
            options = listOf(ScreenLetterPracticeType.Writing, ScreenLetterPracticeType.Reading),
            selected = configuration.practiceType,
            label = { it.deckStudyMode.title },
            onSelect = { onConfigurationUpdate(configuration.copy(practiceType = it)) },
            modifier = Modifier.weight(1f)
        )
        if (kanaGroupsMode) {
            EditorialChip(resolveString { deckDetails.kanaGroupsModeActivatedLabel })
        } else {
            // Sideways the count tiles aren't shown, so the filter stays here.
            if (LocalOrientation.current != ScreenOrientation.Portrait) {
                SrsFilterChip(
                    filterConfiguration = configuration.filterConfiguration,
                    onClick = { showFilterOptionDialog = true }
                )
            }
            SortButton(
                title = resolveString(configuration.sortOption.titleResolver),
                isDescending = configuration.isDescending,
                onClick = { showSortDialog = true }
            )
        }
    }
}

/** The list's order as a quiet rounded button: its name and an arrow that points the way it runs. */
@Composable
private fun SortButton(title: String, isDescending: Boolean, onClick: () -> Unit) {
    // Sort and filter are settings: soft teal cards with a thin teal border.
    Row(
        modifier = Modifier.padding(start = 6.dp)
            .softCard(StudyTint.Skill, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = StudyTint.Skill.color
        )
        Icon(
            imageVector = if (isDescending) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
            contentDescription = null,
            tint = StudyTint.Skill.color,
            modifier = Modifier.padding(start = 4.dp).size(16.dp)
        )
    }
}

@Composable
private fun SrsFilterChip(
    filterConfiguration: FilterConfiguration,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.wrapContentSize(Alignment.CenterStart)
            .padding(start = 6.dp)
            .softCard(StudyTint.Skill, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
            Text(
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = StudyTint.Skill.color,
                text = resolveString {
                    filterConfiguration.run {
                        when {
                            showNew && showDue && showDone -> deckDetails.filterAllLabel
                            !(showNew || showDue || showDone) -> deckDetails.filterNoneLabel
                            else -> {
                                val appliedFilters = mutableListOf<String>()
                                if (showNew) appliedFilters.add(reviewStateNew)
                                if (showDue) appliedFilters.add(reviewStateDue)
                                if (showDone) appliedFilters.add(reviewStateDone)
                                appliedFilters.joinToString()
                            }
                        }
                    }
                }
            )
        Icon(
            imageVector = Icons.Default.FilterAlt,
            contentDescription = null,
            tint = StudyTint.Skill.color,
            modifier = Modifier.padding(start = 4.dp).size(16.dp)
        )
    }
}

@Composable
fun DeckDetailsConfigurationRow(
    configuration: DeckDetailsConfiguration.VocabDeckConfiguration,
    onConfigurationUpdate: (DeckDetailsConfiguration.VocabDeckConfiguration) -> Unit,
) {

    var showFilterOptionDialog by remember { mutableStateOf(false) }
    if (showFilterOptionDialog) {
        DeckDetailsFilterDialog(
            filter = configuration.filterConfiguration,
            onDismissRequest = { showFilterOptionDialog = false },
            onApplyConfiguration = {
                showFilterOptionDialog = false
                onConfigurationUpdate(configuration.copy(filterConfiguration = it))
            }
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Learn (on flashcards, as in the course) and Review (in the reading quiz).
        EditorialTabs(
            options = listOf(ScreenVocabPracticeType.Flashcard, ScreenVocabPracticeType.ReadingPicker),
            selected = configuration.practiceType.takeIf { it != ScreenVocabPracticeType.Writing }
                ?: ScreenVocabPracticeType.Flashcard,
            label = { it.deckStudyMode.title },
            onSelect = { onConfigurationUpdate(configuration.copy(practiceType = it)) },
            modifier = Modifier.weight(1f)
        )
        if (LocalOrientation.current != ScreenOrientation.Portrait) {
            SrsFilterChip(
                filterConfiguration = configuration.filterConfiguration,
                onClick = { showFilterOptionDialog = true }
            )
        }
    }

}

/** The tab picked on the deck page: Learn or Review. */
fun ScreenState.Loaded.studyMode(): DeckStudyMode = when (this) {
    is ScreenState.Loaded.Letters -> configuration.value.practiceType.deckStudyMode
    is ScreenState.Loaded.Vocab -> configuration.value.practiceType.deckStudyMode
}

/** The list's filter as it's kept for a letter deck or a word deck. */
fun ScreenState.Loaded.filterConfiguration(): FilterConfiguration = when (this) {
    is ScreenState.Loaded.Letters -> configuration.value.filterConfiguration
    is ScreenState.Loaded.Vocab -> configuration.value.filterConfiguration
}

fun ScreenState.Loaded.updateFilter(filter: FilterConfiguration) {
    when (this) {
        is ScreenState.Loaded.Letters -> configuration.value = configuration.value.copy(filterConfiguration = filter)
        is ScreenState.Loaded.Vocab -> configuration.value = configuration.value.copy(filterConfiguration = filter)
    }
}

/**
 * While picking: how many are picked and the button to practise them, or a line saying how to pick.
 * Nothing otherwise.
 */
@Composable
private fun PickedBar(state: State<ScreenState>, startPractice: () -> Unit) {
    val loaded = state.value as? ScreenState.Loaded ?: return
    if (!loaded.isSelectionModeEnabled.value) return
    val items = loaded.visibleDataState.value.items
    val picked = items.count { it.selected.value }
    val noun = if (loaded is ScreenState.Loaded.Vocab) "word" else "kanji"
    val relearn = loaded.studyMode() == DeckStudyMode.Learn
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(top = 8.dp, bottom = 12.dp)
    ) {
        if (picked == 0) {
            EditorialNote(
                text = when {
                    relearn && loaded is ScreenState.Loaded.Vocab -> "Tap the words you want to learn again."
                    relearn -> "Tap the groups or kanji you want to learn again."
                    loaded is ScreenState.Loaded.Vocab -> "Tap the words you want to practise."
                    else -> "Tap the groups or kanji you want to practise."
                },
                modifier = Modifier.padding(horizontal = EditorialMargin)
            )
        } else {
            val count = if (loaded is ScreenState.Loaded.Vocab) "$picked ${if (picked == 1) noun else noun + "s"} picked"
            else "$picked picked"
            EditorialStartButton(
                title = if (relearn) "Learn these again" else "Practise these",
                // A refresher: the lessons again, their reviews stay as they are.
                detail = if (relearn) "$count · reviews stay as they are" else count,
                onClick = startPractice
            )
        }
    }
}

@Composable
fun DeckDetailsCharacterBox(
    character: String,
    srsStatus: SrsItemStatus,
    onClick: () -> Unit,
    constraintOrientation: Orientation = Orientation.Horizontal
) {
    HighlightedLetter(
        letter = character,
        onClick = { onClick() },
        aspectRatioConstraintOrientation = constraintOrientation,
        modifier = Modifier.border(
            width = 2.dp,
            color = srsStatus.toColor(newColor = Color.Transparent),
            shape = MaterialTheme.shapes.small
        )
    )
}

