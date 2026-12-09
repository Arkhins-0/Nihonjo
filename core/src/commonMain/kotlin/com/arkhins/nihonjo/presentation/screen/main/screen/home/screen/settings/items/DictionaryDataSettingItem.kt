package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.app_data.DictionaryUpdater
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsSwitchRow

/**
 * New dictionaries download on Wi-Fi only, unless this is on. Device-only, like vibration:
 * one phone may be on a small data plan and another not.
 */
class DictionaryDataSettingItem(
    private val dictionaryUpdater: DictionaryUpdater
) : SettingsScreenContract.ListItem {

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        if (!dictionaryUpdater.canUpdate) return
        val scope = rememberCoroutineScope()
        var allowed by remember { mutableStateOf<Boolean?>(null) }
        LaunchedEffect(Unit) { allowed = dictionaryUpdater.allowsMobileData() }
        val current = allowed ?: return

        SettingsSwitchRow(
            title = "Dictionary on mobile data",
            message = if (current) "New dictionaries download on Wi-Fi or mobile data"
            else "New dictionaries download on Wi-Fi only",
            isEnabled = current,
            glyph = "辞",
            onToggled = {
                val next = !current
                allowed = next
                scope.launch {
                    dictionaryUpdater.setAllowMobileData(next)
                    // Checks at once if a check was skipped for being off Wi-Fi; still once a day.
                    if (next) dictionaryUpdater.check(force = false)
                }
            }
        )
    }

}
