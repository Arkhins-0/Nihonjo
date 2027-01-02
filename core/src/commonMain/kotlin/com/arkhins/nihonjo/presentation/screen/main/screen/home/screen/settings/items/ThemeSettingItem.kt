package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.theme_manager.ThemeManager
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesTheme
import com.arkhins.nihonjo.presentation.common.resources.string.StringResolveScope
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsTextButton
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.DisplayableEnum

enum class DisplayableTheme(
    val prefType: PreferencesTheme,
    override val titleResolver: StringResolveScope<String>
) : DisplayableEnum {

    System(PreferencesTheme.System, { settings.themeSystem }),
    Light(PreferencesTheme.Light, { settings.themeLight }),
    Dark(PreferencesTheme.Dark, { settings.themeDark }),
    Amoled(PreferencesTheme.Amoled, { settings.themeAmoled });

    companion object {
        fun from(prefType: PreferencesTheme): DisplayableTheme =
            entries.first { it.prefType == prefType }
    }

}

class ThemeSettingItem(
    private val themeManager: ThemeManager
) : SettingsScreenContract.ListItem {

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {

        val coroutineScope = rememberCoroutineScope()
        var showPicker by rememberSaveable { mutableStateOf(false) }

        val currentTheme = DisplayableTheme.from(themeManager.currentTheme.value)

        SettingsTextButton(
            title = resolveString { settings.themeTitle },
            subtitle = when (currentTheme) {
                DisplayableTheme.System -> "Light or dark, as your device is set"
                DisplayableTheme.Light -> "Always light"
                DisplayableTheme.Dark -> "Always dark"
                DisplayableTheme.Amoled -> "Pure black, easy on OLED screens"
            },
            glyph = "色",
            value = resolveString(currentTheme.titleResolver),
            onClick = { showPicker = true }
        )

        if (showPicker) {
            SettingsTintPickerDialog(
                onDismissRequest = { showPicker = false },
                title = resolveString { settings.themeTitle },
                glyph = "色",
                options = DisplayableTheme.entries,
                defaultSelected = currentTheme,
                onSelected = { coroutineScope.launch { themeManager.changeTheme(it.prefType) } }
            )
        }

    }

}