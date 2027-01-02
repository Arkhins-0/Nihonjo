package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui

import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseBackButton
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.deckGlyph
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.PlatformFeature
import com.arkhins.nihonjo.presentation.common.resources.icon.DeselectAll
import com.arkhins.nihonjo.presentation.common.resources.icon.ExtraIcons
import com.arkhins.nihonjo.presentation.common.resources.icon.SelectAll
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.DeckDetailsScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsListItem

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun DeckDetailsToolbar(
    state: State<ScreenState>,
    upButtonClick: () -> Unit,
    shareButtonClick: (String) -> Unit,
    onVisibilityButtonClick: () -> Unit,
    editButtonClick: () -> Unit,
) {

    // Back and the deck's actions on one line, then the deck name set large with its mark behind it.
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavigationIcon(state = state, upButtonClick = upButtonClick)
            Spacer(Modifier.weight(1f))
            ToolbarActions(
                state = state,
                shareButtonClick = shareButtonClick,
                onVisibilityButtonClick = onVisibilityButtonClick,
                editButtonClick = editButtonClick
            )
        }
        ToolbarTitle(state)
    }

}

@Composable
fun NavigationIcon(
    state: State<ScreenState>,
    upButtonClick: () -> Unit
) {
    val loadedState = remember {
        derivedStateOf { state.value.let { it as? ScreenState.Loaded } }
    }.value

    when {
        loadedState != null && loadedState.isSelectionModeEnabled.value -> {
            ToolbarAction(Icons.Default.Close, onClick = { loadedState.isSelectionModeEnabled.value = false })
        }

        else -> {
            CourseBackButton(upButtonClick)
        }
    }
}

private sealed interface ToolbarTitleData {
    object Loading : ToolbarTitleData
    data class Default(val title: String) : ToolbarTitleData
    data class Selection(val count: Int) : ToolbarTitleData
}

@Composable
private fun ToolbarTitle(state: State<ScreenState>) {
    val toolbarTitleData: ToolbarTitleData by remember {
        derivedStateOf {
            state.value.let { it as? ScreenState.Loaded }
                ?.let { loadedState ->
                    if (loadedState.isSelectionModeEnabled.value) {
                        ToolbarTitleData.Selection(
                            count = loadedState.visibleDataState.value
                                .items.count { it.selected.value }
                        )
                    } else {
                        ToolbarTitleData.Default(loadedState.title)
                    }
                }
                ?: ToolbarTitleData.Loading
        }
    }

    when (val data = toolbarTitleData) {
        ToolbarTitleData.Loading -> {}
        is ToolbarTitleData.Default -> {
            EditorialHeader(
                title = data.title,
                glyph = deckGlyph(data.title),
                eyebrow = "Deck",
                topPadding = 0.dp
            )
        }

        is ToolbarTitleData.Selection -> {
            EditorialHeader(
                title = resolveString { deckDetails.multiselectTitle(data.count) },
                glyph = "選",
                eyebrow = "Pick what to practise",
                topPadding = 0.dp
            )
        }
    }
}

private sealed interface DisplayingToolbarActions {
    data class Default(
        val showVisibilityButton: Boolean,
        val sharableDeckData: String?
    ) : DisplayingToolbarActions

    object Nothing : DisplayingToolbarActions
    data class Selection(val items: List<DeckDetailsListItem>) : DisplayingToolbarActions
}

@Composable
private fun ToolbarActions(
    state: State<ScreenState>,
    shareButtonClick: (String) -> Unit,
    onVisibilityButtonClick: () -> Unit,
    editButtonClick: () -> Unit,
) {

    val startSelection = {
        (state.value as? ScreenState.Loaded)?.isSelectionModeEnabled?.value = true
    }

    val selectableDataState: DisplayingToolbarActions by remember {
        derivedStateOf {
            val loadedState = state.value.let { it as? ScreenState.Loaded }
            when (
                loadedState?.isSelectionModeEnabled?.value
            ) {
                true -> DisplayingToolbarActions.Selection(
                    items = loadedState.visibleDataState.value.items
                )

                false -> DisplayingToolbarActions.Default(
                    showVisibilityButton = loadedState is ScreenState.Loaded.Letters,
                    sharableDeckData = loadedState.let { it as? ScreenState.Loaded.Letters }
                        ?.sharableDeckData
                )

                null -> DisplayingToolbarActions.Nothing
            }
        }
    }

    AnimatedContent(
        targetState = selectableDataState,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        contentAlignment = Alignment.CenterEnd,
        modifier = Modifier
    ) {
        Row {
            when (it) {
                DisplayingToolbarActions.Nothing -> {
                    Box(Modifier.width(200.dp))
                }

                is DisplayingToolbarActions.Default -> {
                    if (it.sharableDeckData != null) {
                        ToolbarAction(Icons.Default.Share, onClick = { shareButtonClick(it.sharableDeckData) })
                    }
                    if (it.showVisibilityButton) {
                        ToolbarAction(Icons.Default.Visibility, onClick = onVisibilityButtonClick)
                    }
                    // Picking cards to practise; a long press on a card starts it too.
                    ToolbarAction(Icons.Rounded.Checklist, onClick = startSelection)
                    ToolbarAction(Icons.Default.Edit, onClick = editButtonClick)
                }

                is DisplayingToolbarActions.Selection -> {
                    ToolbarAction(ExtraIcons.DeselectAll, onClick = { it.items.forEach { it.selected.value = false } })
                    ToolbarAction(ExtraIcons.SelectAll, onClick = { it.items.forEach { it.selected.value = true } })
                }
            }
        }
    }
}

/** A toolbar action as a quiet rounded square like the back button: neutral, the icon in the page's text colour. */
@Composable
private fun ToolbarAction(icon: ImageVector, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Box(
        // A plain 44dp tile, flat and borderless, with a small gap between them.
        modifier = Modifier.padding(horizontal = 3.dp).size(44.dp).clip(RoundedCornerShape(14.dp))
            .background(plainCardColor())
            .clickable { haptic(Haptic.Tick); onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onBackground
        )
    }
}
