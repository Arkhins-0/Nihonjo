package com.arkhins.nihonjo.presentation.preview.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.tooling.preview.Preview
import com.arkhins.nihonjo.presentation.common.PaginatableJapaneseWordList
import com.arkhins.nihonjo.presentation.common.theme.AppTheme
import com.arkhins.nihonjo.presentation.common.ui.kanji.PreviewKanji
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.data.RadicalSearchState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.ui.SearchScreenUI

@Composable
private fun GenericPreview(
    screenState: ScreenState
) {
    AppTheme {
        SearchScreenUI(
            state = rememberUpdatedState(screenState),
            radicalsState = rememberUpdatedState(RadicalSearchState.random()),
            onSubmitInput = {},
            onRadicalsSectionExpanded = {},
            onRadicalsSelected = {},
            onCharacterClick = {},
            onWordClick = {},
            onScrolledToEnd = {},
            onWordFeedback = {}
        )
    }
}

@Preview
@Composable
private fun EmptyStatePreview() {
    GenericPreview(
        screenState = ScreenState(
            isLoading = true,
            characters = emptyList(),
            words = rememberUpdatedState(PaginatableJapaneseWordList(0, emptyList())),
            query = ""
        )
    )
}

@Preview(showBackground = true)
@Composable
private fun LoadedStatePreview() {
    GenericPreview(
        screenState = ScreenState(
            isLoading = false,
            characters = (0 until 10).map { PreviewKanji.randomKanji() },
            words = rememberUpdatedState(
                PaginatableJapaneseWordList(200, PreviewKanji.randomWords(20))
            ),
            query = ""
        )
    )
}