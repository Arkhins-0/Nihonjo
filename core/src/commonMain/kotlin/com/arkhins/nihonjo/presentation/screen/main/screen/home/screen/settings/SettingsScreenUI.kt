package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings

import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.FuriganaSettingItem
import com.arkhins.nihonjo.presentation.common.SheetButton
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import com.arkhins.nihonjo.presentation.common.ui.WideColumnGap
import com.arkhins.nihonjo.presentation.common.ui.WideLayout
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.LocalOrientation
import com.arkhins.nihonjo.presentation.common.ui.Orientation
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.DailyResetTimeSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.DefaultHomeTabSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.DictionaryDataSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.HapticsSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.PitchLineSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.SystemFontSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.ThemeSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.VoiceSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.WritingHintSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.DisplayableEnum
import kotlin.enums.EnumEntries

@Composable
fun SettingsScreenUI(
    state: State<ScreenState>,
    onBackupButtonClick: () -> Unit,
    onAccountButtonClick: (() -> Unit)?,
    onSyncButtonClick: (() -> Unit)?,
    onFeedbackButtonClick: () -> Unit,
    onAboutButtonClick: () -> Unit,
    pageHeader: @Composable ColumnScope.() -> Unit = {},
    headerContent: @Composable ColumnScope.() -> Unit = {},
    dataSectionTitle: @Composable ColumnScope.() -> Unit = {},
    /** The label over feedback, about and [helpLinks]. */
    helpSectionTitle: @Composable ColumnScope.() -> Unit = {},
    /** More rows in the feedback and about card, such as links. */
    helpLinks: @Composable ColumnScope.() -> Unit = {},
    footerContent: @Composable ColumnScope.() -> Unit = {},
    loadedContent: @Composable ColumnScope.(ScreenState.Loaded) -> Unit
) {

    AnimatedContent(
        state.value,
        transitionSpec = { fadeIn() togetherWith fadeOut() }
    ) { screenState ->

        when (screenState) {
            ScreenState.Loading -> {
                CircularProgressIndicator(Modifier.fillMaxSize().wrapContentSize())
            }

            is ScreenState.Loaded -> {
                // Data and account in one card; feedback, about and links in the next.
                val dataButtons: @Composable ColumnScope.() -> Unit = {
                    SettingsGroup {
                        SettingsBackupButton(onBackupButtonClick)
                        onAccountButtonClick?.let { SettingsAccountButton(it) }
                        onSyncButtonClick?.let { SettingsSyncButton(it) }
                    }
                    helpSectionTitle()
                    SettingsGroup {
                        SettingsFeedbackButton(onFeedbackButtonClick)
                        SettingsAboutButton(onAboutButtonClick)
                        helpLinks()
                    }
                }

                WideLayout { wide ->
                    if (wide) {
                        // Desktop: preferences on the left; data, account and help on the right.
                        Column(
                            Modifier.fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp)
                        ) {
                            pageHeader()
                            Row(horizontalArrangement = Arrangement.spacedBy(WideColumnGap)) {
                                Column(Modifier.weight(1f)) {
                                    headerContent()
                                    loadedContent(screenState)
                                }
                                Column(Modifier.weight(1f)) {
                                    dataSectionTitle()
                                    dataButtons()
                                    footerContent()
                                }
                            }
                            Spacer(Modifier.height(24.dp))
                        }
                    } else {
                        SettingsContent {
                            pageHeader()
                            headerContent()
                            loadedContent(screenState)
                            dataSectionTitle()
                            dataButtons()
                            footerContent()
                            Spacer(Modifier.height(24.dp))
                        }
                    }
                }
            }
        }

    }

}

@Composable
fun SettingsContent(
    content: @Composable ColumnScope.() -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .wrapContentWidth()
            .verticalScroll(rememberScrollState())
            .widthIn(max = 600.dp)
            .padding(horizontal = 20.dp)
    ) {

        val orientation = LocalOrientation.current
        if (orientation == Orientation.Landscape) {
            Spacer(Modifier.height(20.dp))
        }

        content()

    }

}

/**
 * The settings split in two for the You page. Study: voice, writing, vibration, then any the
 * platform adds (reminders). Look: theme, day start, font and home tab.
 */
