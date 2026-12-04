package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.presentation.common.haptics.AppHaptics
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsSwitchRow

/** Vibration on touch: the small taps felt on choices, answers and buttons. */
class HapticsSettingItem(private val haptics: AppHaptics) : SettingsScreenContract.ListItem {

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        val scope = rememberCoroutineScope()
        val enabled = haptics.enabled.collectAsState().value
        SettingsSwitchRow(
            title = "Vibration on touch",
            message = if (enabled) "A light tap on choices, answers and buttons" else "No vibration",
            isEnabled = enabled,
            onToggled = { scope.launch { haptics.setEnabled(!enabled) } },
            glyph = "触"
        )
    }

}
