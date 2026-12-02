package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime
import com.arkhins.nihonjo.core.notification.IosReminderScheduler
import com.arkhins.nihonjo.core.notification.ReminderNotificationConfiguration
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState

/** The reminder row in You > Preferences on iOS, with the same dialog as on Android. */
class IosReminderSettingListItem(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val scheduler: IosReminderScheduler
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var configuration: MutableState<ReminderNotificationConfiguration>
    private lateinit var scope: CoroutineScope
    private val permissionDenied = mutableStateOf(false)

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        scope = coroutineScope
        configuration = mutableStateOf(
            ReminderNotificationConfiguration(
                enabled = appPreferences.reminderEnabled.get(),
                time = appPreferences.reminderTime.get()
            )
        )
    }

    private fun apply(value: ReminderNotificationConfiguration) {
        scope.launch {
            // Turning it on asks iOS for permission first; if refused, it stays off.
            val enabled = value.enabled && scheduler.requestPermission()
            permissionDenied.value = value.enabled && !enabled

            val saved = value.copy(enabled = enabled)
            appPreferences.reminderEnabled.set(saved.enabled)
            appPreferences.reminderTime.set(saved.time)
            if (saved.enabled) scheduler.schedule(saved.time) else scheduler.unschedule()
            configuration.value = saved
        }
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        var showDialog by remember { mutableStateOf(false) }
        val current = configuration.value
        val strings = resolveString { settings }

        if (showDialog) {
            ReminderDialog(
                configuration = current,
                onDismissRequest = { showDialog = false },
                onChanged = {
                    apply(it)
                    showDialog = false
                }
            )
        }

        SettingsTextButton(
            title = strings.reminderTitle,
            subtitle = when {
                permissionDenied.value -> "Off · allow notifications for Nihonjo in the iOS Settings app"
                else -> listOf(
                    if (current.enabled) strings.reminderEnabled else strings.reminderDisabled,
                    current.time.formatted()
                ).joinToString()
            },
            onClick = { showDialog = true }
        )
    }

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderDialog(
    configuration: ReminderNotificationConfiguration,
    onDismissRequest: () -> Unit,
    onChanged: (ReminderNotificationConfiguration) -> Unit
) {
    val strings = resolveString { reminderDialog }
    var enabled by remember { mutableStateOf(configuration.enabled) }
    val timePickerState = rememberTimePickerState(
        initialHour = configuration.time.hour,
        initialMinute = configuration.time.minute,
        is24Hour = true
    )

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(strings.title) },
        content = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(strings.enabledLabel, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }
            TimeInput(state = timePickerState)
        },
        buttons = {
            TextButton(onDismissRequest) { Text(strings.cancelButton) }
            TextButton(
                onClick = {
                    onChanged(
                        ReminderNotificationConfiguration(
                            enabled = enabled,
                            time = LocalTime(timePickerState.hour, timePickerState.minute)
                        )
                    )
                }
            ) { Text(strings.applyButton) }
        }
    )
}

private fun LocalTime.formatted(): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
