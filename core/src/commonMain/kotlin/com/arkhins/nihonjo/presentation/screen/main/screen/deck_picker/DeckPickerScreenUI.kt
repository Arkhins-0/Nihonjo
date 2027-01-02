package com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.app_data.WordClassification
import com.arkhins.nihonjo.core.japanese.CharacterClassification
import com.arkhins.nihonjo.presentation.common.detectUrlClick
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.jsonSaver
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseBackButton
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.DeckPickerScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.data.DeckPickerCategory
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.data.DeckPickerDeck
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.data.LetterDeckPickerDeck
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.data.VocabDeckPickerDeck

private val ContentMaxWidth = 640.dp

/**
 * Making a new deck: start empty with the hero block, or from a ready list, each category a
 * grouped card that opens to its lists. Set in the same blocks as the rest of the app.
 */
@Composable
fun DeckPickerScreenUI(
    state: State<ScreenState>,
    onUpButtonClick: () -> Unit,
    createEmpty: () -> Unit,
    onLetterDeckClick: (classification: CharacterClassification, title: String) -> Unit,
    onVocabDeckClick: (classification: WordClassification, title: String) -> Unit,
    onLinkClick: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(start = 4.dp, top = 4.dp)) { CourseBackButton(onUpButtonClick) }

        AnimatedContent(
            targetState = state.value,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) { screenState ->
            when (screenState) {
                ScreenState.Loading -> Box(Modifier.fillMaxSize().wrapContentSize()) { CircularProgressIndicator() }
                is ScreenState.Loaded -> LoadedState(
                    screenState = screenState,
                    createEmpty = createEmpty,
                    onLetterDeckClick = onLetterDeckClick,
                    onVocabDeckClick = onVocabDeckClick,
                    onLinkClick = onLinkClick
                )
            }
        }
    }
}

@Composable
private fun LoadedState(
    screenState: ScreenState.Loaded,
    createEmpty: () -> Unit,
    onLetterDeckClick: (classification: CharacterClassification, title: String) -> Unit,
    onVocabDeckClick: (classification: WordClassification, title: String) -> Unit,
    onLinkClick: (String) -> Unit
) {
    var expanded by rememberSaveable(stateSaver = jsonSaver()) { mutableStateOf(mapOf<Int, Boolean>()) }
    // Kanji lists (kana, JLPT, school grades, WaniKani) or word lists (JLPT and themed ones).
    val kanji = screenState.categories.any { category -> category.items.any { it is LetterDeckPickerDeck } }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxHeight().widthIn(max = ContentMaxWidth),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                EditorialHeader(
                    title = resolveString { deckPicker.title },
                    glyph = if (kanji) "字" else "語",
                    eyebrow = if (kanji) "New kanji deck" else "New word deck",
                    topPadding = 0.dp
                )
            }

            // The hero: the plain way, an empty deck you fill yourself.
            item {
                HeroBlock(
                    color = (if (kanji) StudyTint.Kanji else StudyTint.Words).block,
                    art = "空",
                    modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp),
                    onClick = createEmpty
                ) {
                    BlockEyebrow(if (kanji) "Kanji deck" else "Word deck")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Empty deck",
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        color = Color.White
                    )
                    Text(
                        text = if (kanji) "Pick your own kanji, one by one" else "Pick your own words, one by one",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Spacer(Modifier.height(18.dp))
                    HeroPill("Start empty")
                }
            }

            item { EditorialSection("Ready-made lists", "一覧") }

            screenState.categories.forEachIndexed { index, category ->
                val isExpanded = expanded[index] == true
                val tint = categoryTint(index)
                // Each category is one grouped card: its row, and its lists unfolding under it.
                item(key = "$index category") {
                    ListGroup(Modifier.animateItem().padding(bottom = 10.dp)) {
                        CategoryRow(
                            category = category,
                            tint = tint,
                            isExpanded = isExpanded,
                            onToggle = { expanded = expanded + (index to !isExpanded) }
                        )
                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column {
                                val description = resolveString(category.description)
                                ClickableText(
                                    text = description,
                                    onClick = { position -> description.detectUrlClick(position, onLinkClick) },
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 6.dp)
                                )
                                category.items.forEach { deck ->
                                    DeckRow(
                                        deck = deck,
                                        tint = tint,
                                        onLetterDeckClick = onLetterDeckClick,
                                        onVocabDeckClick = onVocabDeckClick
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!kanji) {
                item {
                    EditorialNote(
                        "Kana, school grade and WaniKani lists are kanji decks: " +
                                "Library → My decks → Kanji decks → New kanji deck.",
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            item {
                EditorialNote(
                    "After you make a deck, open it from Library and tap Study today. " +
                            "Its new cards and reviews also join the Study tab every day."
                )
            }
        }
    }
}

/** A category as the first row of its card: its mark, its name and how many lists, and an arrow that says it opens. */
@Composable
private fun CategoryRow(
    category: DeckPickerCategory,
    tint: StudyTint,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    val title = resolveString(category.title)
    ListRow(
        glyph = categoryGlyph(title),
        title = title,
        detail = if (category.items.size == 1) "1 list" else "${category.items.size} lists",
        color = tint.block,
        onClick = onToggle,
        trailing = {
            Icon(
                imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Collapse" else "Expand",
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.outline
            )
        }
    )
}

@Composable
private fun DeckRow(
    deck: DeckPickerDeck,
    tint: StudyTint,
    onLetterDeckClick: (classification: CharacterClassification, title: String) -> Unit,
    onVocabDeckClick: (classification: WordClassification, title: String) -> Unit
) {
    val title = resolveString(deck.title)
    ListRow(
        glyph = when (deck) {
            is LetterDeckPickerDeck -> deck.previewText
            is VocabDeckPickerDeck -> "語"
        },
        title = title,
        detail = when (deck) {
            is LetterDeckPickerDeck -> null
            is VocabDeckPickerDeck -> resolveString { deckPicker.vocabDeckItemWordsCountLabel(deck.wordsCount) }
        },
        color = tint.block,
        onClick = {
            when (deck) {
                is LetterDeckPickerDeck -> onLetterDeckClick(deck.classification, title)
                is VocabDeckPickerDeck -> onVocabDeckClick(deck.classification, title)
            }
        }
    )
}

/** Each category in its own study colour, its lists in the same one. */
private fun categoryTint(index: Int): StudyTint {
    val tints = listOf(StudyTint.Words, StudyTint.Sentences, StudyTint.Grammar, StudyTint.Dialogue, StudyTint.Skill, StudyTint.Kanji)
    return tints[index % tints.size]
}

/** A kanji standing in for each category, like the rest of the app's icons. */
private fun categoryGlyph(title: String): String = when {
    title.contains("Kana", ignoreCase = true) -> "あ"
    title.contains("JLPT", ignoreCase = true) -> "級"
    title.contains("Grade", ignoreCase = true) -> "校"
    title.contains("WaniKani", ignoreCase = true) -> "鰐"
    title.contains("Freq", ignoreCase = true) -> "頻"
    title.contains("Other", ignoreCase = true) -> "他"
    else -> "類"
}
