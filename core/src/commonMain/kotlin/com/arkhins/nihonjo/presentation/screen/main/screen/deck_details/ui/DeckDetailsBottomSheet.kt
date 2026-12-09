package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.ui

import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.softCard
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import com.arkhins.nihonjo.core.srs.SrsItemStatus
import com.arkhins.nihonjo.presentation.common.AppDropdownMenu
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.copyCentered
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.DeckDetailsCharacterBox
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.DeckDetailsScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsVisibleData
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.toColor

private sealed interface SheetContentState {

    object Loading : SheetContentState

    object NothingSelected : SheetContentState

    data class Loaded(
        val practiceType: ScreenLetterPracticeType,
        val group: DeckDetailsListItem.Group,
    ) : SheetContentState

}

@Composable
private fun State<ScreenState>.toSheetContentState(): State<SheetContentState> {
    return remember {
        derivedStateOf {
            val screenState = value.let { it as? ScreenState.Loaded.Letters }
                ?: return@derivedStateOf SheetContentState.Loading

            val visibleData = screenState.visibleDataState.value
            if (visibleData !is DeckDetailsVisibleData.Groups)
                return@derivedStateOf SheetContentState.Loading

            SheetContentState.Loaded(
                practiceType = screenState.configuration.value.practiceType,
                group = visibleData.selectedItem.value
                    ?: return@derivedStateOf SheetContentState.NothingSelected
            )

        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeckDetailsBottomSheet(
    state: State<ScreenState>,
    onCharacterClick: (String) -> Unit,
    onStudyClick: (DeckDetailsListItem.Group) -> Unit,
    onDismissRequest: suspend () -> Unit,
) {

    val sheetContentState = state.toSheetContentState()
    SheetVisibilityAutoToggleLaunchedEffect(sheetContentState, onDismissRequest)

    Column(
        modifier = Modifier.animateContentSize(tween(100, easing = LinearEasing))
    ) {

        // The same short handle as the app's other sheets.
        BottomSheetDefaults.DragHandle(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            color = MaterialTheme.colorScheme.primary,
            width = 32.dp,
            height = 4.dp
        )

        when (val currentState = sheetContentState.value) {
            SheetContentState.Loading,
            SheetContentState.NothingSelected -> {
                CircularProgressIndicator(
                    color = StudyTint.Kanji.color,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .wrapContentSize()
                )
            }

            is SheetContentState.Loaded -> {
                PracticeGroupDetails(
                    practiceType = currentState.practiceType,
                    group = currentState.group,
                    onCharacterClick = onCharacterClick,
                    onStartClick = { onStudyClick(currentState.group) }
                )
            }
        }
    }

}


/** One group of a deck: its name and state, when it was reviewed, its characters, then start. */
@Composable
private fun PracticeGroupDetails(
    practiceType: ScreenLetterPracticeType,
    group: DeckDetailsListItem.Group,
    onCharacterClick: (String) -> Unit = {},
    onStartClick: () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = resolveString { deckDetails.detailsGroupTitle(group.index) },
                fontSize = 30.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false)
            )
            LetterGroupSrsIndicator(group.summary.state)
        }

        // When the group was first and last reviewed, on a soft kanji-red card.
        Column(
            modifier = Modifier.padding(horizontal = EditorialMargin).fillMaxWidth()
                .softCard(StudyTint.Kanji, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            listOf(
                resolveString { deckDetails.firstTimeReviewMessage(group.summary.firstReviewDate) },
                resolveString { deckDetails.lastTimeReviewMessage(group.summary.lastReviewDate) }
            ).forEach {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            item { Spacer(Modifier.width(EditorialMargin - 10.dp)) }

            items(group.items) {

                val srsStatus = it.summaryMap.getValue(practiceType).srsItemStatus

                DeckDetailsCharacterBox(
                    character = it.character,
                    srsStatus = srsStatus,
                    constraintOrientation = Orientation.Vertical,
                    onClick = { onCharacterClick(it.character) }
                )

            }

            item { Spacer(Modifier.width(EditorialMargin - 10.dp)) }

        }

        EditorialStartButton(
            title = resolveString { deckDetails.groupDetailsButton },
            detail = "${group.items.size} cards · " + when (practiceType) {
                ScreenLetterPracticeType.Writing -> "writing"
                ScreenLetterPracticeType.Reading -> "reading"
            },
            onClick = onStartClick
        )

    }

}

/** The group's state as a coloured chip with its name; tap for nothing, it says it all. */
@Composable
private fun LetterGroupSrsIndicator(state: SrsItemStatus) {

    val color = state.toColor(newColor = MaterialTheme.extraColorScheme.new)
    val label = resolveString {
        when (state) {
            SrsItemStatus.Done -> reviewStateDone
            SrsItemStatus.Review -> reviewStateDue
            SrsItemStatus.New -> reviewStateNew
        }
    }

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.3f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }

}

@Composable
private fun SheetVisibilityAutoToggleLaunchedEffect(
    state: State<SheetContentState>,
    onDismissRequest: suspend () -> Unit,
) {
    LaunchedEffect(Unit) {
        snapshotFlow { state.value }
            .filterIsInstance<SheetContentState.NothingSelected>()
            .collectLatest { onDismissRequest() }
    }
}
