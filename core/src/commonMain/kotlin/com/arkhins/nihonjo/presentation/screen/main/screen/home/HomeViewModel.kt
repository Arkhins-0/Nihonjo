package com.arkhins.nihonjo.presentation.screen.main.screen.home

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.sync.SyncFeatureState
import com.arkhins.nihonjo.core.sync.SyncManager
import com.arkhins.nihonjo.core.sync.SyncState
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesDefaultHomeTab

class HomeViewModel(
    viewModelScope: CoroutineScope,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val syncManager: SyncManager
) : HomeScreenContract.ViewModel {

    override val defaultTab: HomeScreenTab = runBlocking {
        // The saved choice predates the four tabs: decks now live in the Library.
        when (appPreferences.defaultHomeTab.get()) {
            PreferencesDefaultHomeTab.GeneralDashboard -> HomeScreenTab.Study
            PreferencesDefaultHomeTab.Letters,
            PreferencesDefaultHomeTab.Vocab -> HomeScreenTab.Library
        }
    }

    private val _syncIconState = MutableStateFlow(SyncIconState())
    override val syncIconState: StateFlow<SyncIconState> = _syncIconState

    init {

        syncManager.state
            .flatMapLatest { it.toSyncIconStateFlow() }
            .onEach {
                Logger.d("syncIconState[$it]")
                _syncIconState.value = it
            }
            .launchIn(viewModelScope)

    }

    override fun trySync(): Boolean {
        when (val syncState = syncManager.state.value) {
            SyncFeatureState.Disabled,
            SyncFeatureState.Loading,
            is SyncFeatureState.Error -> return false

            is SyncFeatureState.Enabled -> {
                syncState.sync()
                return true
            }
        }
    }

    private fun SyncFeatureState.toSyncIconStateFlow(): Flow<SyncIconState> {
        return when (this) {
            SyncFeatureState.Disabled -> flowOf(SyncIconState())
            SyncFeatureState.Loading -> flowOf(SyncIconState(true))
            is SyncFeatureState.Error -> flowOf(SyncIconState(false, SyncIconIndicator.Error))
            is SyncFeatureState.Enabled -> toSyncIconStateFlow()
        }
    }

    private fun SyncFeatureState.Enabled.toSyncIconStateFlow(): Flow<SyncIconState> {
        return state.flatMapLatest {
            when (it) {
                SyncState.Refreshing,
                SyncState.Uploading,
                SyncState.Downloading,
                SyncState.Merging -> flowOf(SyncIconState(true))

                is SyncState.TrackingChanges -> it.uploadAvailable.map { uploadAvailable ->
                    SyncIconState(
                        loading = false,
                        indicator = when {
                            uploadAvailable -> SyncIconIndicator.PendingUpload
                            else -> SyncIconIndicator.UpToDate
                        }
                    )
                }

                SyncState.Canceled -> flowOf(SyncIconState(false, SyncIconIndicator.Canceled))
                is SyncState.Conflict -> flowOf(SyncIconState(false, SyncIconIndicator.Disabled))
                is SyncState.Error -> flowOf(SyncIconState(false, SyncIconIndicator.Error))
            }
        }
    }

}