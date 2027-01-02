package com.arkhins.nihonjo.presentation.screen.main.screen.memory

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.onStart
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.WaitingKanji
import com.arkhins.nihonjo.core.course.WaitingReport
import com.arkhins.nihonjo.core.course.WaitingWord
import com.arkhins.nihonjo.core.course.WaitingWords
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStatCard
import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePrimaryButton
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.SideGroup
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.cardSide
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import org.koin.compose.koinInject

/** The way into "Waiting for kanji" from Progress, shown while any learned word waits. */
@Composable
fun WaitingWordsEntryRow(words: Int, kanji: Int, margin: Dp, onClick: () -> Unit) {
    SideGroup(cardSide(margin), Modifier.padding(top = 12.dp)) {
        ListRow(
            glyph = "待",
            title = "Waiting for kanji",
            detail = "${countOfWords(words)} you learned ${if (words == 1) "is" else "are"} still in kana, " +
                    "until ${if (kanji == 1) "1 kanji is" else "$kanji kanji are"} learned",
            color = StudyTint.Kanji.block,
            value = words.toString(),
            onClick = onClick
        )
    }
}

private fun countOfWords(count: Int): String = if (count == 1) "1 word" else "$count words"

/**
 * Waiting for kanji: the words learned in kana that are not in the word quiz yet, by the kanji they
 * wait for. A course word is shown and asked in kana until every kanji of it is learned; this page
 * shows how many words each kanji still to learn is part of, and how many it opens by itself, so
 * one kanji can be learned together with the words it makes. The kanji that opens the most is first.
 */
@Composable
fun WaitingWordsScreen(mainNavigationState: MainNavigationState) {
    val waitingWords = koinInject<WaitingWords>()
    val courseManager = koinInject<CourseManager>()
    // Read again when the page comes back from a lesson: the kanji just learned has left the list.
    val report by produceState<WaitingReport?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect { value = waitingWords.report() }
    }
    var open by rememberSaveable { mutableStateOf<String?>(null) }

    EditorialPage(
        title = "Waiting for kanji",
        glyph = "待",
        onBack = { mainNavigationState.navigateBack() },
        eyebrow = "Progress · words still in kana",
        scrollable = false
    ) {
        val loaded = report
        if (loaded == null) {
            Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@EditorialPage
        }
        if (loaded.words.isEmpty()) {
            Text(
                "No word is waiting. Every word you have learned is written with its kanji, and is in the word quiz.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 16.dp)
            )
            return@EditorialPage
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp)
        ) {
            item(key = "figures") {
                EditorialStatCard(
                    stats = listOf(
                        loaded.words.size.toString() to (if (loaded.words.size == 1) "word waiting" else "words waiting"),
                        loaded.kanji.size.toString() to "kanji to learn",
                        loaded.kanji.count { it.opens > 0 }.toString() to "open a word alone"
                    ),
                    margin = EditorialMargin - 8.dp
                )
            }
            item(key = "note") {
                Text(
                    "You learned these words in kana, because a kanji in them is not learned yet. A word turns to " +
                            "kanji, and joins the word quiz, once every kanji in it is learned. Tap a kanji to see its words.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 10.dp)
                )
            }
            item(key = "section") {
                EditorialSection(english = "Kanji, most words first", japanese = "漢字")
            }
            items(loaded.kanji, key = { it.kanji.toString() }) { kanji ->
                val name = kanji.kanji.toString()
                WaitingKanjiCard(
                    kanji = kanji,
                    expanded = open == name,
                    onToggle = { open = if (open == name) null else name },
                    onLearn = kanji.learnDeckId?.let { deckId ->
                        {
                            mainNavigationState.navigate(
                                MainDestination.LetterPractice(
                                    LetterPracticeScreenConfiguration(
                                        practiceType = if (loaded.writes) ScreenLetterPracticeType.Writing else ScreenLetterPracticeType.Reading,
                                        cards = listOf(LetterPracticeScreenConfiguration.Card(name, deckId)),
                                        startAtOnce = true
                                    )
                                )
                            )
                        }
                    },
                    onKanjiPage = { mainNavigationState.navigate(MainDestination.Info(InfoScreenData.Letter(name))) },
                    onWord = { word ->
                        mainNavigationState.navigate(
                            MainDestination.Info(InfoScreenData.Vocab(word.dictionaryId, word.kanji, word.kana))
                        )
                    }
                )
            }
        }
    }
}

/** What learning this kanji does, in one line: how many words it is in, and how many it opens by itself. */
private fun opensLine(kanji: WaitingKanji): String {
    val inWords = "In ${countOfWords(kanji.words.size)}"
    val opens = when (kanji.opens) {
        0 -> "opens none alone"
        kanji.words.size -> if (kanji.opens == 1) "opens it" else "opens all of them"
        else -> "opens ${kanji.opens} alone"
    }
    return "$inWords · $opens"
}

@Composable
private fun WaitingKanjiCard(
    kanji: WaitingKanji,
    expanded: Boolean,
    onToggle: () -> Unit,
    onLearn: (() -> Unit)?,
    onKanjiPage: () -> Unit,
    onWord: (WaitingWord) -> Unit
) {
    val haptic = rememberHaptic()
    val tint = StudyTint.Kanji
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 3.dp)
            .plainCard(RoundedCornerShape(22.dp))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .clickable { haptic(Haptic.Tick); onToggle() }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlyphTile(kanji.kanji.toString(), tint.block, 48.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = kanji.meaning.ifBlank { kanji.kanji.toString() },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = opensLine(kanji) + (kanji.level?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = kanji.words.size.toString(),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = tint.color
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Hide its words" else "Show its words",
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.outline
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                kanji.words.forEach { word -> WaitingWordRow(word, kanji.kanji, tint.color) { haptic(Haptic.Tick); onWord(word) } }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onLearn != null) {
                        CoursePrimaryButton(
                            text = "Learn ${kanji.kanji} now",
                            onClick = { haptic(Haptic.Press); onLearn() },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            color = tint.block
                        )
                    } else {
                        Text(
                            text = kanji.level?.let { "Taught in $it, a level you have not reached yet" } ?: "Not a kanji of your course",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(start = 4.dp)
                        )
                    }
                    TextButton(onClick = { haptic(Haptic.Tick); onKanjiPage() }, shape = CircleShape) {
                        Text("Kanji page", fontWeight = FontWeight.Bold, color = tint.color)
                    }
                }
            }
        }
    }
}

/** One waiting word: its kana as it is shown now, its kanji form with the kanji still missing in colour, its meaning. */
@Composable
private fun WaitingWordRow(word: WaitingWord, opened: Char, color: Color, onClick: () -> Unit) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val written = remember(word, color, quiet) {
        buildAnnotatedString {
            word.kanji.forEach { char ->
                if (char in word.missing) withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(char) }
                else withStyle(SpanStyle(color = quiet)) { append(char) }
            }
        }
    }
    val others = word.missing.filter { it != opened }
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = word.kana,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(text = written, fontFamily = MaterialTheme.japaneseFontFamily, fontSize = 15.sp, maxLines = 1)
            }
            Text(
                text = word.meaning,
                style = MaterialTheme.typography.bodySmall,
                color = quiet,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = if (others.isEmpty()) "opens" else "also ${others.joinToString("")}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            fontFamily = if (others.isEmpty()) null else MaterialTheme.japaneseFontFamily,
            color = if (others.isEmpty()) StudyTint.Sentences.color else quiet,
            maxLines = 1
        )
    }
}
