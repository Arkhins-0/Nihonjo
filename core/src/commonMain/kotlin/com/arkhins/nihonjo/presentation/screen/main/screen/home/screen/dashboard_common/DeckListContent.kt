package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common

import com.arkhins.nihonjo.presentation.common.editorial.EditorialTabs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.ScreenPracticeType
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString

/**
 * Every kanji or word deck. A hero block holds the totals (decks, reviews waiting, new cards) and
 * the action for a new deck; under it a switch for the kind of practice the counts are for, then
 * the decks as one grouped list, each with its share done as a number and a bar.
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
            contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp)
        ) {
            item(key = "summary") {
                val shown = listState.items.map { deck -> deck.studyProgress.getValue(selected.value.practiceType) }
                val due = shown.sumOf { it.dailyDue.size }
                val new = if (listState.showDailyNewIndicator) shown.sumOf { it.dailyNew.size } else 0
                HeroBlock(
                    color = kind.block,
                    art = if (isKanji) "字" else "語",
                    modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp),
                    onClick = onNewDeck
                ) {
                    BlockEyebrow(if (isKanji) "Kanji decks" else "Word decks")
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        Figure(listState.items.size.toString(), "decks", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 38.sp)
                        Figure(due.toString(), "to review", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 38.sp)
                        Figure(new.toString(), "new", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 38.sp)
                    }
                    Spacer(Modifier.height(18.dp))
                    HeroPill(if (isKanji) "New kanji deck" else "New word deck")
                }
            }

            if (practiceTypes.size > 1) {
                item(key = "practice-types") {
                    Box(Modifier.padding(top = 14.dp)) { PracticeTypeSwitch(practiceTypes, selected, kind) }
                }
            }

            if (listState.items.isEmpty()) {
                item(key = "empty") {
                    EditorialNote(if (isKanji) "No kanji decks yet." else "No word decks yet.")
                }
            } else {
                item(key = "decks") {
                    ListGroup(Modifier.padding(top = 10.dp)) {
                        listState.items.forEach { deck ->
                            val progress = deck.studyProgress.getValue(selected.value.practiceType)
                            val tint = deckTint(deck.title, kind)
                            DeckRow(
                                title = deck.title,
                                detail = "${progress.all.size} ${if (isKanji) "kanji" else "words"} · " +
                                        lastStudiedText(deck.elapsedSinceLastReview),
                                glyph = deckGlyph(deck.title),
                                tint = tint,
                                fraction = progress.completionPercentage() / 100f,
                                new = if (listState.showDailyNewIndicator) progress.dailyNew.size else 0,
                                due = progress.dailyDue.size,
                                onClick = { onOpen(deck) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The kinds of practice side by side; the chosen one filled in the accent. */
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
