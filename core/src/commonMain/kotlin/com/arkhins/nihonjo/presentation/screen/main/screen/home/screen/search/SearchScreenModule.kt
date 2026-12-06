package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.use_case.*

val searchScreenModule = module {

    factory<SearchScreenContract.ProcessInputUseCase> {
        SearchScreenProcessInputUseCase(
            appDataRepository = get()
        )
    }

    factory<SearchScreenContract.LoadRadicalsUseCase> {
        SearchScreenLoadRadicalsUseCase(
            appDataRepository = get()
        )
    }

    factory<SearchScreenContract.SearchByRadicalsUseCase> {
        SearchScreenSearchByRadicalsUseCase(
            appDataRepository = get()
        )
    }

    factory<SearchScreenContract.UpdateEnabledRadicalsUseCase> {
        SearchScreenUpdateEnabledRadicalsUseCase(
            appDataRepository = get()
        )
    }

    factory<SearchScreenContract.LoadMoreWordsUseCase> {
        SearchScreenLoadMoreWordsUseCase(
            appDataRepository = get()
        )
    }

    factory<SearchScreenContract.DictionaryHomeUseCase> {
        SearchScreenDictionaryHomeUseCase(
            appDataRepository = get(),
            appPreferences = get()
        )
    }

    // One for the app: the stroke data it reads is kept for the next drawing.
    single<SearchScreenContract.DrawSearchUseCase> {
        SearchScreenDrawSearchUseCase(
            appDataRepository = get()
        )
    }

    multiplatformViewModel<SearchScreenContract.ViewModel> {
        SearchViewModel(
            viewModelScope = it.component1(),
            processInputUseCase = get(),
            loadMoreWordsUseCase = get(),
            loadRadicalsUseCase = get(),
            searchByRadicalsUseCase = get(),
            updateEnabledRadicalsUseCase = get(),
            dictionaryHomeUseCase = get(),
            drawSearchUseCase = get(),
            analyticsManager = get()
        )
    }

}