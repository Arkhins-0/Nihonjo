package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list

import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.content.ContentUpdater
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState

@Composable
fun GrammarListScreen(
    levelNumber: Int,
    mainNavigationState: MainNavigationState,
    viewModel: GrammarListScreenContract.ViewModel = getMultiplatformViewModel()
) {

    val level = JlptLevel.of(levelNumber)

    LaunchedEffect(Unit) { viewModel.load(level) }
    val contentUpdater = koinInject<ContentUpdater>()

    GrammarListScreenUI(
        level = level,
        state = viewModel.state.collectAsState(),
        navigateBack = { mainNavigationState.navigateBack() },
        onPointClick = {
            contentUpdater.markSeen(it.id)
            mainNavigationState.navigate(MainDestination.GrammarPointInfo(it.id))
        }
    )

}
