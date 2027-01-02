package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.theme_manager.AccentColor
import com.arkhins.nihonjo.core.theme_manager.ThemeManager
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.SheetButton
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.color
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsRow
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract

/** Accent colour: the colour of the main button, the current tab, page kanji and progress. */
class AccentSettingItem(
    private val themeManager: ThemeManager
) : SettingsScreenContract.ListItem {

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {

        var showPicker by rememberSaveable { mutableStateOf(false) }
        val current = themeManager.accent.value

        SettingsRow(
            glyph = current.glyph,
            title = "Accent colour",
            detail = "The colour of buttons, tabs and progress",
            tint = current.color(),
            value = current.title,
            onClick = { showPicker = true }
        )

        if (showPicker) {
            AccentPickerDialog(
                current = current,
                onDismissRequest = { showPicker = false },
                onSelected = { themeManager.changeAccent(it) }
            )
        }

    }

}

/** The accents as seals, five to a row, each with its Japanese colour name. Apply keeps the choice. */
@Composable
private fun AccentPickerDialog(
    current: AccentColor,
    onDismissRequest: () -> Unit,
    onSelected: (AccentColor) -> Unit
) {
    var selected by remember { mutableStateOf(current) }
    val haptic = rememberHaptic()

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AccentSeal(selected, 40.dp, picked = false)
                Text("Accent colour")
            }
        },
        content = {
            Text(
                text = "Study colours stay the same: kanji red, words blue, grammar amber.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            AccentColor.entries.chunked(5).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.forEach { accent ->
                        Column(
                            modifier = Modifier.weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { haptic(Haptic.Tick); selected = accent }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AccentSeal(accent, 52.dp, picked = accent == selected)
                            Text(
                                text = accent.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (accent == selected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (accent == selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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

/** One accent as a seal: its colour, with the kanji of its Japanese name in white. */
@Composable
private fun AccentSeal(accent: AccentColor, size: androidx.compose.ui.unit.Dp, picked: Boolean) {
    val color = accent.color()
    val outer = RoundedCornerShape(size * 0.3f)
    Box(
        modifier = Modifier.size(size + 8.dp)
            .then(if (picked) Modifier.border(2.dp, color, RoundedCornerShape((size + 8.dp) * 0.3f)) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.size(size).clip(outer).background(color),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = accent.glyph,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.48f).sp,
                color = Color.White
            )
        }
    }
}
