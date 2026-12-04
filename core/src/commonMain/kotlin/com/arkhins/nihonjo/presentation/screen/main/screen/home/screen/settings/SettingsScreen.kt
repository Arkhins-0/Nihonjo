package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.feedback.FeedbackTopic

@Composable
fun SettingsScreen(
    mainNavigationState: MainNavigationState,
    viewModel: SettingsScreenContract.ViewModel = getMultiplatformViewModel()
) {

    SettingsScreenUI(
        state = viewModel.state.collectAsState(),
        onBackupButtonClick = {
            mainNavigationState.navigate(MainDestination.Backup)
        },
        onAccountButtonClick = {
            mainNavigationState.navigate(MainDestination.Account())
        },
        onSyncButtonClick = {
            mainNavigationState.navigate(MainDestination.Sync)
        },
        onFeedbackButtonClick = {
            mainNavigationState.navigate(MainDestination.Feedback(FeedbackTopic.General))
        },
        onAboutButtonClick = {
            mainNavigationState.navigate(MainDestination.About)
        },
        loadedContent = { screenState ->
            SettingsGroup { screenState.items.forEach { it.content(mainNavigationState) } }
        }
    )

}