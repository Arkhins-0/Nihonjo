package com.arkhins.nihonjo.core.sync.use_case

import com.arkhins.nihonjo.core.user_data.preferences.PreferencesSyncDataInfo
import com.arkhins.nihonjo.core.user_data.db.UserDataDatabase
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract

interface GetLocalSyncDataInfoUseCase {
    suspend operator fun invoke(): PreferencesSyncDataInfo
}

class DefaultGetLocalSyncDataInfoUseCase(
    private val appPreferences: PreferencesContract.AppPreferences
) : GetLocalSyncDataInfoUseCase {

    override suspend fun invoke(): PreferencesSyncDataInfo {
        return PreferencesSyncDataInfo(
            dataId = appPreferences.localDataId.get(),
            dataVersion = UserDataDatabase.Schema.version,
            dataTimestamp = appPreferences.localDataTimestamp.get()?.toEpochMilliseconds()
        )
    }

}