package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search

import androidx.compose.runtime.Composable
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.feedback.FeedbackScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.feedback.FeedbackTopic
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.ui.SearchScreenUI
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenData
import com.arkhins.nihonjo.presentation.screen.main.screen.info.toInfoScreenData

/**
 * The dictionary. [showHeader] adds its own "Dictionary" title; leave it off where the page
 * around it already has one (the Library tab).
 */
@Composable
fun SearchScreen(
    mainNavigationState: MainNavigationState,
    showHeader: Boolean = false,
    viewModel: SearchScreenContract.ViewModel = getMultiplatformViewModel()
) {

    SearchScreenUI(
        state = viewModel.state,
        radicalsState = viewModel.radicalsState,
        home = viewModel.home,
        showHeader = showHeader,
        onSubmitInput = { viewModel.search(it) },
        onShowLevel = { viewModel.showLevel(it) },
        onRememberSearch = { viewModel.rememberSearch(it) },
        onClearRecentSearches = { viewModel.clearRecentSearches() },
        onRadicalsSectionExpanded = { viewModel.loadRadicalsData() },
        onRadicalsSelected = { viewModel.radicalsSearch(it) },
        onCharacterClick = {
            val screenData = InfoScreenData.Letter(it)
            mainNavigationState.navigate(MainDestination.Info(screenData))
        },
        onWordClick = {
            val screenData = it.toInfoScreenData()
            mainNavigationState.navigate(MainDestination.Info(screenData))
        },
        onScrolledToEnd = { viewModel.loadMoreWords() },
        onWordFeedback = {
            val feedbackTopic = FeedbackTopic.Expression(it.id, FeedbackScreen.Search)
            val destination = MainDestination.Feedback(feedbackTopic)
            mainNavigationState.navigate(destination)
        },
        drawState = viewModel.drawState,
        onDrawStrokes = { viewModel.drawSearch(it) }
    )

}
