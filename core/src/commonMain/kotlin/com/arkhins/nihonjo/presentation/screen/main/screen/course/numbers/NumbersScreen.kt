package com.arkhins.nihonjo.presentation.screen.main.screen.course.numbers

import androidx.compose.runtime.produceState
import com.arkhins.nihonjo.core.course.CourseContentRepository
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.course.NumberDrill
import com.arkhins.nihonjo.core.course.NumberKind
import com.arkhins.nihonjo.core.course.NumberQuestion
import com.arkhins.nihonjo.core.course.NumberSet
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.core.speech.speakTextOfWord
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.SoftNote
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.ColorBlock
import com.arkhins.nihonjo.presentation.common.editorial.EditorialProgressBar
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.tintCard
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.softCard
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.ChoiceState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseCard
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseChoice
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePrimaryButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseTonalButton
import org.koin.compose.koinInject

private fun NumberKind.tint(): StudyTint = when (this) {
    NumberKind.Counters -> StudyTint.Words
    NumberKind.Dates -> StudyTint.Kanji
    NumberKind.Times -> StudyTint.Skill
}

/**
 * Counters, dates and times: pick what to drill, ten questions read or heard, and every reading
 * set out by counter to look at and listen to.
 */
@Composable
fun NumbersScreen(mainNavigationState: MainNavigationState) {
    val speech = koinInject<JapaneseSpeech>()
    val canSpeak = speech.availability.collectAsState().value == SpeechAvailability.Ready
    var drill by remember { mutableStateOf<List<NumberQuestion>?>(null) }
    var drillTitle by remember { mutableStateOf("") }
    val content = koinInject<CourseContentRepository>()
    val allSets by produceState(emptyList<NumberSet>()) { value = content.numberSets() }

    EditorialPage(
        // Broken by hand so neither line runs into the big 数 behind it.
        title = "Counters, dates\nand times",
        glyph = "数",
        eyebrow = "Numbers that change their sound",
        onBack = { mainNavigationState.navigateBack() }
    ) {
        val questions = drill
        if (questions != null) {
            EditorialSection(drillTitle, "練習")
            NumberDrillCard(
                questions = questions,
                onAgain = { drill = NumberDrill.questions(questions.map { it.set }.distinct(), withListening = canSpeak) },
                onDone = { drill = null },
                modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
            )
            return@EditorialPage
        }

        // What this is and how much there is; the pill drills all of it.
        HeroBlock(
            color = StudyTint.Skill.block,
            art = "数",
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
        ) {
            BlockEyebrow("Drill")
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Figure("${allSets.size}", "counters", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 38.sp)
                Figure("${allSets.sumOf { it.items.size }}", "readings", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 38.sp)
            }
            Text(
                text = "Ten questions: pick the reading, and every third one listen and pick what was said.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.padding(top = 12.dp)
            )
            if (allSets.isNotEmpty()) {
                HeroPill("Drill everything", Modifier.padding(top = 16.dp)) {
                    drillTitle = "Everything"
                    drill = NumberDrill.questions(allSets, withListening = canSpeak)
                }
            }
        }

        EditorialSection("Choose a kind", "種類")
        Column(
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val kinds = NumberKind.entries.map { kind -> kind to allSets.filter { it.kind == kind } }
                .filter { it.second.isNotEmpty() }
            kinds.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (kind, sets) ->
                        ColorBlock(
                            glyph = kind.glyph(),
                            title = kind.title,
                            detail = sets.joinToString("  ") { it.title },
                            color = kind.tint().block,
                            modifier = if (row.size == 1) Modifier.fillMaxWidth() else Modifier.weight(1f),
                            figure = "${sets.sumOf { it.items.size }}",
                            onClick = {
                                drillTitle = kind.title
                                drill = NumberDrill.questions(sets, withListening = canSpeak)
                            }
                        )
                    }
                }
            }
        }

        EditorialSection("The readings", "読み方")
        Column(
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            allSets.forEach { set -> ReadingsCard(set) }
        }
    }
}

