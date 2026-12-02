package com.arkhins.nihonjo.presentation.screen.main.screen.daily_limit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState


@Composable
fun DailyLimitScreen(
    mainNavigationState: MainNavigationState,
    viewModel: DailyLimitScreenContract.ViewModel = getMultiplatformViewModel()
) {

    DailyLimitScreenUI(
        state = viewModel.state.collectAsState(),
        navigateBack = { mainNavigationState.navigateBack() },
        saveChanges = { viewModel.saveChanges() }
    )

}
