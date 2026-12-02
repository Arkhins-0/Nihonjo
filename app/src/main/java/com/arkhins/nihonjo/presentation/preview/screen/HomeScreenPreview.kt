package com.arkhins.nihonjo.presentation.preview.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import com.arkhins.nihonjo.presentation.common.theme.AppTheme
import com.arkhins.nihonjo.presentation.screen.main.screen.home.HomeScreenTab
import com.arkhins.nihonjo.presentation.screen.main.screen.home.HomeScreenUI
import com.arkhins.nihonjo.presentation.screen.main.screen.home.SyncIconIndicator
import com.arkhins.nihonjo.presentation.screen.main.screen.home.SyncIconState

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun HomeScreenPreview(
    content: @Composable () -> Unit = { }
) {
    AppTheme {
        HomeScreenUI(
            availableTabs = HomeScreenTab.entries,
            syncIconState = rememberUpdatedState(
                SyncIconState(
                    loading = true,
                    indicator = SyncIconIndicator.Disabled
                )
            ),
            selectedTabState = HomeScreenTab.entries.first().run { rememberUpdatedState(this) },
            onTabSelected = {},
            onSyncButtonClick = {},
            screenTabContent = { content() }
        )
    }
}

@Preview(showSystemUi = true, device = Devices.PIXEL_C)
@Composable
private fun TabletPreview() {
    HomeScreenPreview()
}