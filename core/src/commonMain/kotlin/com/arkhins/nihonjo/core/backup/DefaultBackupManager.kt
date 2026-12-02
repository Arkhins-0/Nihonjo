package com.arkhins.nihonjo.core.backup

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import com.arkhins.nihonjo.core.file.PlatformFile
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.user_data.database.UserDataDatabaseContract
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesBackupManager

class DefaultBackupManager(
    private val userDataDatabaseManager: UserDataDatabaseContract.Manager,
    private val preferencesBackupManager: PreferencesBackupManager,
    private val archiveHandler: BackupArchiveHandler,
    private val restoreCompletionNotifier: BackupRestoreCompletionNotifier,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) : BackupManager {

    override suspend fun backupTo(location: PlatformFile) = withContext(dispatcher) {
        userDataDatabaseManager.withDisconnectedDatabase { databaseInfo ->
            val backupInfo = BackupInfo(
                databaseVersion = databaseInfo.version,
                backupCreateTimestamp = Clock.System.now().toEpochMilliseconds(),
                userDatabaseFileName = "database.sqlite"
            )

            archiveHandler.writeBackupZip(
                backupInfo = backupInfo,
                preferences = preferencesBackupManager.exportPreferences(),
                database = databaseInfo.file,
                output = location
            )
        }
    }

    override suspend fun readInfoFrom(
        location: PlatformFile
    ): BackupInfo = withContext(dispatcher) {
        archiveHandler.readZipBackupInfo(location)
    }

    override suspend fun restoreFrom(location: PlatformFile) = withContext(dispatcher) {
        archiveHandler.readBackupZip(location) {
            // The database first: if the backup's copy turns out damaged, the restore stops
            // before any setting has changed, rather than after.
            Logger.d("replaceDatabase")
            userDataDatabaseManager.replaceDatabase(it.databaseReadChannel)
            Logger.d("replaceDatabase completed")
            Logger.d("importing preferences")
            preferencesBackupManager.importPreferences(jsonObject = it.preferences)
        }
        restoreCompletionNotifier.notify()
        Logger.d("restoreCompletionNotifier notified")
    }

}
