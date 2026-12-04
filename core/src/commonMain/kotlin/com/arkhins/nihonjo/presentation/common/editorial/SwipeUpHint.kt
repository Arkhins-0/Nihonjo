package com.arkhins.nihonjo.presentation.common.editorial

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * A small "Swipe up for more" pill at the bottom of a long page. It shows while there is more
 * below and goes for good (for this visit) once the learner has scrolled.
 */
@Composable
fun SwipeUpHint(listState: LazyListState, modifier: Modifier = Modifier) {
    var scrolled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 40) scrolled = true
    }

    AnimatedVisibility(
        visible = !scrolled && listState.canScrollForward,
        enter = fadeIn(tween(400, delayMillis = 600)),
        exit = fadeOut(tween(200)),
        modifier = modifier
    ) {
        val bounce by rememberInfiniteTransition().animateFloat(
            initialValue = 0f,
            targetValue = -6f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse)
        )
        Row(
            modifier = Modifier
                .padding(bottom = 20.dp)
                .graphicsLayer { translationY = bounce * density }
                .background(MaterialTheme.colorScheme.inverseSurface, CircleShape)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("↑", color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.labelLarge)
            Text("Swipe up for more", color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.labelLarge)
        }
    }
}
