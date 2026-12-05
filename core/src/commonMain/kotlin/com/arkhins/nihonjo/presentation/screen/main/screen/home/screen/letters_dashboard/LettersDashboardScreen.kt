package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard

import androidx.compose.runtime.Composable
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.DeckEditScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.data.DeckPickerScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration

@Composable
fun LettersDashboardScreen(
    mainNavigationState: MainNavigationState,
    viewModel: LettersDashboardScreenContract.ViewModel = getMultiplatformViewModel()
) {

    LettersDashboardScreenUI(
        state = viewModel.state,
        navigateToDeckDetails = {
            val configuration = DeckDetailsScreenConfiguration.LetterDeck(it.deckId)
            mainNavigationState.navigate(MainDestination.DeckDetails(configuration))
        },
        navigateToDeckPicker = {
            val destination = MainDestination.DeckPicker(DeckPickerScreenConfiguration.Letters)
            mainNavigationState.navigate(destination)
        }
    )

}
