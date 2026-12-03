package com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_passage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.ReadingQuestion
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import com.arkhins.nihonjo.core.speech.speakTextOfWord
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.PlayPill
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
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

@Composable
fun ReadingPassageScreenUI(
    state: State<ScreenState>,
    navigateBack: () -> Unit,
    onAnswerSelected: (question: Int, choice: Int) -> Unit,
    onCheckAnswers: () -> Unit
) {
    var showFurigana by rememberSaveable { mutableStateOf(true) }
    var showTranslation by rememberSaveable { mutableStateOf(false) }

    // Readings show only over kanji not met yet; the toggle still hides them all.
    ProvideKnownKanji {
    CoursePage(
        title = "Reading",
        glyph = "読",
        onBack = navigateBack,
        actions = { FuriganaToggle(showFurigana) { showFurigana = !showFurigana } }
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
                        modifier = Modifier.padding(horizontal = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CourseLevelBadge(current.level)
                            Text(
                                text = readingKindLabel(passage.kind),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        CourseJapaneseText(
                            markup = passage.title,
                            showFurigana = showFurigana,
                            style = MaterialTheme.typography.headlineSmall
                        )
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
                        } else {
                            PlayPill(
                                text = remember(passage) { speakTextOfMarkup(paragraphs.joinToString("\n")) },
                                label = "Read aloud"
                            )
                        }
                        // A little larger than body text; the line height is left to make room for furigana.
                        val passageStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp)
                        if (!isNotice) paragraphs.forEach { paragraph ->
                            Row(verticalAlignment = Alignment.Top) {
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
                                            text = "${word.word}（${word.reading}）",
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

                item { CourseSectionTitle("Questions", Modifier.padding(start = 16.dp, top = 16.dp)) }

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
                            CoursePrimaryButton("Check answers", onCheckAnswers, enabled = current.allAnswered)
                        } else {
                            val total = passage.questions.size
                            val correct = current.correctCount
                            CourseCard {
                                Text(
                                    text = "$correct of $total right",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (correct == total) MaterialTheme.extraColorScheme.success
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(
                                    onClick = { showTranslation = !showTranslation },
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Text(if (showTranslation) "Hide translation" else "Show translation")
                                }
                                if (showTranslation) {
                                    Text(passage.translation, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                            CoursePrimaryButton("Done", navigateBack)
                        }
                    }
                }
            }
        }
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
        CourseJapaneseText(
            markup = "$number. ${question.question}",
            showFurigana = showFurigana,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        question.choices.forEachIndexed { index, choice ->
            CourseChoice(
                state = when {
                    !checked -> if (picked == index) ChoiceState.Selected else ChoiceState.Idle
                    index == question.answer -> ChoiceState.Right
                    picked == index -> ChoiceState.Wrong
                    else -> ChoiceState.Dimmed
                },
                onClick = { onPick(index) }
            ) {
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
            Text(
                text = question.explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
    }
}
