package com.arkhins.nihonjo.presentation.screen.main.screen.home

import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import androidx.compose.foundation.border
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.ui.LocalOrientation
import com.arkhins.nihonjo.presentation.common.ui.Orientation
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.IndicatorCircle

@Composable
fun HomeScreenUI(
    availableTabs: List<HomeScreenTab>,
    selectedTabState: State<HomeScreenTab>,
    syncIconState: State<SyncIconState>,
    onTabSelected: (HomeScreenTab) -> Unit,
    onSyncButtonClick: () -> Unit,
    screenTabContent: @Composable () -> Unit
) {
    val haptic = rememberHaptic()
    val onTabSelected: (HomeScreenTab) -> Unit = { tab ->
        if (tab != selectedTabState.value) haptic(Haptic.Tick)
        onTabSelected(tab)
    }

    if (LocalOrientation.current == Orientation.Landscape) {
        // Ctrl+1..4 switch tabs, like the sidebar of a desktop app. The root takes focus
        // so the shortcuts work before anything else has been clicked.
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

        BoxWithConstraints(
            Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || !event.isCtrlPressed) return@onPreviewKeyEvent false
                    val index = TabShortcutKeys.indexOf(event.key)
                    val tab = availableTabs.getOrNull(index) ?: return@onPreviewKeyEvent false
                    onTabSelected(tab)
                    true
                }
                .focusRequester(focus)
                .focusable()
        ) {
            // A desktop-width window gets a full sidebar with names; a narrower one keeps the kanji rail.
            val fullSidebar = maxWidth >= SidebarMinWindowWidth
            Row(Modifier.fillMaxSize()) {
                if (fullSidebar) {
                    Sidebar(availableTabs, selectedTabState.value, syncIconState, onTabSelected, onSyncButtonClick)
                } else {
                    Column(
                        modifier = Modifier.fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 20.dp)
                            .width(88.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "日本",
                            fontFamily = MaterialTheme.japaneseFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(12.dp))
                        availableTabs.forEach { tab ->
                            TabButton(tab, tab == selectedTabState.value, Modifier.fillMaxWidth()) { onTabSelected(tab) }
                        }
                        Spacer(Modifier.height(12.dp))
                        SyncButton(state = syncIconState, onClick = onSyncButtonClick)
                    }
                }
                Box(
                    Modifier.fillMaxHeight().width(1.dp).background(MaterialTheme.colorScheme.outlineVariant)
                )
                Surface(Modifier.weight(1f)) { screenTabContent.invoke() }
            }
        }

    } else {
        Scaffold(
            bottomBar = {
                // While typing (the dictionary search) the tabs step aside, so the results get the room.
                val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                // A dock that floats on the page: one rounded bar, the current tab filled with the accent.
                if (!typing) Box(
                    Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                        .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 8.dp)
                ) {
                    HomeDock(availableTabs, selectedTabState.value, onTabSelected)
                }
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(it)
                    .consumeWindowInsets(it)
            ) {
                // The You page shows the sync button in its header.
                CompositionLocalProvider(
                    LocalHomeSyncButton provides { SyncButton(state = syncIconState, onClick = onSyncButtonClick) },
                    LocalHomeTabSelect provides onTabSelected
                ) {
                    screenTabContent.invoke()
                }
            }
        }
    }

}

/** Window width from which the tabs get a full sidebar with their names. */
private val SidebarMinWindowWidth = 1100.dp
private val SidebarWidth = 232.dp
private val TabShortcutKeys = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five)

/**
 * The desktop sidebar: the name at the top, each tab as its kanji and name with its
 * shortcut, the current one on a soft rose band, and sync with its state at the foot.
 */
