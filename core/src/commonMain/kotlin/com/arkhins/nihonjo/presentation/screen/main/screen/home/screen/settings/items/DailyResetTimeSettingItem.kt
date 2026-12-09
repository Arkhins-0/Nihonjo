package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.material3.TimePickerDefaults
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.SheetButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.datetime.LocalTime
import kotlinx.datetime.format
import org.jetbrains.compose.resources.stringResource
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.common.CommonTimeFormat
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsTextButton
import com.arkhins.nihonjo.setting_daily_reset_time_item

class DailyResetTimeSettingItem(
    private val appPreferences: PreferencesContract.AppPreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var dailyResetTime: MutableState<LocalTime>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        dailyResetTime = mutableStateOf(
            value = appPreferences.dailyResetTime.get()
        )
        appPreferences.dailyResetTime.onModified
            .onEach { if (dailyResetTime.value != it) dailyResetTime.value = it }
            .launchIn(coroutineScope)
        snapshotFlow { dailyResetTime.value }
            .drop(1)
            .onEach { appPreferences.dailyResetTime.set(it) }
            .launchIn(coroutineScope)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun content(mainNavigationState: MainNavigationState) {

        var showPicker by remember { mutableStateOf(false) }
        val value = dailyResetTime.value

        SettingsTextButton(
            title = stringResource(Res.string.setting_daily_reset_time_item),
            subtitle = "When a new study day begins",
            glyph = "時",
            value = value.format(CommonTimeFormat),
            onClick = { showPicker = true }
        )


        if (showPicker) {
            val timePickerState = rememberTimePickerState(
                initialHour = value.hour,
                initialMinute = value.minute,
                is24Hour = true
            )

            TimePickerDialog(
                onDismissRequest = { showPicker = false },
                onConfirm = {
                    val time = LocalTime(timePickerState.hour, timePickerState.minute)
                    dailyResetTime.value = time
                    showPicker = false
                },
                state = timePickerState
            )
        }

    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun TimePickerDialog(
        onDismissRequest: () -> Unit,
        onConfirm: () -> Unit,
        state: TimePickerState
    ) {
        MultiplatformDialog(
            onDismissRequest = onDismissRequest,
            // The setting's teal tile beside the title, as on its row.
            title = {
                SettingsDialogTitle("時", stringResource(Res.string.setting_daily_reset_time_item))
            },
            content = {
                Text(
                    text = "When a new study day begins",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                // The focused box's border and cursor use the theme's primary colour: teal here too.
                MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = StudyTint.Skill.color)) {
                TimeInput(
                    state = state,
                    // The hour and minute boxes in the settings teal.
                    colors = TimePickerDefaults.colors(
                        timeSelectorSelectedContainerColor = StudyTint.Skill.soft,
                        timeSelectorSelectedContentColor = StudyTint.Skill.color,
                        periodSelectorSelectedContainerColor = StudyTint.Skill.soft,
                        periodSelectorSelectedContentColor = StudyTint.Skill.color,
                        timeSelectorUnselectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        periodSelectorBorderColor = StudyTint.Skill.color.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                }
            },
            buttons = {
                SheetButton(false, onClick = onDismissRequest) {
                    Text(resolveString { settings.pickerDialogCancel })
                }
                SheetButton(true, onClick = onConfirm) {
                    Text(resolveString { settings.pickerDialogApply })
                }
            }
        )
    }
}
