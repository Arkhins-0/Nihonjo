package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings

import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.editorial.block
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
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.AccentSettingItem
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
                                .padding(horizontal = 4.dp)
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
    ) {

        val orientation = LocalOrientation.current
        if (orientation == Orientation.Landscape) {
            Spacer(Modifier.height(20.dp))
        }

        content()

    }

}

/**
 * The settings items laid out for the You pages, each in the page it belongs to and in the order
 * a learner reaches for it: the most used first, related ones side by side.
 *  - [dayStart]: on the Course page, with the level and the limits.
 *  - [lessons]: how a lesson or a review behaves.
 *  - [voice]: the Japanese voice and everything that changes how it sounds.
 *  - [alerts]: vibration, then what the platform adds (the daily reminder).
 *  - [look]: how Nihonjo looks and where it opens.
 *  - [data]: the dictionary download, which sits with the account and backup rows.
 */
class YouSettingItems(
    val dayStart: List<SettingsScreenContract.ListItem>,
    val lessons: List<SettingsScreenContract.ListItem>,
    val voice: List<SettingsScreenContract.ListItem>,
    val alerts: List<SettingsScreenContract.ListItem>,
    val look: List<SettingsScreenContract.ListItem>,
    val data: List<SettingsScreenContract.ListItem>
)

fun List<SettingsScreenContract.ListItem>.forYou(): YouSettingItems {
    fun lessonsOrder(item: SettingsScreenContract.ListItem): Int = when (item) {
        is FuriganaSettingItem -> 0
        is WritingHintSettingItem -> 1
        is PitchLineSettingItem -> 2
        else -> -1
    }
    fun lookOrder(item: SettingsScreenContract.ListItem): Int = when (item) {
        is ThemeSettingItem -> 0
        is AccentSettingItem -> 1
        is SystemFontSettingItem -> 2
        is DefaultHomeTabSettingItem -> 3
        else -> -1
    }
    fun isKnown(item: SettingsScreenContract.ListItem): Boolean =
        lessonsOrder(item) >= 0 || lookOrder(item) >= 0 || item is VoiceSettingItem ||
            item is HapticsSettingItem || item is DailyResetTimeSettingItem || item is DictionaryDataSettingItem
    return YouSettingItems(
        dayStart = filterIsInstance<DailyResetTimeSettingItem>(),
        lessons = filter { lessonsOrder(it) >= 0 }.sortedBy { lessonsOrder(it) },
        voice = filterIsInstance<VoiceSettingItem>(),
        // Vibration first, then what the platform adds (the reminder) in the order it came.
        alerts = filterIsInstance<HapticsSettingItem>() + filter { !isKnown(it) },
        look = filter { lookOrder(it) >= 0 }.sortedBy { lookOrder(it) },
        data = filterIsInstance<DictionaryDataSettingItem>()
    )
}

/**
 * A flat plain card holding settings rows. No border and no lines between rows: the rows
 * breathe with their own spacing. The card sits at the page's card margin.
 */
@Composable
fun SettingsGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp)
            .plainCard(RoundedCornerShape(26.dp))
            .padding(vertical = 6.dp),
        content = content
    )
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
    Row(
        modifier = Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { haptic(Haptic.Tick); onClick() } else Modifier)
            .heightIn(min = 64.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlyphTile(glyph, tint, 40.dp, fontSize = 18.sp)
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
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        // The current choice in the row's own colour.
                        color = tint,
                        maxLines = 1,
                        modifier = Modifier.widthIn(max = 120.dp).padding(end = 4.dp)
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
        title = resolveString { settings.backupTitle },
        subtitle = "Save your progress to a file, or load one",
        glyph = "記",
        onClick = onClick
    )
}

@Composable
fun SettingsAccountButton(onClick: () -> Unit) {
    SettingsTextButton(
        title = resolveString { settings.account },
        subtitle = "Sign in, your name and photo",
        glyph = "人",
        onClick = onClick
    )
}

@Composable
fun SettingsSyncButton(onClick: () -> Unit) {
    SettingsTextButton(
        title = resolveString { settings.sync },
        subtitle = "Keep your progress the same on every device",
        glyph = "同",
        onClick = onClick
    )
}

@Composable
fun SettingsFeedbackButton(onClick: () -> Unit) {
    SettingsTextButton(
        title = resolveString { settings.feedbackTitle },
        subtitle = "Report a problem or share an idea",
        glyph = "声",
        onClick = onClick
    )
}

@Composable
fun SettingsAboutButton(onClick: () -> Unit) {
    SettingsTextButton(
        title = resolveString { settings.aboutTitle },
        subtitle = "Version, what's new and credits",
        glyph = "情",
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
    "日", "鈴", "声", "速" -> StudyTint.Grammar.light
    "級", "止" -> StudyTint.Kanji.light
    "辞" -> StudyTint.Words.light
    "萌" -> StudyTint.Dialogue.light
    "全" -> StudyTint.Skill.light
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
            // Settings are teal: the picked option is filled teal at low strength with a solid check.
            options.forEach {
                val isOptionSelected = selected == it
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isOptionSelected) StudyTint.Skill.soft else plainCardColor())
                        .clickable { selected = it }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = resolveString(it.titleResolver),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isOptionSelected) FontWeight.Bold else null,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (isOptionSelected) {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape).background(StudyTint.Skill.block),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.Check, null, Modifier.size(16.dp), Color.White) }
                    }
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
