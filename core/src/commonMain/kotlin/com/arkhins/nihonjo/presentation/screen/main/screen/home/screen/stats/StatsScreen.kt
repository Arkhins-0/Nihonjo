package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel

@Composable
fun StatsScreen(
    viewModel: StatsScreenContract.ViewModel = getMultiplatformViewModel(),
    title: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope.() -> Unit = {},
    header: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope.() -> Unit = {}
) {

    StatsScreenUI(state = viewModel.state.collectAsState(), title = title, header = header)

}
