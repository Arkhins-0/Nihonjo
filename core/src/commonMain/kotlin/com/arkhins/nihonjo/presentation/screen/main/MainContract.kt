package com.arkhins.nihonjo.presentation.screen.main

import androidx.compose.runtime.MutableState
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import com.arkhins.nihonjo.core.sync.SyncConflictResolveStrategy
import com.arkhins.nihonjo.core.user_data.database.DatabaseMigrationState

interface MainContract {

    interface ViewModel {
        val notifications: SharedFlow<MainSnackbarNotification>
        val migrationState: StateFlow<DatabaseMigrationState>
        val syncDialogState: StateFlow<SyncDialogState>
        val showVersionChangeDialog: MutableState<Boolean>

        /** The tutorial, shown by itself once: on the first launch of a fresh install. */
        val showTutorial: MutableState<Boolean>
        fun cancelSync()
        fun resolveSyncConflict(strategy: SyncConflictResolveStrategy)
    }

}