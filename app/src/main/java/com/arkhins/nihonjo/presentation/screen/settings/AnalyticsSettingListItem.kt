package com.arkhins.nihonjo.presentation.screen.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import com.arkhins.nihonjo.core.analytics.AnalyticsManager
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsSwitchRow

/** Settings switch for usage analytics and crash reports. */
class AnalyticsSettingListItem(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val analyticsManager: AnalyticsManager
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var enabled: MutableState<Boolean>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        enabled = mutableStateOf(appPreferences.analyticsEnabled.get())
        snapshotFlow { enabled.value }
            .drop(1)
            .onEach { value ->
                appPreferences.analyticsEnabled.set(value)
                analyticsManager.setAnalyticsEnabled(value)
                analyticsManager.sendEvent("analytics_toggled") {
                    put("analytics_enabled", value)
                }
            }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        val strings = resolveString { settings }
        val value = enabled.value
        SettingsSwitchRow(
            title = strings.analyticsTitle,
            message = strings.analyticsMessage,
            isEnabled = value,
            onToggled = { enabled.value = !value }
        )
    }

}
