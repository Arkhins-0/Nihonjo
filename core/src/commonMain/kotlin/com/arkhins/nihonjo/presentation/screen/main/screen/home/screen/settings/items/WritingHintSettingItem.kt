package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesWritingHintMode
import com.arkhins.nihonjo.presentation.common.resources.string.StringResolveScope
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsTextButton
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.DisplayableEnum

/** The writing hint choices as picker options, with what each one does. */
enum class DisplayableWritingHint(
    val prefType: PreferencesWritingHintMode,
    val detail: String,
    override val titleResolver: StringResolveScope<String>
) : DisplayableEnum {

    OnlyNew(
        PreferencesWritingHintMode.OnlyNew,
        "A new kanji is traced first, then written from memory. Reviews are from memory.",
        { "New only" }
    ),
    All(
        PreferencesWritingHintMode.All,
        "Every kanji is traced first, then written from memory.",
        { "Trace all" }
    ),
    None(
        PreferencesWritingHintMode.None,
        "No strokes to trace, not even for a new kanji.",
        { "From memory" }
    );

    companion object {
        fun from(prefType: PreferencesWritingHintMode): DisplayableWritingHint =
            entries.firstOrNull { it.prefType == prefType } ?: OnlyNew
    }

}

/** Whether a kanji's strokes are shown to trace before it is written from memory. */
class WritingHintSettingItem(
    private val practicePreferences: PreferencesContract.PracticePreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var mode: MutableState<PreferencesWritingHintMode>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        mode = mutableStateOf(practicePreferences.writingHintMode.get())
        snapshotFlow { mode.value }
            .drop(1)
            .onEach { practicePreferences.writingHintMode.set(it) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        var showPicker by rememberSaveable { mutableStateOf(false) }
        val current = DisplayableWritingHint.from(mode.value)

        SettingsTextButton(
            title = "Writing hint",
            subtitle = current.detail,
            glyph = "書",
            value = resolveString(current.titleResolver),
            onClick = { showPicker = true }
        )

        if (showPicker) {
            SettingsTintPickerDialog(
                onDismissRequest = { showPicker = false },
                title = "Writing hint",
                glyph = "書",
                options = DisplayableWritingHint.entries,
                defaultSelected = current,
                onSelected = { mode.value = it.prefType },
                detailOf = { it.detail }
            )
        }
    }

}