@Composable
private fun Sidebar(
    tabs: List<HomeScreenTab>,
    selected: HomeScreenTab,
    syncIconState: State<SyncIconState>,
    onTabSelected: (HomeScreenTab) -> Unit,
    onSyncButtonClick: () -> Unit
) {
    Column(
        Modifier.fillMaxHeight().width(SidebarWidth).padding(horizontal = 14.dp, vertical = 24.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "日本",
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Nihonjo",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(28.dp))
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { index, tab ->
                SidebarTab(
                    tab = tab,
                    selected = tab == selected,
                    shortcut = if (index < TabShortcutKeys.size) "Ctrl+${index + 1}" else null
                ) { onTabSelected(tab) }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(8.dp))
        SidebarSync(syncIconState, onSyncButtonClick)
    }
}

@Composable
private fun SidebarTab(
    tab: HomeScreenTab,
    selected: Boolean,
    shortcut: String?,
    onClick: () -> Unit
) {
    val band = animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent
    )
    val accent = animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(band.value)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(tab.buttonTestTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = tab.glyph,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 22.sp,
            lineHeight = 26.sp,
            color = accent.value
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = resolveString(tab.titleResolver),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (shortcut != null) {
            Text(
                text = shortcut,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

/** Sync at the foot of the sidebar: the icon with its badge, and the state in words. */
@Composable
private fun SidebarSync(state: State<SyncIconState>, onClick: () -> Unit) {
    val status = when {
        state.value.loading -> "Syncing…"
        else -> when (state.value.indicator) {
            SyncIconIndicator.UpToDate -> "Up to date"
            SyncIconIndicator.PendingUpload -> "Changes to upload"
            SyncIconIndicator.Conflict -> "Needs your choice"
            SyncIconIndicator.Error -> "Could not sync"
            SyncIconIndicator.Canceled -> "Canceled"
            SyncIconIndicator.Disabled -> "Off"
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SyncButton(state = state, onClick = onClick)
        Column(Modifier.padding(start = 4.dp)) {
            Text(
                text = "Sync",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** The tabs in one rounded bar. */
@Composable
internal fun HomeDock(tabs: List<HomeScreenTab>, selected: HomeScreenTab, onSelect: (HomeScreenTab) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(plainCardColor())
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        tabs.forEach { tab ->
            TabButton(tab, selected == tab, Modifier.weight(1f)) { onSelect(tab) }
        }
    }
}

/** A tab drawn as its kanji over a small label; the current one is a solid block of the accent. */
@Composable
private fun TabButton(
    tab: HomeScreenTab,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val fill = animateColorAsState(if (selected) accent else accent.copy(alpha = 0f))
    val ink = animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(fill.value)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp)
            .testTag(tab.buttonTestTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = tab.glyph,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 22.sp,
            lineHeight = 26.sp,
            color = ink.value
        )
        Text(
            text = resolveString(tab.titleResolver),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = ink.value
        )
    }
}

/** The sync button, for a tab page that wants it in its header. */
val LocalHomeSyncButton = compositionLocalOf<@Composable () -> Unit> { {} }

/** Switches the home tab, for a page that sends you to another tab (You to Study). */
val LocalHomeTabSelect = compositionLocalOf<(HomeScreenTab) -> Unit> { {} }

@Composable
private fun SyncButton(
    state: State<SyncIconState>,
    onClick: () -> Unit
) {

    Box(
        modifier = Modifier
    ) {

        IconButton(
            onClick = onClick
        ) {

            val loadingState = remember { derivedStateOf { state.value.loading } }
            val rotation = rememberSyncIconRotation(loadingState)

            Icon(
                imageVector = Icons.Default.Sync,
                contentDescription = null,
                modifier = Modifier.graphicsLayer { rotationZ = rotation.value }
            )

        }

        AnimatedContent(
            targetState = state.value.indicator,
            transitionSpec = { scaleIn() togetherWith scaleOut() },
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
        ) {
            when (it) {
                SyncIconIndicator.Disabled,
                SyncIconIndicator.Conflict -> {
                    Box(Modifier.size(10.dp))
                }

                SyncIconIndicator.PendingUpload -> {
                    IndicatorCircle(MaterialTheme.extraColorScheme.due)
                }

                SyncIconIndicator.UpToDate -> {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier
                            .size(10.dp)
                            .background(
                                color = MaterialTheme.extraColorScheme.success,
                                shape = MaterialTheme.shapes.extraSmall
                            ),
                        tint = MaterialTheme.colorScheme.surface
                    )
                }

                SyncIconIndicator.Canceled -> {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                shape = RoundedCornerShape(2.dp)
                            )
                    )
                }

                SyncIconIndicator.Error -> {
                    IndicatorCircle(MaterialTheme.colorScheme.primary)
                }
            }

        }

    }

}

@Composable
private fun rememberSyncIconRotation(animate: State<Boolean>): Animatable<Float, AnimationVector1D> {
    val rotation = remember { Animatable(360f) }

    LaunchedEffect(Unit) {
        var shouldLoop = false

        val animateLoop = suspend {
            while (shouldLoop) {
                rotation.snapTo(360f)
                rotation.animateTo(0f, tween(2000, 200))
            }
        }

        var animateLoopJob: Job? = null

        snapshotFlow { animate.value }.collect { shouldAnimate ->
            shouldLoop = shouldAnimate
            if (shouldAnimate) {
                val currentJob = animateLoopJob
                if (currentJob == null || currentJob.isCompleted)
                    animateLoopJob = launch { animateLoop() }
            }
        }
    }

    return rotation
}
