package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesWritingHintMode
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsTextButton

/**
 * Writing practice: whether a character's strokes are shown to trace before it is written
 * from memory. The course starts its writing sessions without the options page, so this is
 * where the choice is made. Each tap moves to the next choice.
 */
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
        // The choice in a word or two beside the chevron, and what it means under the title.
        val (choice, detail) = when (mode.value) {
            PreferencesWritingHintMode.OnlyNew -> "New only" to
                    "A new kanji is traced first, then written from memory. Reviews are from memory."
            PreferencesWritingHintMode.All -> "Trace all" to
                    "Every kanji is traced first, then written from memory."
            PreferencesWritingHintMode.None -> "From memory" to
                    "No strokes to trace, also for new kanji."
        }
        SettingsTextButton(
            title = "Writing practice",
            subtitle = "$detail Tap to change.",
            glyph = "書",
            value = choice,
            onClick = {
                val all = PreferencesWritingHintMode.entries
                mode.value = all[(mode.value.ordinal + 1) % all.size]
            }
        )
    }

}
