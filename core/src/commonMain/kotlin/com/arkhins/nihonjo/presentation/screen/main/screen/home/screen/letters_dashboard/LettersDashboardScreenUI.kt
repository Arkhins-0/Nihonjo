package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import com.arkhins.nihonjo.presentation.common.theme.snapSizeTransform
import com.arkhins.nihonjo.presentation.common.ui.FancyLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.DeckListContent
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.LetterDeckDashboardItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard.LettersDashboardScreenContract.ScreenState

/** Every kanji deck, each opening its deck page, and a new deck at the end. */
@Composable
fun LettersDashboardScreenUI(
    state: State<ScreenState>,
    navigateToDeckDetails: (LetterDeckDashboardItem) -> Unit,
    navigateToDeckPicker: () -> Unit
) {
    AnimatedContent(
        targetState = state.value,
        transitionSpec = { fadeIn() togetherWith fadeOut() using snapSizeTransform() },
    ) { screenState ->
        when (screenState) {
            ScreenState.Loading -> FancyLoading(Modifier.fillMaxSize().wrapContentSize())
            is ScreenState.Loaded -> DeckListContent(
                listState = screenState.listState,
                practiceTypes = screenState.practiceTypeItems,
                selected = screenState.selectedPracticeTypeItem,
                isKanji = true,
                onOpen = { navigateToDeckDetails(it as LetterDeckDashboardItem) },
                onNewDeck = navigateToDeckPicker
            )
        }
    }
}
