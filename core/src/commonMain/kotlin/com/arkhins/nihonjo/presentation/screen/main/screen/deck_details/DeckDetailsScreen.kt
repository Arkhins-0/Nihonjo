package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.DeckDetailsScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.DeckEditScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenData

@Composable
fun DeckDetailsScreen(
    configuration: DeckDetailsScreenConfiguration,
    mainNavigationState: MainNavigationState,
    viewModel: DeckDetailsScreenContract.ViewModel = getMultiplatformViewModel(),
) {

    LaunchedEffect(Unit) {
        viewModel.loadData(configuration)
    }

    val state = viewModel.state.collectAsState()
    val studyToday = rememberDeckStudyToday(configuration, state)

    DeckDetailsScreenUI(
        state = state,
        studyToday = studyToday,
        startStudyToday = { mainNavigationState.navigate(it) },
        navigateUp = { mainNavigationState.navigateBack() },
        navigateToDeckEdit = {
            val deckEditConfiguration = when (configuration) {
                is DeckDetailsScreenConfiguration.LetterDeck -> {
                    DeckEditScreenConfiguration.LetterDeck.Edit(
                        title = viewModel.state.value.let { it as ScreenState.Loaded }.title,
                        letterDeckId = configuration.deckId
                    )
                }

                is DeckDetailsScreenConfiguration.VocabDeck -> {
                    DeckEditScreenConfiguration.VocabDeck.Edit(
                        title = viewModel.state.value.let { it as ScreenState.Loaded }.title,
                        vocabDeckId = configuration.deckId
                    )
                }
            }
            mainNavigationState.navigate(MainDestination.DeckEdit(deckEditConfiguration))
        },
        navigateToCharacterDetails = {
            val screenData = InfoScreenData.Letter(it)
            mainNavigationState.navigate(MainDestination.Info(screenData))
        },
        navigateToCardDetails = {
            val screenData = it.data.card.data
                .run { InfoScreenData.Vocab(dictionaryId, kanjiReading, kanaReading) }
            mainNavigationState.navigate(MainDestination.Info(screenData))
        },
        startGroupReview = { group ->
            val reviewConfiguration = viewModel.getPracticeConfiguration(group)
            mainNavigationState.navigate(reviewConfiguration)
        },
        startMultiselectReview = {
            val reviewConfiguration = viewModel.getMultiselectPracticeConfiguration()
            mainNavigationState.navigate(reviewConfiguration)
        }
    )

}
