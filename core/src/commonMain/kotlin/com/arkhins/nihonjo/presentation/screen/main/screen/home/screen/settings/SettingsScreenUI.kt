package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import com.arkhins.nihonjo.presentation.common.ui.WideColumnGap
import com.arkhins.nihonjo.presentation.common.ui.WideLayout
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.editorial.EditorialRow
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.ui.LocalOrientation
import com.arkhins.nihonjo.presentation.common.ui.Orientation
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract.ScreenState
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
                val dataButtons: @Composable ColumnScope.() -> Unit = {
                    SettingsBackupButton(onBackupButtonClick)
                    onAccountButtonClick?.let { SettingsAccountButton(it) }
                    onSyncButtonClick?.let { SettingsSyncButton(it) }
                    SettingsFeedbackButton(onFeedbackButtonClick)
                    SettingsAboutButton(onAboutButtonClick)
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

/** Settings rows sit on the same margin as the page's section labels. */
private val SettingsRowMargin = 4.dp
private const val SettingsTileSize = 44

@Composable
fun SettingsSwitchRow(
    title: String,
    message: String,
    isEnabled: Boolean,
    onToggled: () -> Unit,
    glyph: String = settingsGlyph(title)
) {
    EditorialRow(
        glyph = glyph,
        title = title,
        detail = message,
        onClick = onToggled,
        margin = SettingsRowMargin,
        tileSize = SettingsTileSize,
        trailing = {
            Switch(
                checked = isEnabled,
                onCheckedChange = { onToggled() },
                colors = SwitchDefaults.colors(
                    uncheckedTrackColor = MaterialTheme.colorScheme.background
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

@Composable
fun SettingsTextButton(
    title: String,
    subtitle: String? = null,
    glyph: String = settingsGlyph(title),
    onClick: () -> Unit
) {
    EditorialRow(
        glyph = glyph,
        title = title,
        detail = subtitle,
        onClick = onClick,
        margin = SettingsRowMargin,
        tileSize = SettingsTileSize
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
        "tab" in t -> "開"
        "reset" in t -> "時"
        "limit" in t -> "限"
        "export" in t || "import" in t || "backup" in t -> "保"
        "account" in t -> "人"
        "sync" in t -> "同"
        "feedback" in t -> "声"
        "about" in t -> "情"
        "tutorial" in t -> "教"
        "download" in t -> "落"
        "analysis" in t -> "析"
        "website" in t -> "網"
        else -> "設"
    }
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
            options.forEach {
                val isOptionSelected = selected == it
                ListItem(
                    headlineContent = {
                        Text(resolveString(it.titleResolver))
                    },
                    trailingContent = {
                        if (isOptionSelected) Icon(Icons.Default.Check, null)
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = when {
                            isOptionSelected -> MaterialTheme.colorScheme.surfaceVariant
                            else -> MaterialTheme.colorScheme.surface
                        }
                    ),
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.large)
                        .clickable { selected = it }
                )
            }
        },
        buttons = {
            TextButton(onDismissRequest) {
                Text(resolveString { settings.pickerDialogCancel })
            }
            TextButton(
                onClick = {
                    onSelected(selected)
                    onDismissRequest()
                }
            ) { Text(resolveString { settings.pickerDialogApply }) }
        }
    )

}
