package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.ui

import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.presentation.common.AutoPlaySpeech
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.speakText
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.FuriganaText
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.ExpandablePracticeAnswerButtonsRow
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.ExpandableVocabPracticeAnswersRowState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.PracticeAnswers
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.SelectedReadingAnswer
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabChatGap
import com.arkhins.nihonjo.presentation.screen.main.screen.listening.CharacterAvatar
import com.arkhins.nihonjo.presentation.screen.main.screen.listening.ListeningCharacter
import com.arkhins.nihonjo.core.speech.SpeakText
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabReviewState

/**
 * The word quiz: the word sits very large on a plain card, as on a flashcard, and its reading
 * is picked from the tiles under it. Once one is picked, the word is said aloud and its
 * meaning and Details come on a card under it. The tiles are flat: the right one turns green,
 * a wrong pick red, the rest fade.
 *
 * Now and then the question is turned round ([VocabReviewState.Reading.pickKanji]): the word is
 * shown in kana with its meaning and said aloud at once, and its kanji is picked.
 */
@Composable
fun VocabPracticeReadingPickerUI(
    reviewState: VocabReviewState.Reading,
    answers: PracticeAnswers,
    onInfoClick: () -> Unit,
    onAnswerSelected: (String) -> Unit,
    onNextClick: (PracticeAnswer) -> Unit,
    onFeedbackClick: (JapaneseWord) -> Unit
) {

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {

        val selectedAnswer by reviewState.selectedAnswer
        val wordTint = StudyTint.Accent
        val answered = selectedAnswer != null
        val pickKanji = reviewState.pickKanji
        val heard = reviewState.heard
        val chat = reviewState.chat

        // The pick is felt as right or wrong once it is made (not again when the card comes back).
        val haptic by rememberUpdatedState(rememberHaptic())
        LaunchedEffect(reviewState) {
            snapshotFlow { reviewState.selectedAnswer.value }.drop(1).collect { picked ->
                if (picked != null) haptic(if (picked.isCorrect) Haptic.Confirm else Haptic.Reject)
            }
        }

        val wordSpeech = remember(reviewState) { reviewState.vocabReference.speakText() }

        // Fill the chat: the sentence in a speech bubble, whole again once the word is picked.
        if (chat != null) ChatBubble(reviewState, chat, answered)

        // The word very large on a plain card, with its sound once a row is picked. In a chat it
        // is the answer, so it comes only after the pick.
        if (chat == null || answered) Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp)
                .plainCard(RoundedCornerShape(32.dp))
                .heightIn(min = if (chat != null) 120.dp else 220.dp)
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // What is asked, said plainly: the two questions look alike otherwise.
            Text(
                text = when {
                    chat != null -> "THE WORD"
                    heard -> "LISTEN, THEN PICK THE KANJI"
                    pickKanji -> "PICK THE KANJI"
                    else -> "PICK THE READING"
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = wordTint.color,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            // A word in kana runs longer than in kanji, so it is set smaller to stay on one line.
            val wordSize = if (pickKanji || chat != null) 44.sp else 64.sp
            // By ear, the word itself stays hidden until a kanji is picked.
            if (heard && !answered) Text(
                text = "What word is this?",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            ) else FuriganaText(
                furiganaString = reviewState.displayReading.value,
                textStyle = MaterialTheme.typography.displayLarge.copy(fontSize = wordSize, lineHeight = wordSize * 1.14f),
                annotationTextStyle = MaterialTheme.typography.bodyLarge,
            )

            // Picking the reading, the word said aloud is the answer, so it comes after the pick.
            // Picking the kanji, the reading is the question: it is said at once.
            if (wordSpeech != null) {
                if (answered || pickKanji) PlayButton(wordSpeech)
                // By ear it is said whatever "Play words in practice" is set to: it is the question.
                if (heard) {
                    val speech = koinInject<JapaneseSpeech>()
                    LaunchedEffect(wordSpeech) { speech.speak(wordSpeech) }
                // In a chat the whole line is what is said once the word is picked, not the word again.
                } else AutoPlaySpeech(wordSpeech, active = (answered || pickKanji) && chat == null)
            }
        }

        // The meaning on a card of its own, with its small label, once it is shown.
        if (answered || reviewState.showMeaning) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp)
                    .plainCard(RoundedCornerShape(28.dp))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "MEANING",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = wordTint.color
                )
                Text(
                    text = reviewState.meaning,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 420.dp)
                )
                if (selectedAnswer != null) {
                    val tick = rememberHaptic()
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(wordTint.color.copy(alpha = 0.14f))
                            .clickable { tick(Haptic.Tick); onInfoClick() }
                            .padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Details", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = wordTint.color)
                        Icon(Icons.Default.ArrowOutward, null, Modifier.padding(start = 4.dp).size(16.dp), wordTint.color)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f).heightIn(min = 8.dp))

        // The choices as flat tiles, two to a row: eight of them one under the other ran off the
        // screen. The right one turns green, a wrong pick red, the rest fade.
        val maxItemsInEachRow = 2
        val answerRows = reviewState.answers.chunked(maxItemsInEachRow)

        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            answerRows.forEach { rowAnswers ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowAnswers.forEach { answer ->
                        ReadingAnswerTile(
                            answer = answer,
                            selectedAnswer = selectedAnswer,
                            onClick = { onAnswerSelected(answer) },
                            large = pickKanji || chat != null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    val missingSpots = maxItemsInEachRow - rowAnswers.size
                    if (missingSpots != 0) Spacer(Modifier.weight(missingSpots.toFloat()))
                }
            }
        }

        val updatedState = rememberUpdatedState(reviewState to answers)

        ExpandablePracticeAnswerButtonsRow(
            state = remember {
                derivedStateOf {
                    val (state, updatedAnswers) = updatedState.value
                    ExpandableVocabPracticeAnswersRowState(
                        answers = updatedAnswers,
                        showButton = state.selectedAnswer.value != null
                    )
                }
            },
            onClick = {
                val updatedAnswer = it.copy(
                    mistakes = if (selectedAnswer!!.isCorrect) 0 else 1
                )
                onNextClick(updatedAnswer)
            },
            modifier = Modifier.width(IntrinsicSize.Max)
        )
    }
}