fun List<SettingsScreenContract.ListItem>.studyAndLook():
        Pair<List<SettingsScreenContract.ListItem>, List<SettingsScreenContract.ListItem>> {
    fun lookOrder(item: SettingsScreenContract.ListItem): Int = when (item) {
        is ThemeSettingItem -> 0
        is DailyResetTimeSettingItem -> 1
        is SystemFontSettingItem -> 2
        is DefaultHomeTabSettingItem -> 3
        is FuriganaSettingItem -> 4
        is PitchLineSettingItem -> 5
        else -> -1
    }
    fun studyOrder(item: SettingsScreenContract.ListItem): Int = when (item) {
        is VoiceSettingItem -> 0
        is WritingHintSettingItem -> 1
        is HapticsSettingItem -> 2
        is DictionaryDataSettingItem -> 4
        else -> 3
    }
    val (look, study) = partition { lookOrder(it) >= 0 }
    return study.sortedBy { studyOrder(it) } to look.sortedBy { lookOrder(it) }
}

/** Settings cards sit on the same margin as the page's section labels. */
private val SettingsRowMargin = 4.dp

/** Where the line between two rows starts: just past the icon tile. */
private val SettingsDividerInset = 60.dp

/**
 * A rounded card holding settings rows, with a thin line between rows. Each row draws a line
 * above itself; the card hides the first one, so a row that shows nothing leaves no gap.
 */
@Composable
fun SettingsGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = SettingsRowMargin, vertical = 4.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
    ) {
        Column(
            modifier = Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val hidden = 1.dp.roundToPx()
                layout(placeable.width, (placeable.height - hidden).coerceAtLeast(0)) {
                    placeable.place(0, -hidden)
                }
            },
            content = content
        )
    }
}

/**
 * One row of a settings card: a small coloured tile with a kanji, the title and a quiet
 * line under it, then a switch, or the current value and a chevron.
 */