/** The kanji that stands for a kind of number. */
private fun NumberKind.glyph(): String = when (this) {
    NumberKind.Counters -> "個"
    NumberKind.Dates -> "日"
    NumberKind.Times -> "時"
}

/** One counter: what it counts, its rule, and each number with its reading; tap one to hear it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadingsCard(set: NumberSet) {
    val speech = koinInject<JapaneseSpeech>()
    val tint = set.kind.tint()
    Column(
        modifier = Modifier.fillMaxWidth().plainCard().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                set.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                fontFamily = MaterialTheme.japaneseFontFamily,
                color = tint.color
            )
            Text(set.counts, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(set.rule, style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            set.items.forEach { item ->
                Column(
                    modifier = Modifier.tintCard(tint.color, RoundedCornerShape(14.dp))
                        .clickable { speech.speak(speakTextOfWord(item.reading, item.written)) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        item.written,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MaterialTheme.japaneseFontFamily
                    )
                    Text(
                        item.reading,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        color = tint.color
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberDrillCard(
    questions: List<NumberQuestion>,
    onAgain: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val speech = koinInject<JapaneseSpeech>()
    val haptic = rememberHaptic()
    var index by remember(questions) { mutableIntStateOf(0) }
    var right by remember(questions) { mutableIntStateOf(0) }
    var picked by remember(questions, index) { mutableStateOf<Int?>(null) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val question = questions.getOrNull(index)
        if (question == null) {
            HeroBlock(color = StudyTint.Skill.block, art = "数") {
                BlockEyebrow("Your score")
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("$right", fontSize = 56.sp, lineHeight = 60.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp, color = Color.White)
                    Text(
                        "of ${questions.size} right",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
                Text(
                    if (right == questions.size) "Every one. These won't catch you out."
                    else "The readings are below the drill: the ones with a small っ are the ones to watch.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            CoursePrimaryButton(text = "Ten more", onClick = onAgain, modifier = Modifier.fillMaxWidth(), color = StudyTint.Skill.block)
            CourseTonalButton(text = "Back to the list", onClick = onDone)
            return@Column
        }

        val tint = question.set.kind.tint()
        val spoken = remember(question) { speakTextOfWord(question.item.reading, question.item.written) }
        if (question.heard) LaunchedEffect(question) { speech.speak(spoken) }

        Text(
            "QUESTION ${index + 1} OF ${questions.size}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = tint.color
        )
        EditorialProgressBar(fraction = index.toFloat() / questions.size, height = 6, color = tint.block)
        Row(
            modifier = Modifier.fillMaxWidth().plainCard(RoundedCornerShape(26.dp)).padding(horizontal = 18.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (question.heard) "Which one was said?" else "How is it read?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!question.heard || picked != null) {
                    Text(
                        question.item.written,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        color = tint.color
                    )
                }
                Text(
                    question.set.counts,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (question.heard || picked != null) PlayButton(spoken, size = 48.dp, tint = tint.color)
        }

        question.choices.forEachIndexed { choiceIndex, choice ->
            CourseChoice(
                state = when {
                    picked == null -> ChoiceState.Idle
                    choiceIndex == question.answer -> ChoiceState.Right
                    picked == choiceIndex -> ChoiceState.Wrong
                    else -> ChoiceState.Dimmed
                },
                onClick = {
                    if (picked != null) return@CourseChoice
                    picked = choiceIndex
                    if (choiceIndex == question.answer) {
                        right++
                        haptic(Haptic.Confirm)
                    }
                    if (!question.heard) speech.speak(spoken)
                },
                tint = tint
            ) {
                Text(
                    choice,
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (picked != null) {
            val also = question.item.also
            SoftNote(
                text = "${question.item.written} is ${question.item.reading}" +
                        (if (also.isNotEmpty()) " (also ${also.joinToString(", ")})" else "") +
                        ". " + question.set.rule,
                tint = if (picked == question.answer) StudyTint.Sentences else StudyTint.Kanji
            )
            CoursePrimaryButton(
                text = if (index == questions.lastIndex) "See how it went" else "Next",
                onClick = { index++ },
                modifier = Modifier.fillMaxWidth(),
                color = tint.block
            )
        }
    }
}
