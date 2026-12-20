package com.arkhins.nihonjo.presentation.screen.main

import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.app_data.DictionaryUpdater
import com.arkhins.nihonjo.core.app_data.message as dictionaryMessage
import com.arkhins.nihonjo.presentation.common.ui.rememberToast
import com.arkhins.nihonjo.core.content.ContentUpdater
import com.arkhins.nihonjo.core.data.DataFixRepository
import com.arkhins.nihonjo.core.data.DataUpdater
import com.arkhins.nihonjo.core.update.AppUpdates
import com.arkhins.nihonjo.presentation.screen.main.features.DataUpdateSheet
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import com.arkhins.nihonjo.core.league.LeagueManager
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.ui.TutorialDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.analytics.AnalyticsManager
import com.arkhins.nihonjo.core.user_data.database.DatabaseMigrationState
import com.arkhins.nihonjo.presentation.dialog.VersionChangeDialog
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.features.DeepLinkHandler
import com.arkhins.nihonjo.presentation.screen.main.features.MigrationDialog
import com.arkhins.nihonjo.presentation.screen.main.features.SyncDialog

@Composable
fun MainScreen(
    deepLinkHandler: DeepLinkHandler
) {

    val viewModel = getMultiplatformViewModel<MainContract.ViewModel>()
    val navigationState = rememberMainNavigationState()
    val migrationState = viewModel.migrationState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                snackbar = { NotificationSnackbar(it) }
            )
        }
    ) {
        MainNavigation(navigationState)
    }

    deepLinkHandler.HandleDeepLinksLaunchedEffect(navigationState)

    // Study data (data-vN releases: dictionary, lessons, voice, kanji pictures) is checked at every
    // start; a newer release has to be downloaded before going on (see DataUpdateSheet).
    val contentUpdater = koinInject<ContentUpdater>()
    val courseContent = koinInject<CourseContentRepository>()
    val dictionaryUpdater = koinInject<DictionaryUpdater>()
    val dataUpdater = koinInject<DataUpdater>()
    val dataFixes = koinInject<DataFixRepository>()
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        // Progress follows items the last study data renamed, and decks drop removed ones.
        runCatching { dataFixes.apply(dataUpdater.takePendingFixes()) }
        // The kanji teaching order is course content: read it before any deck sorts its kanji.
        courseContent.kanjiOrder()
        contentUpdater.loadBadges()
        // A dictionary downloaded last time is in use from this start.
        runCatching { dictionaryUpdater.takeAppliedUpdate()?.let { toast?.invoke(it.dictionaryMessage()) } }
        dataUpdater.check()
    }

    // The weekly league, if joined: this week's points go up when the app opens. Quiet on failure.
    val leagueManager = koinInject<LeagueManager>()
    LaunchedEffect(Unit) {
        runCatching { leagueManager.sendPointsIfJoined() }
    }

    HandleScreenReportsLaunchedEffect(
        navigationState = navigationState
    )

    val currentMigrationState = migrationState.value
    if (currentMigrationState is DatabaseMigrationState.Running) {
        MigrationDialog(
            currentState = currentMigrationState
        )
        return
    }

    if (viewModel.showVersionChangeDialog.value) {
        VersionChangeDialog { viewModel.showVersionChangeDialog.value = false }
        return
    }

    if (viewModel.showTutorial.value) {
        TutorialDialog { viewModel.showTutorial.value = false }
    }

    HandleSnackbarNotificationsLaunchedEffect(
        notifications = viewModel.notifications,
        snackbarHostState = snackbarHostState,
        navigationState = navigationState
    )

    val dataState = dataUpdater.state.collectAsState()
    DataUpdateSheet(
        state = dataState.value,
        onDownload = { scope.launch { dataUpdater.download() } },
        onContinueOffline = dataUpdater::continueOffline,
        onRestart = dataUpdater::restart,
        onUpdateApp = { AppUpdates.checker?.checkNow { } }
    )

    SyncDialog(
        state = viewModel.syncDialogState.collectAsState(),
        cancelSync = viewModel::cancelSync,
        resolveConflict = viewModel::resolveSyncConflict,
        navigateToAccount = {
            viewModel.cancelSync()
            navigationState.navigate(MainDestination.Account())
        }
    )

}

@Composable
private fun HandleScreenReportsLaunchedEffect(navigationState: MainNavigationState) {
    val analyticsManager = koinInject<AnalyticsManager>()
    LaunchedEffect(Unit) {
        snapshotFlow { navigationState.currentDestination.value }
            .map { it?.analyticsName }
            .filterNotNull()
            .onEach { analyticsManager.setScreen(it) }
            .launchIn(this)
    }
}

@Composable
private fun HandleSnackbarNotificationsLaunchedEffect(
    notifications: SharedFlow<MainSnackbarNotification>,
    snackbarHostState: SnackbarHostState,
    navigationState: MainNavigationState
) {
    LaunchedEffect(Unit) {
        notifications.collectLatest { notification ->
            val result = snackbarHostState.showSnackbar(notification)
            if (result == SnackbarResult.ActionPerformed) {
                val destination = notification.handleAction()
                if (destination != null) {
                    navigationState.navigate(destination)
                }
            }
        }
    }
}

@Composable
private fun NotificationSnackbar(snackbarData: SnackbarData) {
    val notification = snackbarData.visuals as MainSnackbarNotification
    when {
        notification.isError -> {
            Snackbar(
                snackbarData = snackbarData,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                actionColor = MaterialTheme.colorScheme.onErrorContainer,
                actionContentColor = MaterialTheme.colorScheme.onErrorContainer,
                dismissActionContentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        }

        else -> {
            Snackbar(
                snackbarData = snackbarData,
                containerColor = MaterialTheme.colorScheme.surfaceDim,
                contentColor = MaterialTheme.colorScheme.onSurface,
                actionColor = MaterialTheme.colorScheme.primary,
                actionContentColor = MaterialTheme.colorScheme.primary,
                dismissActionContentColor = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
