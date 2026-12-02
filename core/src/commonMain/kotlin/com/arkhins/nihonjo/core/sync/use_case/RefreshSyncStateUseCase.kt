package com.arkhins.nihonjo.core.sync.use_case

import io.ktor.http.HttpStatusCode
import com.arkhins.nihonjo.core.ApiRequestIssue
import com.arkhins.nihonjo.core.HttpResponseException
import com.arkhins.nihonjo.core.NetworkApi
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.sync.CurrentSyncDataVersion
import com.arkhins.nihonjo.core.sync.SyncDataDiffType
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesSyncDataInfo


interface RefreshSyncStateUseCase {
    suspend operator fun invoke(): SyncStateRefreshResult
}


sealed interface SyncStateRefreshResult {

    data class NoRemoteData(
        val localDataInfo: PreferencesSyncDataInfo
    ) : SyncStateRefreshResult

    data class WithRemoteData(
        val diffType: SyncDataDiffType,
        val localDataInfo: PreferencesSyncDataInfo,
        val cachedDataInfo: PreferencesSyncDataInfo?,
        val remoteDataInfo: PreferencesSyncDataInfo
    ) : SyncStateRefreshResult

    data class Error(
        val issue: ApiRequestIssue
    ) : SyncStateRefreshResult

}


class DefaultRefreshSyncStateUseCase(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val getLocalSyncDataInfoUseCase: GetLocalSyncDataInfoUseCase,
    private val networkApi: NetworkApi
) : RefreshSyncStateUseCase {

    override suspend fun invoke(): SyncStateRefreshResult {
        Logger.logMethod()
        return networkApi.getSyncDataInfo().mapCatching { remoteApiSyncDataInfo ->
            val remoteSyncDataInfo = PreferencesSyncDataInfo(
                dataId = remoteApiSyncDataInfo.dataId,
                dataVersion = remoteApiSyncDataInfo.dataVersion,
                dataTimestamp = remoteApiSyncDataInfo.dataTimestamp
            )

            val localSyncDataInfo = getLocalSyncDataInfoUseCase()
            val cachedRemoteSyncDataInfo = appPreferences.lastSyncedDataInfo.get()

            fun isEqual() = remoteSyncDataInfo == localSyncDataInfo

            fun isRemoteNotSupported() = remoteSyncDataInfo.dataVersion > CurrentSyncDataVersion

            fun isRemoteNewer() = remoteSyncDataInfo.dataId == localSyncDataInfo.dataId &&
                    cachedRemoteSyncDataInfo == localSyncDataInfo &&
                    run {
                        val remoteTimestamp = remoteSyncDataInfo.dataTimestamp ?: return@run false
                        val localTimestamp = localSyncDataInfo.dataTimestamp ?: return@run false
                        remoteTimestamp > localTimestamp
                    }

            fun isRemoteDataChangedSinceLastSync() = cachedRemoteSyncDataInfo
                ?.equals(remoteSyncDataInfo) == false

            fun isLocalNewer() = remoteSyncDataInfo.dataId == localSyncDataInfo.dataId && run {
                val remoteTimestamp = remoteSyncDataInfo.dataTimestamp ?: return@run false
                val localTimestamp = localSyncDataInfo.dataTimestamp ?: return@run false
                localTimestamp > remoteTimestamp
            }

            val diffType = when {
                isEqual() -> SyncDataDiffType.Equal
                isRemoteNotSupported() -> SyncDataDiffType.RemoteUnsupported
                isRemoteNewer() -> SyncDataDiffType.RemoteNewer
                isRemoteDataChangedSinceLastSync() -> SyncDataDiffType.Incompatible
                isLocalNewer() -> SyncDataDiffType.LocalNewer
                else -> SyncDataDiffType.Incompatible
            }

            SyncStateRefreshResult.WithRemoteData(
                diffType = diffType,
                localDataInfo = localSyncDataInfo,
                cachedDataInfo = cachedRemoteSyncDataInfo,
                remoteDataInfo = remoteSyncDataInfo,
            )
        }.getOrElse {
            if (it is HttpResponseException && it.statusCode == HttpStatusCode.NoContent) {
                return SyncStateRefreshResult.NoRemoteData(getLocalSyncDataInfoUseCase())
            }
            SyncStateRefreshResult.Error(ApiRequestIssue.classify(it))
        }

    }

}