package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common

import com.arkhins.nihonjo.presentation.common.editorial.EditorialTabs
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.ScreenPracticeType
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.PartCard
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString

/**
 * Every kanji or word deck: a switch for the kind of practice the counts are for, each deck
 * as a card in its level's colour that opens the deck, and a card for a new deck.
 */
@Composable
fun <T : ScreenPracticeType> DeckListContent(
    listState: DeckDashboardListState,
    practiceTypes: List<DeckDashboardPracticeTypeItem<T>>,
    selected: MutableState<DeckDashboardPracticeTypeItem<T>>,
    isKanji: Boolean,
    onOpen: (DeckDashboardItem) -> Unit,
    onNewDeck: () -> Unit,
) {
    val kind = if (isKanji) StudyTint.Kanji else StudyTint.Words
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 600.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            if (practiceTypes.size > 1) {
                item(key = "practice-types") {
                    PracticeTypeSwitch(practiceTypes, selected, kind)
                }
            }

            if (listState.items.isEmpty()) {
                item(key = "empty") {
                    EditorialNote(if (isKanji) "No kanji decks yet." else "No word decks yet.")
                }
            }

            items(listState.items, key = { it.deckId }) { deck ->
                val progress = deck.studyProgress.getValue(selected.value.practiceType)
                val tint = deckTint(deck.title, kind)
                DeckCardSurface(tint = tint) {
                    DeckCardHeader(
                        title = deck.title,
                        detail = "${progress.all.size} ${if (isKanji) "kanji" else "words"} · " +
                                lastStudiedText(deck.elapsedSinceLastReview),
                        fraction = progress.completionPercentage() / 100f,
                        tint = tint,
                        new = if (listState.showDailyNewIndicator) progress.dailyNew.size else 0,
                        due = progress.dailyDue.size,
                        onClick = { onOpen(deck) }
                    )
                }
            }

            item(key = "new-deck") {
                Box(Modifier.padding(top = 10.dp)) {
                    PartCard(
                        glyph = "+",
                        title = if (isKanji) "New kanji deck" else "New word deck",
                        detail = if (isKanji) "From a ready list, or kanji you pick" else "From a ready list, or words you pick",
                        tint = kind,
                        onClick = onNewDeck
                    )
                }
            }
        }
    }
}

/** The kinds of practice side by side; the chosen one filled in the part's colour. */
@Composable
private fun <T : ScreenPracticeType> PracticeTypeSwitch(
    practiceTypes: List<DeckDashboardPracticeTypeItem<T>>,
    selected: MutableState<DeckDashboardPracticeTypeItem<T>>,
    tint: StudyTint,
) {
    // The same word tabs as a deck's own page.
    val titles = practiceTypes.associateWith { resolveString(it.practiceType.titleResolver) }
    EditorialTabs(
        options = practiceTypes,
        selected = practiceTypes.firstOrNull { it.practiceType == selected.value.practiceType } ?: selected.value,
        label = { titles.getValue(it) },
        onSelect = { selected.value = it },
        modifier = Modifier.padding(vertical = 4.dp)
    )
}
