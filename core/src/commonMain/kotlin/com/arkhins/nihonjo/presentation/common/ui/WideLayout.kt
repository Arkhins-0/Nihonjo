package com.arkhins.nihonjo.presentation.common.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The widest a page runs on a desktop window or a big tablet; past this it sits centred. */
val WidePageMaxWidth = 1120.dp

/** From this much room on, a tab page sets itself in columns instead of one phone-width strip. */
val WideLayoutMinWidth = 880.dp

/** The gap between columns on a wide page. */
val WideColumnGap = 40.dp

/**
 * Tells [content] whether the space it has is wide enough for columns, and centres
 * it at [WidePageMaxWidth]. Narrow windows and phones get the single column as before.
 */
@Composable
fun WideLayout(
    modifier: Modifier = Modifier,
    content: @Composable (wide: Boolean) -> Unit
) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= WideLayoutMinWidth
        Box(Modifier.widthIn(max = if (wide) WidePageMaxWidth else maxWidth).fillMaxSize()) {
            content(wide)
        }
    }
}
