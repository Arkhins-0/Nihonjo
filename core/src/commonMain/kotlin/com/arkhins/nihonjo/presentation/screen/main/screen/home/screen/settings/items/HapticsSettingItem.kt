package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import com.arkhins.nihonjo.presentation.common.haptics.AppHaptics
import com.arkhins.nihonjo.presentation.common.haptics.HapticMoment
import com.arkhins.nihonjo.presentation.common.haptics.HapticStrength
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsTextButton

/** Vibration on touch: opens the Vibration page (strength, and which moments vibrate). */
class HapticsSettingItem(private val haptics: AppHaptics) : SettingsScreenContract.ListItem {

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        val strength = haptics.strength.collectAsState().value
        val momentsOff = haptics.momentsOff.collectAsState().value
        val all = HapticMoment.entries.size
        SettingsTextButton(
            title = "Vibration on touch",
            subtitle = when {
                strength == HapticStrength.Off -> "No vibration"
                momentsOff.isEmpty() -> "How strong it is, and which moments vibrate"
                else -> "${all - momentsOff.size} of $all moments vibrate"
            },
            glyph = "振",
            value = strength.label,
            onClick = { mainNavigationState.navigate(MainDestination.Haptics) }
        )
    }

}
