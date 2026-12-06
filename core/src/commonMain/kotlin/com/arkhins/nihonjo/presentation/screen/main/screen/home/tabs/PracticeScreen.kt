package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import com.arkhins.nihonjo.presentation.common.editorial.PartRow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.course.ConfusionNotebook
import com.arkhins.nihonjo.core.course.Confusion
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.core.srs.StudyMemory
import com.arkhins.nihonjo.core.srs.TroubleSpots
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.PartTile
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseContentMaxWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.countOf
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import kotlinx.coroutines.flow.onStart
import org.koin.compose.koinInject

/** The mock exam's card: Nihonjo red into a deep red. */
private val ExamGradient = Brush.linearGradient(listOf(Color(0xFFE8304F), Color(0xFF8A0E2E)))

/** The reading card: green into a deep green. */
private val ReadingGradient = Brush.linearGradient(listOf(Color(0xFF1FA463), Color(0xFF0D6B3E)))

/** The listening card: violet into a deep violet. */
private val ListeningGradient = Brush.linearGradient(listOf(Color(0xFF8A5CF6), Color(0xFF4B2A9E)))

/**
 * Practice: what tests and trains rather than teaches. A mock exam, listening, and the kanji
 * and words that keep being answered "Again", practised on their own.
 */
@Composable
fun PracticeScreen(mainNavigationState: MainNavigationState) {

    // Trouble spots come from the review history, read again after every practice.
    val courseManager = koinInject<CourseManager>()
    val studyMemory = koinInject<StudyMemory>()
    val spots by produceState<TroubleSpots?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect { value = studyMemory.troubleSpots() }
    }
    val level by produceState<String?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect {
            value = runCatching { courseManager.dashboard()?.currentLevel?.label }.getOrNull()
        }
    }
    val speechAvailability by koinInject<JapaneseSpeech>().availability.collectAsState()

    val missedKanji = spots?.letters?.values?.flatten()?.distinctBy { it.key.itemKey }.orEmpty()
    val missedWords = spots?.words.orEmpty().filter { it.word != null }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxHeight().widthIn(max = CourseContentMaxWidth),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                EditorialHeader(title = "Practice", glyph = "練", eyebrow = "Tests, listening, reading and weak spots")
            }

            item {
                PracticeHero(
                    glyph = "試",
                    title = "Mock exam",
                    detail = level?.let { "A JLPT $it-style test with a score and pass or fail, or a test of your own" }
                        ?: "A JLPT-style test with a score and pass or fail, or a test of your own",
                    action = "Start a test",
                    background = ExamGradient,
                    onClick = { mainNavigationState.navigate(MainDestination.Exam) }
                )
            }

            if (speechAvailability != SpeechAvailability.Unavailable) {
                item {
                    PracticeHero(
                        glyph = "聴",
                        title = "Listening",
                        detail = if (speechAvailability == SpeechAvailability.NeedsInstall) {
                            "Needs the phone's Japanese voice: open to install it"
                        } else {
                            "Words, numbers, sentences and conversations, spoken, then a question"
                        },
                        action = "Listen",
                        background = ListeningGradient,
                        onClick = { mainNavigationState.navigate(MainDestination.Listening) }
                    )
                }
            }

            item {
                PracticeHero(
                    glyph = "読",
                    title = "Read anything",
                    detail = "Paste Japanese text: furigana over its kanji and the meaning of any word you tap",
                    action = "Read",
                    background = ReadingGradient,
                    onClick = { mainNavigationState.navigate(MainDestination.Reader) }
                )
            }

            item { EditorialSection("Weak spots", "弱") }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                        .padding(horizontal = EditorialMargin - 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PartTile(
                        glyph = missedKanji.firstOrNull()?.key?.itemKey ?: "字",
                        title = "Kanji",
                        detail = if (missedKanji.isEmpty()) "None missed often"
                        else countOf(missedKanji.size, "kanji", "kanji") + " · " +
                                missedKanji.take(5).joinToString(" ") { it.key.itemKey },
                        tint = StudyTint.Kanji,
                        state = if (missedKanji.isEmpty()) TileState.Done else TileState.Open,
                        onClick = if (missedKanji.isEmpty()) null else {
                            {
                                mainNavigationState.navigate(
                                    MainDestination.LetterPractice(
                                        LetterPracticeScreenConfiguration(
                                            practiceType = ScreenLetterPracticeType.Reading,
                                            cards = missedKanji.map {
                                                LetterPracticeScreenConfiguration.Card(it.key.itemKey, it.deckId)
                                            },
                                            startAtOnce = true
                                        )
                                    )
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    PartTile(
                        glyph = "語",
                        title = "Words",
                        detail = if (missedWords.isEmpty()) "None missed often"
                        else countOf(missedWords.size, "word") + " · " + missedWords.take(3)
                            .mapNotNull { it.word?.data?.let { d -> d.kanjiReading ?: d.kanaReading } }
                            .joinToString("、"),
                        tint = StudyTint.Words,
                        state = if (missedWords.isEmpty()) TileState.Done else TileState.Open,
                        onClick = if (missedWords.isEmpty()) null else {
                            {
                                mainNavigationState.navigate(
                                    MainDestination.VocabPractice(
                                        VocabPracticeScreenConfiguration(
                                            cards = missedWords.mapNotNull { spot ->
                                                spot.word?.let { VocabPracticeScreenConfiguration.Card(it.cardId, it.deckId) }
                                            },
                                            practiceType = ScreenVocabPracticeType.Flashcard,
                                            startAtOnce = true
                                        )
                                    )
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }

            item {
                PartRow(
                    glyph = "似",
                    title = "Grammar look-alikes",
                    detail = "は or が, ば, たら, と or なら and more: the rules side by side, then which one fits",
                    tint = StudyTint.Grammar,
                    modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp, vertical = 5.dp),
                    onClick = { mainNavigationState.navigate(MainDestination.Lookalikes) }
                )
            }

            item {
                PartRow(
                    glyph = "数",
                    title = "Counters, dates and times",
                    detail = "いっぽん, みっか, よじ: the numbers that change their sound, read and heard",
                    tint = StudyTint.Skill,
                    modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp, vertical = 5.dp),
                    onClick = { mainNavigationState.navigate(MainDestination.Numbers) }
                )
            }

            item {
                // The grammar choices picked where another belonged, kept with their reasons.
                val notebook = koinInject<ConfusionNotebook>()
                var mixUps by remember { mutableStateOf<List<Confusion>>(emptyList()) }
                LaunchedEffect(Unit) { notebook.changesFlow.collect { mixUps = notebook.entries() } }
                PartRow(
                    glyph = "迷",
                    title = "Grammar mix-ups",
                    tint = StudyTint.Dialogue,
                    modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp, vertical = 5.dp),
                    detail = if (mixUps.isEmpty()) "None yet: wrong grammar choices are kept here with their reasons"
                    else countOf(mixUps.size, "mix-up") + " · " + mixUps.take(3).joinToString("、") {
                        stripFuriganaMarkup(it.picked) + "→" + stripFuriganaMarkup(it.answer)
                    },
                    state = if (mixUps.isEmpty()) TileState.Done else TileState.Open,
                    onClick = { mainNavigationState.navigate(MainDestination.ConfusionNotebook) }
                )
            }

            item {
                EditorialNote(
                    "Weak spots are the kanji and words you answer \"Again\" most, practised on their own. " +
                            "They show up here as you study.",
                    Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

/**
 * A big gradient card: the kanji large and faint at the right, the title, a line under it
 * and a white pill to start.
 */
@Composable
private fun PracticeHero(
    glyph: String,
    title: String,
    detail: String,
    action: String,
    background: Brush,
    onClick: () -> Unit
) {
    val haptic = rememberHaptic()
    Box(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(background)
            .clickable { haptic(Haptic.Tick); onClick() }
            .heightIn(min = 168.dp)
            .clipToBounds()
    ) {
        Text(
            text = glyph,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 132.sp,
            color = Color.White.copy(alpha = 0.16f),
            modifier = Modifier.align(Alignment.CenterEnd).offset(x = 18.dp)
        )
        Column(Modifier.padding(20.dp).padding(end = 60.dp)) {
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.clip(CircleShape).background(Color.White)
                    .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(action, fontWeight = FontWeight.Bold, color = Color(0xFF1E1A1C))
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward, null,
                    Modifier.padding(start = 6.dp).size(18.dp), Color(0xFF1E1A1C)
                )
            }
        }
    }
}
