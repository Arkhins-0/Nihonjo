package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState

@Composable
fun GrammarStudyScreen(
    pointIds: List<String>?,
    lessonSeen: Boolean = false,
    mainNavigationState: MainNavigationState,
    viewModel: GrammarStudyScreenContract.ViewModel = getMultiplatformViewModel()
) {

    LaunchedEffect(Unit) { viewModel.load(pointIds, lessonSeen) }

    GrammarStudyScreenUI(
        state = viewModel.state.collectAsState(),
        navigateBack = { mainNavigationState.navigateBack() },
        onQuizShown = { viewModel.onQuizShown(it) },
        onAnswered = { step, correct, picked -> viewModel.onAnswered(step, correct, picked) },
        onNext = { viewModel.next() }
    )

}
