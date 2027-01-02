package com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_passage

import androidx.compose.runtime.LaunchedEffect
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.NewWordsRow
import com.arkhins.nihonjo.core.course.SentenceWord
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.AnswerWhy
import com.arkhins.nihonjo.presentation.common.editorial.ColorBurst
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.rememberLazyListState
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.presentation.common.ui.PulseBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import org.koin.compose.koinInject
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.ReadingQuestion
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeakText
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import com.arkhins.nihonjo.core.speech.speakTextOfWord
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.ChoiceState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseCard
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseChoice
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseJapaneseText
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.NoticeCard
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.ProvideKnownKanji
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLevelBadge
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePage
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePrimaryButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseSectionTitle
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.FuriganaToggle
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.readingKindLabel
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_passage.ReadingPassageScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.TintedPlayButton

@Composable
fun ReadingPassageScreenUI(
    state: State<ScreenState>,
    navigateBack: () -> Unit,
    onAnswerSelected: (question: Int, choice: Int) -> Unit,
    onCheckAnswers: () -> Unit
) {
    var showFurigana by rememberSaveable { mutableStateOf(true) }
    var showTranslation by rememberSaveable { mutableStateOf(false) }
    val green = StudyTint.Sentences
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // Readings show only over kanji not met yet; the toggle still hides them all.
    ProvideKnownKanji {
    Box(Modifier.fillMaxSize()) {
    CoursePage(
        title = "Reading",
        glyph = "読",
        onBack = navigateBack,
        actions = { FuriganaToggle(showFurigana, tint = green) { showFurigana = !showFurigana } },
        listState = listState
    ) {
        when (val current = state.value) {
            ScreenState.Loading -> item { CourseLoading(Modifier.padding(top = 48.dp)) }

            ScreenState.NotFound -> item {
                Text(
                    text = "This passage is not in this version.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp)
                )
            }

            is ScreenState.Loaded -> {
                val passage = current.passage
                val checked = current.checked.value

                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CourseLevelBadge(current.level, tinted = true)
                            Text(
                                text = readingKindLabel(passage.kind),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        CourseJapaneseText(
                            markup = passage.title,
                            showFurigana = showFurigana,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        // The words not studied yet, before the text: reading at your level teaches them first.
                        NewWordsRow(remember(passage) {
                            passage.vocab.map { SentenceWord(w = it.word, r = it.reading, en = it.meaning) }
                        })
                        val paragraphs = remember(passage) { passage.text.split("\n").filter { it.isNotBlank() } }
                        val isNotice = passage.kind == "notice"
                        if (isNotice) {
                            // Searched for what a question needs, not read through: drawn as the sheet it is.
                            Text(
                                text = "In the test, read the questions first, then look for what they need.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            NoticeCard(text = passage.text, showFurigana = showFurigana)
                        }
                        // Read aloud paragraph by paragraph, each as one line, so the one being said
                        // lights up: reading along while listening. A notice too, line by line.
                        val readAloud = remember(passage) {
                            speakTextOfMarkup(paragraphs.joinToString("\n")).copy(voices = List(paragraphs.size) { "N" })
                        }
                        ReadAloudPlayer(text = readAloud, tint = green)
                        val speech = koinInject<JapaneseSpeech>()
                        val readingAloud = speech.speaking.collectAsState().value == readAloud
                        val lineBeingRead = speech.speakingLine.collectAsState().value.takeIf { readingAloud }
                        // A little larger than body text; the line height is left to make room for furigana.
                        val passageStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp)
                        if (!isNotice) paragraphs.forEachIndexed { index, paragraph ->
                            val lit = lineBeingRead == index
                            Row(
                                verticalAlignment = Alignment.Top,
                                // Not clipped: a reading at the start of a line may hang a little to the left.
                                modifier = Modifier.background(if (lit) green.soft else Color.Transparent, RoundedCornerShape(16.dp))
                            ) {
                                CourseJapaneseText(paragraph, showFurigana, Modifier.weight(1f), style = passageStyle)
                                // One paragraph alone, when the passage has more than one.
                                if (paragraphs.size > 1) {
                                    PlayButton(
                                        text = remember(paragraph) { speakTextOfMarkup(paragraph) },
                                        tint = MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                    }
                }

                if (passage.vocab.isNotEmpty()) item {
                    CourseCard(Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp)) {
                        Text(
                            text = "Words",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            passage.vocab.forEach { word ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = if (word.reading == word.word) word.word else "${word.word}（${word.reading}）",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontFamily = MaterialTheme.japaneseFontFamily,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = word.meaning,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PlayButton(
                                        text = remember(word) { speakTextOfWord(word.reading, word.word) },
                                        tint = MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                    }
                }

                // Down to the questions, in green, once the passage is read.
                if (!checked && passage.questions.isNotEmpty()) item {
                    // Header, passage, the words card when there is one, this button: then the questions.
                    val questionsIndex = 3 + (if (passage.vocab.isNotEmpty()) 1 else 0)
                    CoursePrimaryButton(
                        text = "Questions (${passage.questions.size})",
                        onClick = { scope.launch { listState.animateScrollToItem(questionsIndex) } },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp),
                        color = green.block
                    )
                }

                item { EditorialSection("Questions", "問題") }

                passage.questions.forEachIndexed { index, question ->
                    item(key = "question-$index") {
                        QuestionBlock(
                            number = index + 1,
                            question = question,
                            picked = current.answers.getOrNull(index),
                            checked = checked,
                            showFurigana = showFurigana,
                            onPick = { onAnswerSelected(index, it) }
                        )
                    }
                }

                item {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!checked) {
                            CoursePrimaryButton(
                                "Check answers", onCheckAnswers, enabled = current.allAnswered, color = green.block
                            )
                        } else {
                            val total = passage.questions.size
                            val correct = current.correctCount
                            HeroBlock(color = green.block, art = "読") {
                                BlockEyebrow("Your score")
                                Row(
                                    modifier = Modifier.padding(top = 4.dp),
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "$correct",
                                        fontSize = 56.sp,
                                        lineHeight = 60.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-1.5).sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "of $total right",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.padding(bottom = 10.dp)
                                    )
                                }
                                TextButton(
                                    onClick = { showTranslation = !showTranslation },
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Text(
                                        if (showTranslation) "Hide translation" else "Show translation",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (showTranslation) {
                                    Text(passage.translation, style = MaterialTheme.typography.bodyLarge, color = Color.White)
                                }
                            }
                            CoursePrimaryButton("Done", navigateBack, color = green.block)
                        }
                    }
                }
            }
        }
    }
    // Answers checked with most of them right: a burst.
    val loaded = state.value as? ScreenState.Loaded
    // On Check, down to the score at the foot, so the result shows without scrolling. Only when it is
    // pressed, not when a passage already checked opens again.
    val checkedNow = loaded?.checked?.value == true
    var wasChecked by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(checkedNow) {
        if (wasChecked == false && checkedNow) {
            // Let the explanations lay out first, then go to the last item: the score and Done.
            kotlinx.coroutines.delay(120)
            val last = listState.layoutInfo.totalItemsCount - 1
            if (last >= 0) listState.animateScrollToItem(last)
        }
        if (loaded != null) wasChecked = checkedNow
    }
    if (loaded != null && loaded.checked.value &&
        loaded.correctCount * 10 >= loaded.passage.questions.size * 6
    ) ColorBurst(originY = 0.6f, waves = 2)
    }
    }
}

@Composable
private fun QuestionBlock(
    number: Int,
    question: ReadingQuestion,
    picked: Int?,
    checked: Boolean,
    showFurigana: Boolean,
    onPick: (Int) -> Unit
) {
    Column(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlyphTile("$number", StudyTint.Sentences.block, 34.dp)
            CourseJapaneseText(
                markup = question.question,
                showFurigana = showFurigana,
                modifier = Modifier.weight(1f).padding(top = 4.dp)
            )
        }
        question.choices.forEachIndexed { index, choice ->
            CourseChoice(
                state = when {
                    !checked -> if (picked == index) ChoiceState.Selected else ChoiceState.Idle
                    index == question.answer -> ChoiceState.Right
                    picked == index -> ChoiceState.Wrong
                    else -> ChoiceState.Dimmed
                },
                onClick = { onPick(index) },
                tint = StudyTint.Sentences
            ) {
                // Numbered as on the exam paper, so an explanation can say "choice 2".
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                // Choices carry readings like the passage does, and follow the furigana switch.
                CourseJapaneseText(
                    markup = choice,
                    showFurigana = showFurigana,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (checked) {
            // Why the answer is right, and why the pick isn't when it was wrong.
            AnswerWhy(
                choices = question.choices,
                answer = question.answer,
                picked = picked,
                reasons = question.reasons,
                why = question.explanation,
                wrongColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                showFurigana = showFurigana
            )
        }
    }
}

/**
 * The whole passage read aloud, as a player row in the reading green: a round play button and
 * "Read aloud", with bars that pulse while it speaks. Nothing where there is no Japanese voice.
 */
@Composable
private fun ReadAloudPlayer(text: SpeakText, tint: StudyTint) {
    val speech = koinInject<JapaneseSpeech>()
    if (speech.availability.collectAsState().value != SpeechAvailability.Ready || text.isBlank) return
    val speaking = speech.speaking.collectAsState().value == text
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier.fillMaxWidth().clip(shape)
            .background(plainCardColor())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TintedPlayButton(text = text, color = tint.color)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (speaking) "Reading aloud…" else "Read aloud",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            PulseBar(active = speaking, color = tint.color)
        }
    }
}

