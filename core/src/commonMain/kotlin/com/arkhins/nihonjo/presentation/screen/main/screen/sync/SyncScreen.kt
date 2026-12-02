package com.arkhins.nihonjo.presentation.screen.main.screen.sync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState

@Composable
fun SyncScreen(
    mainNavigationState: MainNavigationState,
    viewModel: SyncScreenContract.ViewModel = getMultiplatformViewModel()
) {

    SyncScreenUI(
        state = viewModel.state.collectAsState(),
        onUpClick = mainNavigationState::navigateBack,
        navigateToAccountScreen = { mainNavigationState.navigate(MainDestination.Account()) },
        sync = viewModel::sync,
        deleteState = viewModel.deleteState.collectAsState(),
        deleteCloudBackup = viewModel::deleteCloudBackup,
        deleteLocalData = viewModel::deleteLocalData,
        dismissDeleteResult = viewModel::dismissDeleteResult
    )

}