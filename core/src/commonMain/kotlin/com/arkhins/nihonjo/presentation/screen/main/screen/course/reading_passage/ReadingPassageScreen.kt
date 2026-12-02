package com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_passage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState

@Composable
fun ReadingPassageScreen(
    passageId: String,
    mainNavigationState: MainNavigationState,
    viewModel: ReadingPassageScreenContract.ViewModel = getMultiplatformViewModel()
) {

    LaunchedEffect(Unit) { viewModel.load(passageId) }

    ReadingPassageScreenUI(
        state = viewModel.state.collectAsState(),
        navigateBack = { mainNavigationState.navigateBack() },
        onAnswerSelected = { question, choice -> viewModel.selectAnswer(question, choice) },
        onCheckAnswers = { viewModel.checkAnswers() }
    )

}
