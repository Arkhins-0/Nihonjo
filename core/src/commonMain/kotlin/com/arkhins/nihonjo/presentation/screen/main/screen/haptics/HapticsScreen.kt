package com.arkhins.nihonjo.presentation.screen.main.screen.haptics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.AppHaptics
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.HapticMoment
import com.arkhins.nihonjo.presentation.common.haptics.HapticStrength
import com.arkhins.nihonjo.presentation.common.haptics.rememberHapticPreview
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsGroup
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsSwitchRow

/**
 * Vibration, opened from You > Sound and alerts > Vibration: how strong it is, a few buttons to feel
 * each kind, and a switch for each moment that vibrates.
 */
@Composable
fun HapticsScreen(mainNavigationState: MainNavigationState) {
    val haptics = koinInject<AppHaptics>()
    val strength by haptics.strength.collectAsState()
    val momentsOff by haptics.momentsOff.collectAsState()
    val scope = rememberCoroutineScope()
    val preview = rememberHapticPreview()

    EditorialPage(
        title = "Vibration",
        glyph = "振",
        eyebrow = "Settings",
        onBack = { mainNavigationState.navigateBack() }
    ) {
        // The state first: how strong, and how many moments vibrate.
        val momentsOn = HapticMoment.entries.count { it !in momentsOff }
        HeroBlock(
            color = StudyTint.Words.block,
            art = "振",
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
        ) {
            BlockEyebrow("Vibration now")
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                Figure(strength.label, "strength", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 36.sp)
                Figure(
                    "$momentsOn/${HapticMoment.entries.size}", "moments on",
                    color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 36.sp
                )
            }
        }

        EditorialSection("Strength", "強さ")
        SettingsGroup {
            StrengthPicker(
                selected = strength,
                onSelected = { picked ->
                    scope.launch { haptics.setStrength(picked) }
                    // Felt at once, at the new strength.
                    preview(Haptic.Confirm, picked)
                }
            )
            FeelIt(onPlay = { preview(it, strength) }, off = strength == HapticStrength.Off)
        }

        EditorialSection("Moments", "場面")
        SettingsGroup {
            HapticMoment.entries.forEach { moment ->
                val on = moment !in momentsOff
                SettingsSwitchRow(
                    title = moment.title,
                    message = moment.detail,
                    isEnabled = on,
                    onToggled = { scope.launch { haptics.setMoment(moment, !on) } },
                    glyph = momentGlyph(moment)
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Each moment's kanji tile, coloured by the settings rows like every other setting. */
private fun momentGlyph(moment: HapticMoment): String = when (moment) {
    HapticMoment.Taps -> "触"
    HapticMoment.Answers -> "答"
    HapticMoment.Strokes -> "書"
    HapticMoment.Pages -> "頁"
    HapticMoment.Milestones -> "祝"
    HapticMoment.LeagueAndTimers -> "競"
}

/** Off, Light, Normal, Strong side by side; the picked one in the vibration row's blue. */
@Composable
private fun StrengthPicker(selected: HapticStrength, onSelected: (HapticStrength) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (selected == HapticStrength.Off) "Off: nothing vibrates" else "How strong every vibration is",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HapticStrength.entries.forEach { option ->
                OptionBox(
                    text = option.label,
                    selected = option == selected,
                    onClick = { onSelected(option) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** A button for each feeling, played at the chosen strength (like the pitch line's example). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeelIt(onPlay: (Haptic) -> Unit, off: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (off) "Feel it (turn the strength up first)" else "Feel it",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FeelItSamples.forEach { (label, haptic) ->
                OptionBox(text = label, selected = false, onClick = { onPlay(haptic) })
            }
        }
    }
}

private val FeelItSamples = listOf(
    "Tick" to Haptic.Tick,
    "Right" to Haptic.Confirm,
    "Wrong" to Haptic.Reject,
    "Success" to Haptic.Success,
    "Step" to Haptic.Step
)

/** A small rounded choice: solid blue when picked, a flat chip otherwise. */
@Composable
private fun OptionBox(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tint = StudyTint.Words
    val shape = RoundedCornerShape(16.dp)
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier
            .clip(shape)
            .background(if (selected) tint.block else MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    )
}
