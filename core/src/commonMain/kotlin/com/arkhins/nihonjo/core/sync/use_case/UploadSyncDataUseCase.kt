package com.arkhins.nihonjo.core.sync.use_case

import io.ktor.client.request.forms.ChannelProvider
import com.arkhins.nihonjo.core.ApiRequestIssue
import com.arkhins.nihonjo.core.NetworkApi
import com.arkhins.nihonjo.core.backup.BackupManager
import com.arkhins.nihonjo.core.file.PlatformFileHandler
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.sync.SyncBackupFileProvider
import com.arkhins.nihonjo.core.toApiType
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract

interface UploadSyncDataUseCase {
    suspend operator fun invoke(): UploadSyncDataResult
}

sealed interface UploadSyncDataResult {
    object Success : UploadSyncDataResult
    data class Fail(val issue: ApiRequestIssue) : UploadSyncDataResult
}

class DefaultUploadSyncDataUseCase(
    private val getLocalSyncDataInfoUseCase: GetLocalSyncDataInfoUseCase,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val networkApi: NetworkApi,
    private val syncBackupFileProvider: SyncBackupFileProvider,
    private val platformFileHandler: PlatformFileHandler,
    private val backupManager: BackupManager
) : UploadSyncDataUseCase {

    override suspend fun invoke(): UploadSyncDataResult {
        Logger.logMethod()
        val backupFile = syncBackupFileProvider()
        return runCatching {
            val localSyncDataInfo = getLocalSyncDataInfoUseCase()
            backupManager.backupTo(backupFile)
            networkApi.updateSyncData(
                syncDataInfo = localSyncDataInfo.toApiType(),
                channelProvider = ChannelProvider { platformFileHandler.read(backupFile) }
            ).getOrThrow()

            platformFileHandler.delete(backupFile)

            appPreferences.lastSyncedDataInfo.set(localSyncDataInfo)

            UploadSyncDataResult.Success
        }.getOrElse {
            platformFileHandler.delete(backupFile)
            UploadSyncDataResult.Fail(issue = ApiRequestIssue.classify(it))
        }
    }

}
