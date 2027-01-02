package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.PlacementCheck
import com.arkhins.nihonjo.core.course.PlacementQuestion
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import androidx.compose.ui.graphics.Color
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily

/** Where the quick check is: not taken, under way, or done with the level to start at. */
/**
 * Keeps a finished check across rotation. A check under way starts over (its questions are
 * random), so it is saved as not taken.
 */
val QuickCheckSaver: Saver<QuickCheckState, String> = Saver(
    save = { state ->
        when (state) {
            is QuickCheckState.Done -> "${state.start.name}:${state.right}:${state.asked}"
            else -> ""
        }
    },
    restore = { saved ->
        saved.split(':').takeIf { it.size == 3 }?.let { (level, right, asked) ->
            QuickCheckState.Done(JlptLevel.valueOf(level), right.toInt(), asked.toInt())
        } ?: QuickCheckState.NotTaken
    }
)

sealed interface QuickCheckState {
    data object NotTaken : QuickCheckState
    data object Running : QuickCheckState
    data class Done(val start: JlptLevel, val right: Int, val asked: Int) : QuickCheckState
}

/**
 * The quick check: a few questions from each level, from N5 up to the target, stopping at the
 * first level with fewer than [PlacementCheck.PassMark] right. [onDone] gets the level to start at.
 */
@Composable
fun QuickCheck(target: JlptLevel, onDone: (QuickCheckState.Done) -> Unit) {
    val check = koinInject<PlacementCheck>()
    val haptic = rememberHaptic()
    val levels = remember(target) { JlptLevel.upTo(target) }
    var levelIndex by remember(target) { mutableStateOf(0) }
    var questions by remember(target) { mutableStateOf<List<PlacementQuestion>>(emptyList()) }
    var index by remember(target) { mutableStateOf(0) }
    var picked by remember(target) { mutableStateOf<Int?>(null) }
    val scores = remember(target) { mutableStateMapOf<JlptLevel, Int>() }
    val answers = remember(target) { mutableStateOf(listOf<Boolean>()) }

    // Ends the check with what has been answered: the level being asked counts as not passed.
    val finish = {
        onDone(
            QuickCheckState.Done(
                start = PlacementCheck.startLevel(scores, target),
                right = scores.values.sum(),
                asked = scores.size * PlacementCheck.PerLevel
            )
        )
    }

    LaunchedEffect(target, levelIndex) {
        // A level with nothing to ask (or a failed load) ends the check there, never a wait.
        val loaded = runCatching { check.questions(levels[levelIndex]) }.getOrDefault(emptyList())
        if (loaded.isEmpty()) {
            finish()
            return@LaunchedEffect
        }
        questions = loaded
        index = 0
        picked = null
        answers.value = emptyList()
    }

    // After an answer: a moment to see it, then the next question or level.
    LaunchedEffect(picked) {
        val choice = picked ?: return@LaunchedEffect
        val question = questions[index]
        val right = choice == question.answer
        haptic(if (right) Haptic.Confirm else Haptic.Reject)
        answers.value = answers.value + right
        delay(if (right) 550 else 1100)
        val level = levels[levelIndex]
        val score = answers.value.count { it }
        if (index < questions.lastIndex) {
            index++
            picked = null
            return@LaunchedEffect
        }
        scores[level] = score
        val passed = score >= PlacementCheck.PassMark
        if (passed && levelIndex < levels.lastIndex) levelIndex++ else finish()
    }

    val question = questions.getOrNull(index)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // One segment a question of this level: green right, red wrong.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(questions.size.coerceAtLeast(PlacementCheck.PerLevel)) { i ->
                val done = answers.value.getOrNull(i)
                Box(
                    Modifier.weight(1f).height(6.dp).clip(CircleShape).background(
                        when {
                            done == true -> StudyTint.Sentences.color
                            done == false -> MaterialTheme.colorScheme.error
                            i == index -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    )
                )
            }
        }
        Text(
            text = "${levels[levelIndex].label} · what does it mean?",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (question == null) {
            Text("Getting the questions", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(plainCardColor())
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = question.text,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (question.text.length > 4) 40.sp else 56.sp,
                textAlign = TextAlign.Center
            )
            question.reading?.let {
                Text(it, fontFamily = MaterialTheme.japaneseFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        question.choices.forEachIndexed { i, choice ->
            val state = when {
                picked == null -> null
                i == question.answer -> true
                i == picked -> false
                else -> null
            }
            AnswerRow(choice, state, enabled = picked == null) { picked = i }
        }
        Text(
            text = "I don't know this one",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(8.dp))
                .clickable(enabled = picked == null) { picked = -1 }.padding(8.dp)
        )
        // A way out at any point: start from the level being asked.
        Text(
            text = "Stop the check here",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(8.dp))
                .clickable(enabled = picked == null) { finish() }.padding(8.dp)
        )
    }
}

@Composable
private fun AnswerRow(text: String, right: Boolean?, enabled: Boolean, onClick: () -> Unit) {
    val green = StudyTint.Sentences.color
    val red = MaterialTheme.colorScheme.error
    val shape = RoundedCornerShape(20.dp)
    val color = when (right) {
        true -> green
        false -> red
        null -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier.fillMaxWidth().clip(shape)
            .background(
                when (right) {
                    true -> green.copy(alpha = 0.12f)
                    false -> red.copy(alpha = 0.12f)
                    null -> plainCardColor()
                }
            )
            // The line only marks a right or wrong answer.
            .border(1.5.dp, if (right == null) Color.Transparent else color, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Text(text, fontWeight = FontWeight.SemiBold, color = color, modifier = Modifier.weight(1f), maxLines = 2)
        if (right == true) Text("✓", fontWeight = FontWeight.Bold, color = green)
        if (right == false) Text("✕", fontWeight = FontWeight.Bold, color = red)
    }
}
