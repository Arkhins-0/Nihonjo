package com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenData
import com.arkhins.nihonjo.presentation.screen.main.screen.vocab_card.SuggestedVocabCardData
import com.arkhins.nihonjo.presentation.screen.main.screen.vocab_card.VocabCardScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.vocab_card.VocabCardScreenMode

@Composable
fun DeckEditScreen(
    configuration: DeckEditScreenConfiguration,
    mainNavigationState: MainNavigationState,
    viewModel: DeckEditScreenContract.ViewModel = getMultiplatformViewModel()
) {

    LaunchedEffect(Unit) {
        viewModel.initialize(configuration)

        val result = VocabCardScreenContract.VocabCardResultStorage.consumeResult()
        if (result != null) viewModel.notifyVocabCardResult(result)
    }

    DeckEditScreenUI(
        configuration = configuration,
        state = viewModel.state.collectAsState(),
        navigateBack = { mainNavigationState.navigateBack() },
        submitSearch = { viewModel.searchCharacters(it) },
        dismissSearchResult = { viewModel.dismissSearchResult() },
        onItemClick = {

            val screenData = when (it) {
                is LetterDeckEditListItem -> InfoScreenData.Letter(it.character)
                is VocabDeckEditListItem -> {
                    val cardData = it.resultCardData.value
                    InfoScreenData.Vocab(
                        id = cardData.dictionaryId,
                        kanjiReading = cardData.kanjiReading,
                        kanaReading = cardData.kanaReading
                    )
                }
            }
            mainNavigationState.navigate(MainDestination.Info(screenData))
        },
        toggleRemoval = { viewModel.toggleRemoval(it) },
        editItem = {
            val destination = MainDestination.VocabCard(
                screenMode = VocabCardScreenMode.Edit(it.index),
                cardData = SuggestedVocabCardData(
                    cardId = it.savedVocabCard?.cardId,
                    cardData = it.resultCardData.value,
                    useDictionaryMeaningByDefault = true
                )
            )
            mainNavigationState.navigate(destination)
        },
        saveChanges = { viewModel.saveDeck() },
        deleteDeck = { viewModel.deleteDeck() },
        addNewVocabCardClick = {
            val destination = MainDestination.VocabCard(
                screenMode = VocabCardScreenMode.New,
                cardData = SuggestedVocabCardData()
            )
            mainNavigationState.navigate(destination)
        },
        onCompleted = {
            when {
                configuration is DeckEditScreenConfiguration.EditExisting && !it.wasDeleted -> {
                    mainNavigationState.navigateBack()
                }

                else -> mainNavigationState.popUpToHome()
            }
        },
    )

}
