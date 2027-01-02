package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel

@Composable
fun StatsScreen(
    viewModel: StatsScreenContract.ViewModel = getMultiplatformViewModel(),
    title: @Composable () -> Unit = {},
    header: @Composable () -> Unit = {}
) {

    StatsScreenUI(state = viewModel.state.collectAsState(), title = title, header = header)

}
