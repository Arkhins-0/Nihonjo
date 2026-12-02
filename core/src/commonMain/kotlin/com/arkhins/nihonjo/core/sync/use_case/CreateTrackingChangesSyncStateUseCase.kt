package com.arkhins.nihonjo.core.sync.use_case

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.sync.SyncState
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract

interface CreateTrackingChangesSyncStateUseCase {

    suspend operator fun invoke(
        coroutineScope: CoroutineScope
    ): SyncState.TrackingChanges.WithRemoteData

}

class DefaultCreateTrackingChangesSyncStateUseCase(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val getLocalSyncDataInfoUseCase: GetLocalSyncDataInfoUseCase
) : CreateTrackingChangesSyncStateUseCase {

    override suspend fun invoke(
        coroutineScope: CoroutineScope
    ): SyncState.TrackingChanges.WithRemoteData {
        val lastSyncDataInfoFlow = appPreferences.lastSyncedDataInfo.onModified
            .onStart { emit(appPreferences.lastSyncedDataInfo.get()) }

        val localSyncDataInfoFlow = merge(
            appPreferences.localDataId.onModified,
            appPreferences.localDataTimestamp.onModified
        )
            .map { Unit }
            .onStart { emit(Unit) }
            .map { getLocalSyncDataInfoUseCase() }
            .stateIn(coroutineScope)

        val uploadAvailable = combine(
            lastSyncDataInfoFlow,
            localSyncDataInfoFlow
        ) { lastSyncDataInfo, currentSyncDataInfo ->
            Logger.d("data change, last[$lastSyncDataInfo] current[$currentSyncDataInfo]")
            lastSyncDataInfo != currentSyncDataInfo
        }.stateIn(coroutineScope)

        return SyncState.TrackingChanges.WithRemoteData(
            uploadAvailable = uploadAvailable
        )
    }

}
