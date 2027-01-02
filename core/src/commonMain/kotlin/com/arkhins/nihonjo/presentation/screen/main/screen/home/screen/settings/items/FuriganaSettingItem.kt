package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.DisplayableEnum
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.common.resources.string.StringResolveScope
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsTextButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

enum class DisplayableFuriganaMode(
    val prefValue: String,
    override val titleResolver: StringResolveScope<String>
) : DisplayableEnum {

    Known("known", { "Learned kanji" }),
    Always("always", { "Every kanji" }),
    Never("never", { "Never" });

    companion object {
        fun from(value: String): DisplayableFuriganaMode = entries.firstOrNull { it.prefValue == value } ?: Known
    }
}

/** Readings over kanji in lessons and reading: always, only over kanji not met yet, or never. */
class FuriganaSettingItem(
    private val appPreferences: PreferencesContract.AppPreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var mode: MutableState<DisplayableFuriganaMode>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        mode = mutableStateOf(DisplayableFuriganaMode.from(appPreferences.furiganaMode.get()))
        snapshotFlow { mode.value }
            .drop(1)
            .onEach { appPreferences.furiganaMode.set(it.prefValue) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        var showPicker by rememberSaveable { mutableStateOf(false) }
        SettingsTextButton(
            title = "Readings over kanji",
            subtitle = furiganaDetail(mode.value),
            glyph = "読",
            value = resolveString(mode.value.titleResolver),
            onClick = { showPicker = true }
        )
        if (showPicker) {
            SettingsTintPickerDialog(
                onDismissRequest = { showPicker = false },
                title = "Readings over kanji",
                glyph = "読",
                options = DisplayableFuriganaMode.entries,
                defaultSelected = mode.value,
                onSelected = { mode.value = it },
                detailOf = { furiganaDetail(it) }
            )
        }
    }
}

/** What each choice does, under its name in the picker and on the row. */
private fun furiganaDetail(mode: DisplayableFuriganaMode): String = when (mode) {
    DisplayableFuriganaMode.Known -> "Words with a kanji you haven't learned are in kana; readings show over the rest"
    DisplayableFuriganaMode.Always -> "Every word in its kanji, with the reading over it"
    DisplayableFuriganaMode.Never -> "No readings: you read every kanji yourself"
}
