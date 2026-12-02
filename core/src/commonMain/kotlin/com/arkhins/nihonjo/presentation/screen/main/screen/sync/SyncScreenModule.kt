package com.arkhins.nihonjo.presentation.screen.main.screen.sync

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel

val syncScreenModule = module {

    multiplatformViewModel<SyncScreenContract.ViewModel> {
        SyncScreenViewModel(
            coroutineScope = it.component1(),
            accountManager = get(),
            syncManager = get(),
            appPreferences = get(),
            getLocalSyncDataInfoUseCase = get(),
            networkApi = get(),
            deleteLocalDataUseCase = get()
        )
    }

}