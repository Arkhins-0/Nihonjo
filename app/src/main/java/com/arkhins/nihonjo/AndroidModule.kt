package com.arkhins.nihonjo

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.AndroidAccountScreenContent
import com.arkhins.nihonjo.presentation.screen.main.AndroidAccountScreenContract
import com.arkhins.nihonjo.presentation.screen.main.AndroidAccountScreenViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenContract

val androidModule = module {

    single<AccountScreenContract.Content> { AndroidAccountScreenContent }

    multiplatformViewModel<AndroidAccountScreenContract.ViewModel> {
        AndroidAccountScreenViewModel(
            coroutineScope = it.component1(),
            accountManager = get(),
            syncManager = get(),
            deleteLocalDataUseCase = get(),
            appPreferences = get()
        )
    }

}