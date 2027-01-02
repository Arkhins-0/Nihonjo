package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesDefaultHomeTab
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.SheetButton
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.resources.string.StringResolveScope
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsTextButton
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.settingsTint
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.DisplayableEnum
import kotlin.enums.EnumEntries

enum class DisplayableDefaultHomeTab(
    val prefType: PreferencesDefaultHomeTab,
    override val titleResolver: StringResolveScope<String>
) : DisplayableEnum {

    GeneralDashboard(PreferencesDefaultHomeTab.GeneralDashboard, { "Study" }),
    Letters(PreferencesDefaultHomeTab.Letters, { "Library" });

    companion object {
        fun from(prefType: PreferencesDefaultHomeTab): DisplayableDefaultHomeTab =
            entries.firstOrNull { it.prefType == prefType } ?: Letters
    }

}

class DefaultHomeTabSettingItem(
    private val appPreferences: PreferencesContract.AppPreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var configuration: MutableState<DisplayableDefaultHomeTab>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        configuration = mutableStateOf(
            DisplayableDefaultHomeTab.from(appPreferences.defaultHomeTab.get())
        )

        snapshotFlow { configuration.value }
            .drop(1)
            .map { it.prefType }
            .onEach { appPreferences.defaultHomeTab.set(it) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {

        val label = resolveString { settings.defaultTab }
        var showPicker by rememberSaveable { mutableStateOf(false) }

        SettingsTextButton(
            title = label,
            subtitle = "The tab Nihonjo opens on",
            glyph = "家",
            value = resolveString(configuration.value.titleResolver),
            onClick = { showPicker = true }
        )

        if (showPicker) {
            SettingsTintPickerDialog(
                onDismissRequest = { showPicker = false },
                title = label,
                glyph = "家",
                options = DisplayableDefaultHomeTab.entries,
                defaultSelected = configuration.value,
                onSelected = { configuration.value = it }
            )
        }

    }

}

/** A settings colour faintly over the page, like [com.arkhins.nihonjo.presentation.common.editorial.StudyTint.soft]. */
@Composable
internal fun settingsSoft(color: Color): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return color.copy(alpha = if (dark) 0.2f else 0.13f).compositeOver(MaterialTheme.colorScheme.surface)
}

/** A settings dialog's title: the setting's own kanji tile in its colour, then the title. */
@Composable
internal fun SettingsDialogTitle(glyph: String, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlyphTile(glyph, settingsTint(glyph), 40.dp, fontSize = 19.sp)
        Text(title)
    }
}

/**
 * A settings choice in a pull-up: one soft row per option in the setting's own colour (the
 * colour of its tile, from [glyph]); the picked one filled soft with a solid tick, the others plain.
 * Apply keeps the choice, Cancel leaves it.
 */
@Composable
internal fun <T> SettingsTintPickerDialog(
    onDismissRequest: () -> Unit,
    title: String,
    glyph: String,
    options: EnumEntries<T>,
    defaultSelected: T,
    onSelected: (T) -> Unit,
    /** A quiet line under an option's name, when it needs one. */
    detailOf: ((T) -> String?)? = null,
    /** One plain line over the options, when the setting needs explaining. */
    note: String? = null
) where T : DisplayableEnum, T : Enum<T> {

    var selected by remember { mutableStateOf(defaultSelected) }
    val color = settingsTint(glyph)
    val soft = settingsSoft(color)
    val haptic = rememberHaptic()

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = { SettingsDialogTitle(glyph, title) },
        content = {
            note?.let { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            options.forEach {
                val picked = selected == it
                val shape = RoundedCornerShape(18.dp)
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(shape)
                        .background(if (picked) soft else com.arkhins.nihonjo.presentation.common.editorial.plainCardColor())
                        .clickable { haptic(Haptic.Tick); selected = it }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = resolveString(it.titleResolver),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (picked) FontWeight.Bold else FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        detailOf?.invoke(it)?.let { detail ->
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (picked) {
                        Box(
                            Modifier.size(24.dp).clip(CircleShape).background(color),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.Check, null, Modifier.size(15.dp), Color.White) }
                    } else {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest))
                    }
                }
            }
        },
        buttons = {
            SheetButton(false, onDismissRequest) {
                Text(resolveString { settings.pickerDialogCancel })
            }
            SheetButton(
                true,
                onClick = {
                    onSelected(selected)
                    onDismissRequest()
                }
            ) { Text(resolveString { settings.pickerDialogApply }) }
        }
    )

}
