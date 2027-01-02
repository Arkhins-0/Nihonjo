package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.course.WordReadingQuestion
import com.arkhins.nihonjo.core.course.UnitSentence
import com.arkhins.nihonjo.core.course.withHiddenReading
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.toSpeakText
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.FuriganaText

/**
 * The unit's sentences, one card each, asked as the test's first question is: the word with
 * today's kanji is underlined, its reading picked from four, then the sentence is read out with
 * its meaning. A sentence whose word can't be asked is simply read. Built only from kanji
 * already met, so every one can be read.
 */
@Composable
fun UnitSentencesDialog(sentences: List<UnitSentence>, onClose: () -> Unit, onDone: () -> Unit) {
    val haptic = rememberHaptic()
    val pager = rememberPagerState { sentences.size + 1 }
    val scope = rememberCoroutineScope()
    // The reading picked on each card, or "" for a card read without a question once revealed.
    val picked = remember { mutableStateMapOf<Int, String>() }
    // The reading chosen on a card and not checked yet: like a reading passage, it is checked on "Check".
    val selected = remember { mutableStateMapOf<Int, String>() }
    val speech = koinInject<JapaneseSpeech>()
    val green = StudyTint.Sentences.color

    fun answered(page: Int): Boolean = picked.containsKey(page)

    // A sentence is read aloud when its card comes up, unless saying it would give the answer away:
    // then once it is answered.
    LaunchedEffect(pager.currentPage) {
        haptic(Haptic.Step)
        val item = sentences.getOrNull(pager.currentPage) ?: return@LaunchedEffect
        if (item.question == null || answered(pager.currentPage)) speech.autoPlay(item.sentence.furigana.toSpeakText())
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(vertical = 16.dp)) {
            // Close, and a bar a segment a card, filled in green.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "✕", fontSize = 20.sp, color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(6.dp)
                )
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(sentences.size) { i ->
                        Box(
                            Modifier.weight(1f).height(6.dp).clip(CircleShape)
                                .background(if (i <= pager.currentPage) green else MaterialTheme.colorScheme.surfaceContainerHigh)
                        )
                    }
                }
            }
            // A question is answered before moving on.
            val current = sentences.getOrNull(pager.currentPage)
            val canMove = current?.question == null || answered(pager.currentPage)
            HorizontalPager(state = pager, modifier = Modifier.weight(1f), userScrollEnabled = canMove) { page ->
                val item = sentences.getOrNull(page)
                if (item == null) {
                    SentencesDoneCard(
                        asked = sentences.count { it.question != null },
                        right = sentences.indices.count { i ->
                            sentences[i].question?.let { picked[i] == it.answer } == true
                        }
                    )
                    return@HorizontalPager
                }
                SentenceCard(
                    item = item,
                    number = page + 1,
                    count = sentences.size,
                    picked = picked[page],
                    selected = selected[page],
                    onPick = { choice -> haptic(Haptic.Tick); selected[page] = choice },
                    onReveal = { haptic(Haptic.Tick); if (answered(page)) picked.remove(page) else picked[page] = "" }
                )
            }
            val last = pager.currentPage >= sentences.size
            val choice = selected[pager.currentPage]
            val canCheck = !canMove && choice != null
            Box(
                modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth().heightIn(min = 58.dp).clip(CircleShape)
                    .background(StudyTint.Sentences.block)
                    .alpha(if (canMove || canCheck) 1f else 0.45f)
                    .clickable(enabled = canMove || canCheck) {
                        when {
                            canCheck -> {
                                val page = pager.currentPage
                                val right = choice == current?.question?.answer
                                haptic(if (right) Haptic.Confirm else Haptic.Reject)
                                picked[page] = choice!!
                                current?.let { scope.launch { speech.autoPlay(it.sentence.furigana.toSpeakText()) } }
                            }
                            last -> { haptic(Haptic.Success); onDone() }
                            else -> scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    when {
                        last -> "Done"
                        canMove -> "Next"
                        canCheck -> "Check"
                        else -> "Pick a reading"
                    },
                    fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White
                )
            }
        }
    }
}

@Composable
private fun SentenceCard(
    item: UnitSentence,
    number: Int,
    count: Int,
    picked: String?,
    selected: String?,
    onPick: (String) -> Unit,
    onReveal: () -> Unit
) {
    val green = StudyTint.Sentences.color
    val question = item.question
    val answered = picked != null
    val sentence = item.sentence
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))
                .background(plainCardColor())
                .then(if (question == null) Modifier.clickable(onClick = onReveal) else Modifier)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                if (question != null) "HOW IS THE UNDERLINED WORD READ? · $number OF $count"
                else "SENTENCE $number OF $count",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = green,
                textAlign = TextAlign.Center
            )
            // Asked: the word's reading hidden and the word underlined, until it is answered.
            val shown = if (question != null && !answered) {
                FuriganaString(sentence.furigana.compounds.withHiddenReading(question.parts))
            } else sentence.furigana
            FuriganaText(
                furiganaString = shown,
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = MaterialTheme.japaneseFontFamily),
                underlinedParts = if (question != null && !answered) question.parts.toSet() else emptySet()
            )
            if (question == null || answered) {
                PlayButton(text = sentence.furigana.toSpeakText(), size = 48.dp, tint = green)
            }
            AnimatedVisibility(answered) {
                Text(
                    sentence.translation,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
            if (question == null && !answered) {
                Text(
                    "Tap to see what it means",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
        if (question != null) {
            ReadingChoices(question, picked, selected, onPick)
            if (answered) {
                val right = picked == question.answer
                Text(
                    if (right) "Right: it is read ${question.answer}."
                    else "It is read ${question.answer}, not $picked.",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (right) green else StudyTint.Kanji.color,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (question == null || answered) {
            Text(
                "← Swipe for the next one",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

/** The four readings in two rows, as the reading quiz sets them out. */
@Composable
private fun ReadingChoices(question: WordReadingQuestion, picked: String?, selected: String?, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        question.choices.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { i, choice ->
                    // Chosen and not checked: in the page's green; checked: right green, a wrong pick red.
                    val tint: StudyTint? = when {
                        picked == null -> if (choice == selected) StudyTint.Sentences else null
                        choice == question.answer -> StudyTint.Sentences
                        choice == picked -> StudyTint.Kanji
                        else -> null
                    }
                    val shape = RoundedCornerShape(22.dp)
                    Box(
                        Modifier.weight(1f).fillMaxSize().heightIn(min = 64.dp)
                            .alpha(if (picked != null && tint == null) 0.45f else 1f)
                            .clip(shape)
                            .background(tint?.soft ?: plainCardColor())
                            // A line only marks a picked, right or wrong reading.
                            .border(2.dp, tint?.color ?: Color.Transparent, shape)
                            .clickable(enabled = picked == null) { onPick(choice) }
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${question.choices.indexOf(choice) + 1}  $choice",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MaterialTheme.japaneseFontFamily,
                            color = tint?.color ?: MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (row.size == 1 && i == 0) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** The last card: how many readings were right. */
@Composable
private fun SentencesDoneCard(asked: Int, right: Int) {
    val green = StudyTint.Sentences.color
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("文", fontFamily = MaterialTheme.japaneseFontFamily, fontSize = 96.sp, fontWeight = FontWeight.Bold, color = green)
        Text(
            if (asked > 0) "$right of $asked read right" else "Sentences read",
            fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
        )
        Text(
            if (asked > 0) "The test's first question asks just this: how a word in a sentence is read."
            else "Every kanji in them is one you have met.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
