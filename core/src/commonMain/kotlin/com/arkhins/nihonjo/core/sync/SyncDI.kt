package com.arkhins.nihonjo.core.sync

import org.koin.core.module.Module
import com.arkhins.nihonjo.core.sync.use_case.ApplyRemoteSyncDataUseCase
import com.arkhins.nihonjo.core.sync.use_case.CreateTrackingChangesSyncStateUseCase
import com.arkhins.nihonjo.core.sync.use_case.DefaultApplyRemoteSyncDataUseCase
import com.arkhins.nihonjo.core.sync.use_case.DefaultCreateTrackingChangesSyncStateUseCase
import com.arkhins.nihonjo.core.sync.use_case.DefaultGetLocalSyncDataInfoUseCase
import com.arkhins.nihonjo.core.sync.use_case.DefaultHandleSyncIntentUseCase
import com.arkhins.nihonjo.core.sync.use_case.DefaultMergeSyncDataUseCase
import com.arkhins.nihonjo.core.sync.use_case.MergeSyncDataUseCase
import com.arkhins.nihonjo.core.sync.use_case.DefaultRefreshSyncStateUseCase
import com.arkhins.nihonjo.core.sync.use_case.DefaultUploadSyncDataUseCase
import com.arkhins.nihonjo.core.sync.use_case.GetLocalSyncDataInfoUseCase
import com.arkhins.nihonjo.core.sync.use_case.HandleSyncIntentUseCase
import com.arkhins.nihonjo.core.sync.use_case.RefreshSyncStateUseCase
import com.arkhins.nihonjo.core.sync.use_case.UploadSyncDataUseCase

fun Module.addSyncDefinitions() {

    single<SyncManager> {
        DefaultSyncManager(
            accountManager = get(),
            handleSyncIntentUseCase = get()
        )
    }

    factory<GetLocalSyncDataInfoUseCase> {
        DefaultGetLocalSyncDataInfoUseCase(
            appPreferences = get()
        )
    }

    factory<CreateTrackingChangesSyncStateUseCase> {
        DefaultCreateTrackingChangesSyncStateUseCase(
            appPreferences = get(),
            getLocalSyncDataInfoUseCase = get()
        )
    }

    factory<HandleSyncIntentUseCase> {
        DefaultHandleSyncIntentUseCase(
            refreshSyncStateUseCase = get(),
            uploadSyncDataUseCase = get(),
            applyRemoteSyncDataUseCase = get(),
            createTrackingChangesSyncStateUseCase = get(),
            mergeSyncDataUseCase = get()
        )
    }

    factory<MergeSyncDataUseCase> {
        DefaultMergeSyncDataUseCase(
            userDataDatabaseManager = get(),
            appPreferences = get(),
            applyRemoteSyncDataUseCase = get(),
            uploadSyncDataUseCase = get(),
            backupManager = get(),
            syncBackupFileProvider = get(),
            platformFileHandler = get()
        )
    }

    factory<RefreshSyncStateUseCase> {
        DefaultRefreshSyncStateUseCase(
            appPreferences = get(),
            getLocalSyncDataInfoUseCase = get(),
            networkApi = get()
        )
    }

    factory<UploadSyncDataUseCase> {
        DefaultUploadSyncDataUseCase(
            appPreferences = get(),
            getLocalSyncDataInfoUseCase = get(),
            networkApi = get(),
            syncBackupFileProvider = get(),
            platformFileHandler = get(),
            backupManager = get()
        )
    }

    factory<ApplyRemoteSyncDataUseCase> {
        DefaultApplyRemoteSyncDataUseCase(
            networkApi = get(),
            syncBackupFileProvider = get(),
            platformFileHandler = get(),
            backupManager = get(),
            appPreferences = get()
        )
    }

}