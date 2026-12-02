package com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.use_case.DefaultDeleteDeckUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.use_case.DefaultLoadDeckEditLetterDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.use_case.DefaultLoadDeckEditVocabDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.use_case.DefaultSaveDeckUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.use_case.DefaultSearchValidCharactersUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.use_case.DeleteDeckUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.use_case.LoadDeckEditLetterDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.use_case.LoadDeckEditVocabDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.use_case.SaveDeckUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.use_case.SearchValidCharactersUseCase

val deckEditScreenModule = module {

    factory<LoadDeckEditLetterDataUseCase> {
        DefaultLoadDeckEditLetterDataUseCase(
            letterPracticeRepository = get(),
            appDataRepository = get()
        )
    }

    factory<LoadDeckEditVocabDataUseCase> {
        DefaultLoadDeckEditVocabDataUseCase(
            practiceRepository = get(),
            appDataRepository = get(),
            vocabCardResolver = get()
        )
    }

    factory<SearchValidCharactersUseCase> {
        DefaultSearchValidCharactersUseCase(
            appDataRepository = get()
        )
    }

    factory<SaveDeckUseCase> {
        DefaultSaveDeckUseCase(
            letterPracticeRepository = get(),
            vocabPracticeRepository = get()
        )
    }

    factory<DeleteDeckUseCase> {
        DefaultDeleteDeckUseCase(
            letterPracticeRepository = get(),
            vocabPracticeRepository = get()
        )
    }

    multiplatformViewModel<DeckEditScreenContract.ViewModel> {
        DeckEditViewModel(
            viewModelScope = it.component1(),
            loadDeckEditLetterDataUseCase = get(),
            loadDeckEditVocabDataUseCase = get(),
            searchValidCharactersUseCase = get(),
            saveDeckUseCase = get(),
            deleteDeckUseCase = get(),
            analyticsManager = get()
        )
    }

}