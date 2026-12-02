package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.arkhins.nihonjo.core.theme_manager.ThemeManager
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsSwitchRow

/** Bundled Noto Sans JP by default; the phone's own font when switched on. */
class SystemFontSettingItem(
    private val themeManager: ThemeManager
) : SettingsScreenContract.ListItem {

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        val useSystemFont = themeManager.useSystemFont.value
        // "Phone" reads wrong on a computer, so the wording says "device".
        SettingsSwitchRow(
            title = "Use device font",
            message = if (useSystemFont) "Your device's own font" else "Noto Sans JP, built into Nihonjo",
            isEnabled = useSystemFont,
            onToggled = { themeManager.changeUseSystemFont(!useSystemFont) }
        )
    }

}
