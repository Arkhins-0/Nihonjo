package com.arkhins.nihonjo.core.sync.use_case

import io.ktor.utils.io.readByteArray
import io.ktor.utils.io.readInt
import io.ktor.utils.io.readShort
import com.arkhins.nihonjo.core.ApiRequestIssue
import com.arkhins.nihonjo.core.ApiSyncDataInfo
import com.arkhins.nihonjo.core.NetworkApi
import com.arkhins.nihonjo.core.backup.BackupManager
import com.arkhins.nihonjo.core.file.PlatformFileHandler
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.sync.SyncBackupFileProvider
import com.arkhins.nihonjo.core.toPreferencesType
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.common.json

interface ApplyRemoteSyncDataUseCase {
    suspend operator fun invoke(): ApplySyncResult
}

sealed interface ApplySyncResult {
    data object Success : ApplySyncResult
    data class Fail(val issue: ApiRequestIssue) : ApplySyncResult
}

class DefaultApplyRemoteSyncDataUseCase(
    private val networkApi: NetworkApi,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val syncBackupFileProvider: SyncBackupFileProvider,
    private val platformFileHandler: PlatformFileHandler,
    private val backupManager: BackupManager
) : ApplyRemoteSyncDataUseCase {

    override suspend fun invoke(): ApplySyncResult {
        Logger.logMethod()

        val syncBackupFile = syncBackupFileProvider()

        val result = networkApi.getSyncData().mapCatching {
            val channel = it

            val jsonLength = channel.readInt()
            Logger.d("jsonLength[$jsonLength]")
            val jsonLengthBytes = channel.readShort().toInt()
            Logger.d("jsonLengthBytes[$jsonLengthBytes]")

            val infoJson = channel.readByteArray(jsonLengthBytes).decodeToString()
            Logger.d("infoJson[$infoJson]")

            val syncDataInfo = json.decodeFromString<ApiSyncDataInfo>(infoJson)
                .toPreferencesType()

            platformFileHandler.write(syncBackupFile, channel)

            backupManager.restoreFrom(syncBackupFile)

            appPreferences.lastSyncedDataInfo.set(syncDataInfo)

            ApplySyncResult.Success
        }.getOrElse {
            ApplySyncResult.Fail(ApiRequestIssue.classify(it))
        }

        platformFileHandler.delete(syncBackupFile)

        return result
    }

}