package com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState

@Composable
fun ReadingListScreen(
    levelNumber: Int,
    mainNavigationState: MainNavigationState,
    viewModel: ReadingListScreenContract.ViewModel = getMultiplatformViewModel()
) {

    val level = JlptLevel.of(levelNumber)

    LaunchedEffect(Unit) { viewModel.load(level) }

    ReadingListScreenUI(
        level = level,
        state = viewModel.state.collectAsState(),
        navigateBack = { mainNavigationState.navigateBack() },
        onPassageClick = { mainNavigationState.navigate(MainDestination.ReadingPassage(it.id)) }
    )

}
