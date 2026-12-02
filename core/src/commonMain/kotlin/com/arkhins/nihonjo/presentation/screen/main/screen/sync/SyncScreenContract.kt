package com.arkhins.nihonjo.presentation.screen.main.screen.sync

import kotlinx.coroutines.flow.StateFlow
import com.arkhins.nihonjo.core.sync.SyncState
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesSyncDataInfo

interface SyncScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>
        val deleteState: StateFlow<DeleteState>
        fun sync()
        fun deleteCloudBackup()
        fun deleteLocalData()
        fun dismissDeleteResult()
    }

    /** Progress and outcome of the Delete data actions. */
    sealed interface DeleteState {
        object Idle : DeleteState
        object Working : DeleteState
        data class Done(val message: String) : DeleteState
        data class Failed(val message: String) : DeleteState
    }

    sealed interface ScreenState {
        object Loading : ScreenState

        data class Guide(
            val isSignedIn: Boolean
        ) : ScreenState

        object AccountError : ScreenState

        data class SyncEnabled(
            val syncState: StateFlow<SyncState>,
            val localDataState: StateFlow<PreferencesSyncDataInfo>
        ) : ScreenState

    }

}