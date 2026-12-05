package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePageHeader
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard.LettersDashboardScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.vocab_dashboard.VocabDashboardScreen

/** Every kanji or word deck in one list, where decks can be sorted, merged and added. */
@Composable
fun ManageDecksScreen(kanji: Boolean, mainNavigationState: MainNavigationState) {
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            CoursePageHeader(
                title = if (kanji) "Kanji decks" else "Word decks",
                subtitle = if (kanji) "Your kanji decks and the course's" else "Your word decks and the course's",
                glyph = if (kanji) "字" else "語",
                onBack = { mainNavigationState.navigateBack() }
            )
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (kanji) LettersDashboardScreen(mainNavigationState = mainNavigationState)
                else VocabDashboardScreen(mainNavigationState = mainNavigationState)
            }
        }
    }
}
