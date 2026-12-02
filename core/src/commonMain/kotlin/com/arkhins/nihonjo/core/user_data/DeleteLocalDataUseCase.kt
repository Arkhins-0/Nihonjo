package com.arkhins.nihonjo.core.user_data

import kotlinx.serialization.json.JsonObject
import com.arkhins.nihonjo.core.backup.BackupRestoreCompletionNotifier
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.user_data.database.UserDataDatabaseContract
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesBackupManager

/**
 * "Delete data on this device" on the Sync page: every deck, card, review and study setting
 * goes back to a fresh install. The sign-in and the cloud backup stay, so the backup can be
 * downloaded again. The device gets a new data id, so sync treats it as a conflict and asks
 * which side to keep; it never silently uploads the empty data over the backup.
 */
class DeleteLocalDataUseCase(
    private val databaseManager: UserDataDatabaseContract.Manager,
    private val preferencesBackupManager: PreferencesBackupManager,
    private val restoreCompletionNotifier: BackupRestoreCompletionNotifier
) {

    suspend operator fun invoke() {
        Logger.d("Deleting local data")
        databaseManager.clearDatabase()
        // Importing an empty backup resets every backed-up setting (course, limits, theme...)
        // and gives the data a new id and timestamp.
        preferencesBackupManager.importPreferences(JsonObject(emptyMap()))
        // The same app-wide refresh a restore triggers.
        restoreCompletionNotifier.notify()
    }

}
