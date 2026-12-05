package com.arkhins.nihonjo.presentation.common

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.SheetValue
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

/**
 * Every popup in the app is a pull-up sheet, like Arkhime's: it slides up from the bottom with a
 * rose handle, and closes by dragging it down, tapping outside or pressing back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiplatformDialog(
    onDismissRequest: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.background,
    dismissible: Boolean = true,
    content: @Composable () -> Unit,
) {

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        // A popup that must stay (a migration, a restore in progress) can't be swiped or tapped away.
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { dismissible || it != SheetValue.Hidden }
        ),
        containerColor = containerColor,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary, width = 32.dp, height = 4.dp)
        }
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding()
        ) {
            content()
        }
    }

}


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiplatformDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
    buttons: @Composable RowScope.() -> Unit,
    contentVerticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(0.dp),
    paddedContent: Boolean = true,
    dismissible: Boolean = true
) = ExperimentalMultiplatformDialog(
    onDismissRequest,
    title,
    content,
    buttons,
    contentVerticalArrangement,
    paddedContent,
    dismissible
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExperimentalMultiplatformDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
    buttons: @Composable FlowRowScope.() -> Unit,
    contentVerticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(0.dp),
    paddedContent: Boolean = true,
    dismissible: Boolean = true
) {

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        dismissible = dismissible
    ) {

        Column(
            modifier = Modifier
                .height(IntrinsicSize.Max)
                .padding(top = 4.dp, bottom = 16.dp)
        ) {

            Box(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 14.dp)
            ) {
                CompositionLocalProvider(
                    LocalTextStyle provides MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold)
                ) {
                    title()
                }
            }

            val contentScrollState = rememberScrollState()

            val visibleDividerColor = MaterialTheme.colorScheme.outlineVariant
            val hiddenDividerColor = MaterialTheme.colorScheme.background

            val topDividerColor = animateColorAsState(
                targetValue = when {
                    contentScrollState.canScrollBackward -> visibleDividerColor
                    else -> hiddenDividerColor
                }
            )

            HorizontalDivider(color = topDividerColor.value)

            Column(
                modifier = Modifier
                    .padding(horizontal = if (paddedContent) 24.dp else 0.dp)
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(contentScrollState),
                verticalArrangement = contentVerticalArrangement
            ) {
                content()
            }

            val bottomDividerColor = animateColorAsState(
                targetValue = when {
                    contentScrollState.canScrollForward -> visibleDividerColor
                    else -> hiddenDividerColor
                }
            )

            HorizontalDivider(color = bottomDividerColor.value)

            FlowRow(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                modifier = Modifier
                    .height(IntrinsicSize.Max)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 12.dp)
            ) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                    buttons()
                }
            }

        }

    }

}
/**
 * A pull-up sheet's button, rounded and full height: the main action filled red, the other
 * (Cancel) a soft grey. Side by side they share the row.
 */
@Composable
fun RowScope.SheetButton(
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val haptic = com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic()
    androidx.compose.material3.Button(
        onClick = { haptic(com.arkhins.nihonjo.presentation.common.haptics.Haptic.Tick); onClick() },
        enabled = enabled,
        modifier = modifier.weight(1f).heightIn(min = 52.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        )
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        ) {
            content()
        }
    }
}
