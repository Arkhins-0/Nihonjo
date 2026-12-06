package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_point

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState

@Composable
fun GrammarPointScreen(
    pointId: String,
    mainNavigationState: MainNavigationState,
    viewModel: GrammarPointScreenContract.ViewModel = getMultiplatformViewModel()
) {

    LaunchedEffect(Unit) { viewModel.load(pointId) }

    GrammarPointScreenUI(
        state = viewModel.state.collectAsState(),
        navigateBack = { mainNavigationState.navigateBack() },
        onPractise = { mainNavigationState.navigate(MainDestination.GrammarStudy(listOf(pointId), lessonSeen = true)) }
    )

}