@Composable
fun SettingsRow(
    glyph: String,
    title: String,
    detail: String?,
    tint: Color = settingsTint(glyph),
    value: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val haptic = rememberHaptic()
    val line = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    Row(
        modifier = Modifier.fillMaxWidth()
            .drawBehind {
                val y = 0.5.dp.toPx()
                drawLine(line, Offset(SettingsDividerInset.toPx(), y), Offset(size.width, y), 1.dp.toPx())
            }
            .then(if (onClick != null) Modifier.clickable { haptic(Haptic.Tick); onClick() } else Modifier)
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tint),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = glyph,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color.White
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        when {
            trailing != null -> trailing()
            onClick != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                if (value != null) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        // The current choice in the row's own colour.
                        color = tint,
                        maxLines = 1,
                        modifier = Modifier.widthIn(max = 120.dp)
                    )
                }
                Icon(Icons.Rounded.ChevronRight, null, Modifier.size(20.dp), MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
fun SettingsSwitchRow(
    title: String,
    message: String,
    isEnabled: Boolean,
    onToggled: () -> Unit,
    glyph: String = settingsGlyph(title)
) {
    SettingsRow(
        glyph = glyph,
        title = title,
        detail = message,
        onClick = onToggled,
        trailing = {
            Switch(
                checked = isEnabled,
                onCheckedChange = { onToggled() },
                colors = SwitchDefaults.colors(
                    uncheckedTrackColor = MaterialTheme.colorScheme.background,
                    // On, the switch takes the colour of the row's tile.
                    checkedTrackColor = settingsTint(glyph)
                )
            )
        }
    )
}

@Composable
fun SettingsBackupButton(onClick: () -> Unit) {
    SettingsTextButton(
        title = "Export and import progress",
        subtitle = "Save everything to a .nihonjo file, or load one on another device",
        onClick = onClick
    )
}

@Composable
fun SettingsAccountButton(onClick: () -> Unit) {
    SettingsTextButton(
        title = resolveString { settings.account },
        onClick = onClick
    )
}

@Composable
fun SettingsSyncButton(onClick: () -> Unit) {
    SettingsTextButton(
        title = resolveString { settings.sync },
        onClick = onClick
    )
}

@Composable
fun SettingsFeedbackButton(onClick: () -> Unit) {
    SettingsTextButton(
        title = resolveString { settings.feedbackTitle },
        onClick = onClick
    )
}

@Composable
fun SettingsAboutButton(onClick: () -> Unit) {
    SettingsTextButton(
        title = resolveString { settings.aboutTitle },
        onClick = onClick
    )
}

/** A row that opens something: [value] shows the current choice beside the chevron. */
@Composable
fun SettingsTextButton(
    title: String,
    subtitle: String? = null,
    glyph: String = settingsGlyph(title),
    value: String? = null,
    onClick: () -> Unit
) {
    SettingsRow(
        glyph = glyph,
        title = title,
        detail = subtitle,
        value = value,
        onClick = onClick
    )
}

/** A kanji for each setting, used as its icon like everywhere else in the app. */
fun settingsGlyph(title: String): String {
    val t = title.lowercase()
    return when {
        "analytic" in t -> "計"
        "reminder" in t || "notification" in t -> "鈴"
        "theme" in t -> "色"
        "font" in t -> "字"
        "tab" in t -> "家"
        "reset" in t || "day start" in t || "new day" in t -> "時"
        "limit" in t -> "日"
        "export" in t || "import" in t || "backup" in t -> "記"
        "account" in t -> "人"
        "sync" in t -> "同"
        "feedback" in t -> "声"
        "about" in t -> "情"
        "tutorial" in t -> "案"
        "download" in t -> "落"
        "analysis" in t -> "析"
        "website" in t -> "網"
        "voice" in t -> "音"
        "writing" in t -> "書"
        "vibration" in t -> "振"
        else -> "設"
    }
}

/** The quiet grey of the theme and about tiles. */
private val SettingsGrey = Color(0xFF55556A)

/** A deeper orange for the home tab tile, so white stays readable on it. */
private val SettingsOrange = Color(0xFFF06A1D)

/**
 * Each setting's tile colour, from the app's study colours. The light shades are used in
 * both themes: they are deep enough for the white kanji on top.
 */
fun settingsTint(glyph: String): Color = when (glyph) {
    "音", "遅", "聞" -> StudyTint.Dialogue.light
    "書" -> StudyTint.Kanji.light
    "振" -> StudyTint.Words.light
    "日", "鈴", "声" -> StudyTint.Grammar.light
    "色", "情", "計", "析" -> SettingsGrey
    "時", "同" -> StudyTint.Skill.light
    "字", "案", "読" -> StudyTint.Sentences.light
    "家" -> SettingsOrange
    "記", "落" -> StudyTint.Words.light
    "歴" -> StudyTint.Dialogue.light
    "人" -> StudyTint.Dialogue.light
    "網" -> StudyTint.Kanji.light
    // The Vibration page's moments.
    "触" -> StudyTint.Words.light
    "答" -> StudyTint.Sentences.light
    "頁" -> StudyTint.Skill.light
    "祝" -> StudyTint.Grammar.light
    "競" -> StudyTint.Dialogue.light
    else -> StudyTint.Neutral.light
}

@Composable
fun <T> SettingsPreferencePickerDialog(
    onDismissRequest: () -> Unit,
    title: String,
    options: EnumEntries<T>,
    defaultSelected: T,
    onSelected: (T) -> Unit
) where T : DisplayableEnum, T : Enum<T> {

    var selected by remember { mutableStateOf(defaultSelected) }

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(title) },
        content = {
            // Settings are teal: the picked option is a soft teal card with a tick, the others outlined.
            options.forEach {
                val isOptionSelected = selected == it
                val shape = RoundedCornerShape(16.dp)
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(shape)
                        .background(if (isOptionSelected) StudyTint.Skill.soft else Color.Transparent)
                        .border(
                            1.dp,
                            if (isOptionSelected) StudyTint.Skill.color.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
                            shape
                        )
                        .clickable { selected = it }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = resolveString(it.titleResolver),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isOptionSelected) FontWeight.Bold else null,
                        color = if (isOptionSelected) StudyTint.Skill.color else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (isOptionSelected) Icon(Icons.Default.Check, null, tint = StudyTint.Skill.color)
                }
            }
        },
        buttons = {
            SheetButton(false, onDismissRequest) {
                Text(resolveString { settings.pickerDialogCancel })
            }
            SheetButton(true, 
                onClick = {
                    onSelected(selected)
                    onDismissRequest()
                }
            ) { Text(resolveString { settings.pickerDialogApply }) }
        }
    )

}
