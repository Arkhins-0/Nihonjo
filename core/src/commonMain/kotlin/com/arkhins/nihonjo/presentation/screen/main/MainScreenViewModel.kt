package com.arkhins.nihonjo.presentation.screen.main

import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.getString
import com.arkhins.nihonjo.BuildConfig
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.ApiRequestIssue
import com.arkhins.nihonjo.core.emitWhenWithSubscribers
import com.arkhins.nihonjo.core.format
import com.arkhins.nihonjo.core.sync.SyncConflictResolveStrategy
import com.arkhins.nihonjo.core.sync.SyncDataDiffType
import com.arkhins.nihonjo.core.sync.SyncFeatureState
import com.arkhins.nihonjo.core.sync.SyncManager
import com.arkhins.nihonjo.core.sync.SyncState
import com.arkhins.nihonjo.core.user_data.database.DatabaseMigrationState
import com.arkhins.nihonjo.core.user_data.database.UserDataDatabaseContract
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.common.resources.string.getStrings
import com.arkhins.nihonjo.update_snackbar_action
import com.arkhins.nihonjo.update_snackbar_title

class MainScreenViewModel(
    private val viewModelScope: CoroutineScope,
    appPreferences: PreferencesContract.AppPreferences,
    migrationObservable: UserDataDatabaseContract.MigrationObservable,
    private val syncManager: SyncManager
) : MainContract.ViewModel {

    private val _notifications = MutableSharedFlow<MainSnackbarNotification>()
    override val notifications: SharedFlow<MainSnackbarNotification> = _notifications

    override val migrationState: StateFlow<DatabaseMigrationState> = migrationObservable.state

    private val _syncDialogState = MutableStateFlow<SyncDialogState>(SyncDialogState.Hidden)
    override val syncDialogState: StateFlow<SyncDialogState> = _syncDialogState

    override val showVersionChangeDialog: MutableState<Boolean> = mutableStateOf(false)
    override val showTutorial: MutableState<Boolean> = mutableStateOf(false)

    init {

        viewModelScope.launch {
            val currentVersion = BuildConfig.versionName
            val lastShown = appPreferences.lastAppVersionWhenChangesDialogShown.get()
            if (lastShown == currentVersion) return@launch

            appPreferences.lastAppVersionWhenChangesDialogShown.set(currentVersion)

            // A fresh install has no earlier version to compare with: it gets the tutorial once,
            // not an "app updated" note about changes it never saw.
            if (lastShown.isEmpty()) {
                if (!appPreferences.tutorialSeen.get()) {
                    appPreferences.tutorialSeen.set(true)
                    showTutorial.value = true
                }
                return@launch
            }

            val notification = MainSnackbarNotification(
                message = getString(Res.string.update_snackbar_title),
                isError = false,
                actionLabel = getString(Res.string.update_snackbar_action),
                handleAction = {
                    showVersionChangeDialog.value = true
                    null
                }
            )

            _notifications.emitWhenWithSubscribers(notification)
        }

        syncManager.state
            .flatMapLatest { syncDialogStateFlow(it) }
            .onEach { _syncDialogState.value = it }
            .launchIn(viewModelScope)
    }

    override fun cancelSync() {
        val syncState = syncManager.state.value
        if (syncState is SyncFeatureState.Enabled) syncState.cancel()

        // An error sheet is opened from the snackbar and can outlive the sync that raised it,
        // e.g. when the account was signed out and sync switched off. Close it in every case,
        // otherwise Cancel and Sign in did nothing and the sheet stayed on screen.
        if (syncState !is SyncFeatureState.Enabled || _syncDialogState.value is SyncDialogState.Error) {
            _syncDialogState.value = SyncDialogState.Hidden
        }
    }

    override fun resolveSyncConflict(strategy: SyncConflictResolveStrategy) {
        when (val syncState = syncManager.state.value) {
            is SyncFeatureState.Enabled -> syncState.resolveConflict(strategy)
            else -> Unit
        }
    }

    private fun syncDialogStateFlow(
        syncFeatureState: SyncFeatureState
    ) = channelFlow<SyncDialogState> {
        when (syncFeatureState) {
            SyncFeatureState.Disabled,
            SyncFeatureState.Loading -> {
                send(SyncDialogState.Hidden)
            }

            is SyncFeatureState.Error -> {
                send(SyncDialogState.Error.Api(syncFeatureState.issue))
            }

            is SyncFeatureState.Enabled -> {
                syncFeatureState.state
                    .onEach { handleEnabledSyncState(it) }
                    .collect()
            }
        }
    }

    private suspend fun ProducerScope<SyncDialogState>.handleEnabledSyncState(
        syncState: SyncState
    ) {
        val a = when (syncState) {
            SyncState.Refreshing,
            SyncState.Canceled,
            is SyncState.TrackingChanges -> SyncDialogState.Hidden

            SyncState.Uploading -> SyncDialogState.Uploading
            SyncState.Downloading -> SyncDialogState.Downloading
            SyncState.Merging -> SyncDialogState.Merging
            is SyncState.Conflict -> {
                when (syncState.diffType) {
                    SyncDataDiffType.RemoteUnsupported -> {
                        notifySyncError(SyncDialogState.Error.Unsupported)
                        SyncDialogState.Hidden
                    }

                    else -> SyncDialogState.Conflict(
                        diffType = syncState.diffType,
                        remoteDataTime = syncState.remoteDataInfo.dataTimestamp
                            ?.let { Instant.fromEpochMilliseconds(it) }
                            ?.toLocalDateTime(TimeZone.currentSystemDefault()),
                        lastSyncTime = syncState.cachedDataInfo?.dataTimestamp
                            ?.let { Instant.fromEpochMilliseconds(it) }
                            ?.toLocalDateTime(TimeZone.currentSystemDefault())
                    )
                }
            }

            is SyncState.Error.Api -> {
                notifySyncError(SyncDialogState.Error.Api(syncState.issue))
                SyncDialogState.Hidden
            }
        }
        send(a)
    }

    // "No connection" is shown once per app run; being offline shouldn't pop a sheet on every sync.
    private var noConnectionShown = false

    /** Sync problems open the pull-up sheet straight away (no snackbar with a Details button). */
    private fun notifySyncError(error: SyncDialogState.Error) {
        if (error is SyncDialogState.Error.Api && error.issue == ApiRequestIssue.NoConnection) {
            if (noConnectionShown) return
            noConnectionShown = true
        }
        _syncDialogState.value = error
    }

}
