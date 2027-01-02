package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.DeckDetailsApplyFilterUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.DeckDetailsApplySortUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.DeckDetailsCreateLetterGroupsUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.DeckDetailsGetConfigurationUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.DefaultDeckDetailsApplyFilterUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.DefaultDeckDetailsApplySortUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.DefaultDeckDetailsCreateLetterGroupsUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.DefaultDeckDetailsGetConfigurationUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.DefaultGetDeckDetailsVisibleDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.DefaultSubscribeOnDeckDetailsDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.DefaultSubscribeOnVocabDeckDetailsDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.DefaultUpdateDeckDetailsConfigurationUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.GetDeckDetailsVisibleDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.SubscribeOnDeckDetailsDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.SubscribeOnVocabDeckDetailsDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.UpdateDeckDetailsConfigurationUseCase

val deckDetailsScreenModule = module {

    multiplatformViewModel<DeckDetailsScreenContract.ViewModel> {
        DeckDetailsViewModel(
            viewModelScope = it.component1(),
            subscribeOnLettersDataUseCase = get(),
            subscribeOnVocabDataUseCase = get(),
            getConfigurationUseCase = get(),
            updateConfigurationUseCase = get(),
            getVisibleDataUseCase = get(),
            analyticsManager = get()
        )
    }

    factory<SubscribeOnDeckDetailsDataUseCase> {
        DefaultSubscribeOnDeckDetailsDataUseCase(
            letterSrsManager = get(),
            appDataRepository = get(),
            appPreferences = get(),
            timeUtils = get()
        )
    }

    factory<SubscribeOnVocabDeckDetailsDataUseCase> {
        DefaultSubscribeOnVocabDeckDetailsDataUseCase(
            vocabSrsManager = get(),
            vocabPracticeRepository = get(),
            appDataRepository = get(),
            courseWordForms = get()
        )
    }

    factory<DeckDetailsGetConfigurationUseCase> {
        DefaultDeckDetailsGetConfigurationUseCase(
            repository = get()
        )
    }

    factory<UpdateDeckDetailsConfigurationUseCase> {
        DefaultUpdateDeckDetailsConfigurationUseCase(
            appPreferences = get()
        )
    }

    factory<DeckDetailsCreateLetterGroupsUseCase> {
        DefaultDeckDetailsCreateLetterGroupsUseCase()
    }

    factory<DeckDetailsApplyFilterUseCase> {
        DefaultDeckDetailsApplyFilterUseCase()
    }

    factory<DeckDetailsApplySortUseCase> {
        DefaultDeckDetailsApplySortUseCase()
    }

    factory<GetDeckDetailsVisibleDataUseCase> {
        DefaultGetDeckDetailsVisibleDataUseCase(
            applyFilterUseCase = get(),
            applySortUseCase = get(),
            createGroupsUseCase = get()
        )
    }


}