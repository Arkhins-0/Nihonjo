package com.arkhins.nihonjo.presentation.screen.main.screen.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import com.arkhins.nihonjo.core.AccountManager
import com.arkhins.nihonjo.core.AccountState
import com.arkhins.nihonjo.core.sync.SyncFeatureState
import com.arkhins.nihonjo.core.sync.SyncManager
import com.arkhins.nihonjo.core.sync.use_case.GetLocalSyncDataInfoUseCase
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.screen.main.screen.sync.SyncScreenContract.DeleteState
import com.arkhins.nihonjo.presentation.screen.main.screen.sync.SyncScreenContract.ScreenState
import com.arkhins.nihonjo.core.NetworkApi
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.user_data.DeleteLocalDataUseCase
import kotlinx.coroutines.launch


class SyncScreenViewModel(
    private val coroutineScope: CoroutineScope,
    private val accountManager: AccountManager,
    private val syncManager: SyncManager,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val getLocalSyncDataInfoUseCase: GetLocalSyncDataInfoUseCase,
    private val networkApi: NetworkApi,
    private val deleteLocalDataUseCase: DeleteLocalDataUseCase
) : SyncScreenContract.ViewModel {

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)
    override val state: StateFlow<ScreenState> = _state

    private val _deleteState = MutableStateFlow<DeleteState>(DeleteState.Idle)
    override val deleteState: StateFlow<DeleteState> = _deleteState

    override fun deleteCloudBackup() {
        if (_deleteState.value == DeleteState.Working) return
        _deleteState.value = DeleteState.Working
        coroutineScope.launch {
            _deleteState.value = networkApi.deleteSyncData().fold(
                onSuccess = {
                    // Forget the backup this device last synced with: there is none now.
                    appPreferences.lastSyncedDataInfo.set(null)
                    (syncManager.state.value as? SyncFeatureState.Enabled)?.refresh()
                    DeleteState.Done(
                        "Your cloud backup is deleted. It stays empty until you press Sync, " +
                                "which uploads this device's data again."
                    )
                },
                onFailure = {
                    Logger.d("Deleting the cloud backup failed: $it")
                    DeleteState.Failed("Couldn't delete the cloud backup. Check your connection and try again.")
                }
            )
        }
    }

    override fun deleteLocalData() {
        if (_deleteState.value == DeleteState.Working) return
        _deleteState.value = DeleteState.Working
        coroutineScope.launch {
            _deleteState.value = runCatching { deleteLocalDataUseCase() }.fold(
                onSuccess = {
                    (syncManager.state.value as? SyncFeatureState.Enabled)?.refresh()
                    DeleteState.Done(
                        "Everything on this device is deleted. To get your cloud backup back, " +
                                "press Sync and choose to keep the cloud data."
                    )
                },
                onFailure = {
                    Logger.d("Deleting local data failed: $it")
                    DeleteState.Failed("Couldn't delete the data on this device. Please try again.")
                }
            )
        }
    }

    override fun dismissDeleteResult() {
        if (_deleteState.value != DeleteState.Working) _deleteState.value = DeleteState.Idle
    }

    init {
        screenStateFlow()
            .onEach { _state.value = it }
            .launchIn(coroutineScope)
    }

    override fun sync() {
        when (val syncState = syncManager.state.value) {
            is SyncFeatureState.Enabled -> syncState.sync()
            else -> error("Unexpected state")
        }
    }

    private fun screenStateFlow(): Flow<ScreenState> {
        return syncManager.state.flatMapLatest {
            when (it) {
                SyncFeatureState.Loading -> flowOf(ScreenState.Loading)
                SyncFeatureState.Disabled,
                is SyncFeatureState.Error -> {
                    accountManager.state.flatMapLatest { accountState ->
                        when (accountState) {
                            AccountState.LoggedOut -> flowOf(ScreenState.Guide(false))
                            is AccountState.Error -> flowOf(ScreenState.AccountError)
                            AccountState.Loading -> flowOf(ScreenState.Loading)
                            is AccountState.LoggedIn -> flowOf(ScreenState.Guide(true))
                        }
                    }
                }

                is SyncFeatureState.Enabled -> flow {

                    coroutineScope {

                        val localSyncDataInfoFlow = merge(
                            appPreferences.localDataId.onModified,
                            appPreferences.localDataTimestamp.onModified
                        )
                            .map { Unit }
                            .onStart { emit(Unit) }
                            .map { getLocalSyncDataInfoUseCase() }
                            .stateIn(this)

                        val screenState = ScreenState.SyncEnabled(
                            syncState = it.state,
                            localDataState = localSyncDataInfoFlow
                        )

                        emit(screenState)

                    }

                }

            }
        }
    }

}