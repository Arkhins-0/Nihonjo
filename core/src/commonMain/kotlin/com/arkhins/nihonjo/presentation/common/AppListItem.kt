package com.arkhins.nihonjo.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.font.FontWeight
import com.arkhins.nihonjo.presentation.common.AppListItemDefaults.ListItemDefaultPaddings
import com.arkhins.nihonjo.presentation.common.theme.Dimens

object AppListItemDefaults {
    val ExtraPaddings = PaddingValues(horizontal = Dimens.SpacingBig)
    val ListItemDefaultPaddings = PaddingValues(
        horizontal = Dimens.ContentPaddingSmall,
        vertical = Dimens.SpacingMid
    )
    val ClickableTrailingOffset = Dimens.SpacingBig
}

@Composable
fun AppListItem(
    headlineContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    overlineContent: @Composable (() -> Unit)? = null,
    supportingContent: @Composable (() -> Unit)? = null,
    leadingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    paddingValues: PaddingValues = AppListItemDefaults.ExtraPaddings,
    colors: ListItemColors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background)
) {

    // Rows in the app's style: bold title, quieter semi-bold line under it, rose icons.
    ListItem(
        headlineContent = {
            ProvideTextStyle(MaterialTheme.typography.titleMedium, headlineContent)
        },
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(paddingValues)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick),
        overlineContent = overlineContent,
        supportingContent = supportingContent?.let { supporting ->
            {
                ProvideTextStyle(
                    MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    supporting
                )
            }
        },
        leadingContent = leadingContent?.let { leading ->
            { CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary, leading) }
        },
        trailingContent = trailingContent,
        colors = colors
    )

}

@Composable
fun AppListItem(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
    paddingValues: PaddingValues = AppListItemDefaults.ExtraPaddings,
    rowContent: @Composable RowScope.() -> Unit
) {

    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .padding(paddingValues)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick)
            .padding(ListItemDefaultPaddings),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = horizontalArrangement
    ) {
        rowContent()
    }

}
