package com.arkhins.nihonjo.presentation.preview.screen

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.theme.AppTheme
import com.arkhins.nihonjo.presentation.common.ui.kanji.PreviewKanji
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.DeckDashboardListMode
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.DeckDashboardListState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.LetterDeckDashboardItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.LetterDeckDashboardPracticeTypeItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.LetterDeckStudyProgress
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard.LettersDashboardScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard.LettersDashboardScreenUI
import kotlin.random.Random
import kotlin.time.Duration.Companion.days


private fun randomKanjiList(count: Int) = (0 until count).map { PreviewKanji.randomKanji() }

private fun randomStudyProgress(): LetterDeckStudyProgress {
    return LetterDeckStudyProgress(
        completed = randomKanjiList(Random.nextInt(1, 6)),
        due = randomKanjiList(Random.nextInt(1, 6)),
        new = randomKanjiList(Random.nextInt(1, 30)),
        dailyNew = emptyList(),
        dailyDue = emptyList(),
        all = emptyList()
    )
}

private fun getLoadedState(itemsCount: Int): ScreenState.Loaded {
    val practiceTypeItems = ScreenLetterPracticeType.entries
        .map { LetterDeckDashboardPracticeTypeItem(it, Random.nextBoolean()) }
    return ScreenState.Loaded(
        listState = DeckDashboardListState(
            items = (0 until itemsCount).map {
                LetterDeckDashboardItem(
                    deckId = Random.nextLong(),
                    title = "Grade $it",
                    position = 1,
                    elapsedSinceLastReview = 1.days,
                    writingProgress = randomStudyProgress(),
                    readingProgress = randomStudyProgress()
                )
            },
            sortByReviewTime = false,
            showDailyNewIndicator = true,
            mode = mutableStateOf(DeckDashboardListMode.Browsing),
        ),
        practiceTypeItems = practiceTypeItems,
        selectedPracticeTypeItem = mutableStateOf(practiceTypeItems.first()),
    )
}

@Composable
private fun ScreenPreview(
    state: ScreenState.Loaded = getLoadedState(10),
    useDarkTheme: Boolean = false,
) {
    AppTheme(useDarkTheme) {
        Surface {
            LettersDashboardScreenUI(
                state = rememberUpdatedState(newValue = state),
                mergeDecks = { },
                sortDecks = { },
                navigateToDeckDetails = {},
                navigateToDeckEdit = {},
                startQuickPractice = { _, _, _ -> },
                navigateToDeckPicker = {}
            )
        }
    }
}

@Preview
@Composable
private fun EmptyPreview() {
    ScreenPreview(
        state = getLoadedState(0)
    )
}

@Preview
@Composable
fun LightPreview() {
    ScreenPreview()
}

@Preview(device = Devices.PIXEL_C)
@Composable
private fun TabletDarkPreview() {
    ScreenPreview(useDarkTheme = true)
}