/**
 * Fill the chat: someone says a sentence with the word missing, its English under it. Picked, the
 * sentence is whole again and read aloud.
 */
@Composable
private fun ChatBubble(reviewState: VocabReviewState.Reading, chat: VocabChatGap, answered: Boolean) {
    // Hana and Ren take turns, by the word.
    val who = remember(reviewState) {
        if (reviewState.correctAnswer.hashCode() % 2 == 0) ListeningCharacter.Hana else ListeningCharacter.Ren
    }
    val speech = remember(chat) {
        SpeakText(kana = chat.reading, display = chat.full.compounds.joinToString("") { it.text })
    }
    val shape = RoundedCornerShape(topStart = 8.dp, topEnd = 24.dp, bottomEnd = 24.dp, bottomStart = 24.dp)
    Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CharacterAvatar(who, 40.dp)
        Column(
            modifier = Modifier.weight(1f).plainCard(shape).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (answered) who.displayName else "${who.displayName} · fill the gap",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = who.accent,
                    modifier = Modifier.weight(1f)
                )
                if (answered) PlayButton(speech, size = 32.dp)
            }
            FuriganaText(
                furiganaString = if (answered) chat.full else chat.question,
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 20.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = MaterialTheme.japaneseFontFamily
                )
            )
            Text(
                text = chat.translation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    AutoPlaySpeech(speech, active = answered)
}

/**
 * One reading to pick, as a flat row: its reading at the start. Picked right it is a solid green
 * with a tick, picked wrong a solid red with a cross; the right one is shown green after a wrong
 * pick, and the others fade.
 */
@Composable
private fun ReadingAnswerTile(
    answer: String,
    selectedAnswer: SelectedReadingAnswer?,
    onClick: () -> Unit,
    /** Kanji to pick from: set larger than readings, to be told apart. */
    large: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    val tint: StudyTint? = when {
        answer == selectedAnswer?.correct -> StudyTint.Sentences
        answer == selectedAnswer?.selected && !selectedAnswer.isCorrect -> StudyTint.Kanji
        else -> null
    }
    val answered = selectedAnswer != null
    val isRight = answer == selectedAnswer?.correct
    Row(
        modifier = modifier.fillMaxSize().heightIn(min = 64.dp)
            .alpha(if (answered && tint == null) 0.45f else 1f)
            .clip(shape)
            .background(tint?.block ?: plainCardColor())
            .clickable(enabled = !answered) { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Half a row wide: a long reading is set a little smaller so it stays on one line.
        val size = when {
            large -> if (answer.length > 4) 20.sp else 24.sp
            answer.length > 6 -> 17.sp
            else -> 20.sp
        }
        Text(
            text = answer,
            fontSize = size,
            lineHeight = size * 1.25f,
            fontWeight = FontWeight.Bold,
            fontFamily = MaterialTheme.japaneseFontFamily,
            color = if (tint != null) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (tint != null) {
            Icon(
                imageVector = if (isRight) Icons.Rounded.Check else Icons.Rounded.Close,
                contentDescription = if (isRight) "Right" else "Wrong",
                modifier = Modifier.size(20.dp),
                tint = Color.White
            )
        }
    }
}
