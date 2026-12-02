package com.arkhins.nihonjo.presentation.preview.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.arkhins.nihonjo.presentation.common.theme.AppTheme
import com.arkhins.nihonjo.presentation.screen.main.screen.about.AboutScreenUI

@Preview
@Composable
private fun Preview() {
    AppTheme {
        AboutScreenUI(
            onUpButtonClick = {},
            openLink = {}
        )
    }
}