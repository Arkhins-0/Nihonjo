package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.Confusion
import com.arkhins.nihonjo.core.course.ConfusionNotebook
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.core.srs.StudyMemory
import com.arkhins.nihonjo.core.srs.TroubleSpots
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.ColorBlock
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseContentMaxWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import kotlinx.coroutines.flow.onStart
import org.koin.compose.koinInject

/**
 * Practice: what tests and trains rather than teaches. The mock exam as the page's one solid
 * block, listening and the reader as two colour blocks, the weak spots with their counts set big,
 * then the drills as one grouped list.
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

    // The grammar choices picked where another belonged, kept with their reasons.
    val notebook = koinInject<ConfusionNotebook>()
    var mixUps by remember { mutableStateOf<List<Confusion>>(emptyList()) }
    LaunchedEffect(Unit) { notebook.changesFlow.collect { mixUps = notebook.entries() } }

    val side = Modifier.padding(horizontal = EditorialMargin - 8.dp)

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxHeight().widthIn(max = CourseContentMaxWidth),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                EditorialHeader(title = "Practice", glyph = "練習", eyebrow = "Tests, listening, reading and weak spots")
            }

            // The mock exam: the one solid block of the page.
            item {
                HeroBlock(
                    color = StudyTint.Kanji.block,
                    art = "試",
                    modifier = side.padding(vertical = 5.dp),
                    onClick = { mainNavigationState.navigate(MainDestination.Exam) }
                ) {
                    BlockEyebrow(level?.let { "JLPT $it style" } ?: "JLPT style")
                    Text(
                        text = "Mock exam",
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp,
                        color = Color.White,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    Text(
                        text = "A full test with a score and pass or fail, or a test of your own",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp, end = 64.dp)
                    )
                    Spacer(Modifier.height(18.dp))
                    HeroPill("Start a test")
                }
            }

            // Listening and the reader side by side. Listening needs the phone's Japanese voice:
            // with none, the reader takes the whole row.
            val listens = speechAvailability != SpeechAvailability.Unavailable
            item { EditorialSection(if (listens) "Listen and read" else "Read", if (listens) "聴・読" else "読解") }

            item {
                val openReader = { mainNavigationState.navigate(MainDestination.Reader) }
                if (listens) {
                    Row(
                        modifier = side.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ColorBlock(
                            glyph = "聴",
                            title = "Listening",
                            detail = if (speechAvailability == SpeechAvailability.NeedsInstall) {
                                "Needs the Japanese voice: open to install"
                            } else {
                                "Spoken Japanese, then a question"
                            },
                            color = StudyTint.Dialogue.block,
                            onClick = { mainNavigationState.navigate(MainDestination.Listening) },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        ColorBlock(
                            glyph = "読",
                            title = "Read anything",
                            detail = "Paste text: furigana and meanings",
                            color = StudyTint.Sentences.block,
                            onClick = openReader,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                } else {
                    ColorBlock(
                        glyph = "読",
                        title = "Read anything",
                        detail = "Paste Japanese text: furigana over its kanji and the meaning of any word you tap",
                        color = StudyTint.Sentences.block,
                        minHeight = 132.dp,
                        onClick = openReader,
                        modifier = side.fillMaxWidth().padding(vertical = 5.dp)
                    )
                }
            }

            item { EditorialSection("Weak spots", "弱") }

            // How many kanji and words are missed often, set big: a tap practises just those.
            item {
                Row(
                    modifier = side.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ColorBlock(
                        glyph = missedKanji.firstOrNull()?.key?.itemKey ?: "字",
                        figure = missedKanji.size.toString(),
                        title = "Kanji",
                        detail = if (missedKanji.isEmpty()) "None missed often"
                        else missedKanji.take(5).joinToString(" ") { it.key.itemKey },
                        color = StudyTint.Kanji.block,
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
                        modifier = Modifier.weight(1f).fillMaxHeight().alpha(if (missedKanji.isEmpty()) 0.5f else 1f)
                    )
                    ColorBlock(
                        glyph = "語",
                        figure = missedWords.size.toString(),
                        title = "Words",
                        detail = if (missedWords.isEmpty()) "None missed often"
                        else missedWords.take(3)
                            .mapNotNull { it.word?.data?.let { d -> d.kanjiReading ?: d.kanaReading } }
                            .joinToString("、"),
                        color = StudyTint.Words.block,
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
                        modifier = Modifier.weight(1f).fillMaxHeight().alpha(if (missedWords.isEmpty()) 0.5f else 1f)
                    )
                }
            }

            item {
                ListGroup(Modifier.padding(vertical = 5.dp)) {
                    ListRow(
                        glyph = "迷",
                        title = "Grammar mix-ups",
                        detail = if (mixUps.isEmpty()) "None yet: wrong grammar choices are kept here with their reasons"
                        else mixUps.take(3).joinToString("、") {
                            stripFuriganaMarkup(it.picked) + "→" + stripFuriganaMarkup(it.answer)
                        },
                        color = StudyTint.Grammar.block,
                        value = if (mixUps.isEmpty()) null else mixUps.size.toString(),
                        state = if (mixUps.isEmpty()) TileState.Done else TileState.Open,
                        onClick = { mainNavigationState.navigate(MainDestination.ConfusionNotebook) }
                    )
                }
            }

            item { EditorialSection("Drills", "演習") }

            item {
                ListGroup(Modifier.padding(vertical = 5.dp)) {
                    ListRow(
                        glyph = "似",
                        title = "Grammar look-alikes",
                        detail = "は or が, ば, たら, と or なら: the rules side by side, then which one fits",
                        color = StudyTint.Grammar.block,
                        onClick = { mainNavigationState.navigate(MainDestination.Lookalikes) }
                    )
                    ListRow(
                        glyph = "数",
                        title = "Counters, dates and times",
                        detail = "いっぽん, みっか, よじ: the numbers that change their sound, read and heard",
                        color = StudyTint.Skill.block,
                        onClick = { mainNavigationState.navigate(MainDestination.Numbers) }
                    )
                }
            }

            item {
                EditorialNote(
                    "Weak spots are the kanji and words you answer \"Again\" most, practised on their own, " +
                            "and the grammar choices you mixed up. They show up here as you study.",
                    Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}
