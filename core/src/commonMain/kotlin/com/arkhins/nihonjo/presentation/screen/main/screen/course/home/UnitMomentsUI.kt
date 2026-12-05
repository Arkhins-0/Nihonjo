package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import com.arkhins.nihonjo.presentation.common.editorial.ColorBurst
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily

/** A moment shown over the Study tab when a part of the day is finished. */
sealed interface UnitMoment {
    /** The kanji are learned: these words can now be read. */
    data class Unlocked(val words: List<String>) : UnitMoment

    /** A whole level is learned and the next one opens. */
    data class LevelDone(val level: String, val next: String?, val kanji: Int, val words: Int) : UnitMoment

    /** Everything planned for today is done. */
    data class DayDone(
        val streak: Int,
        val wordsOpened: Int,
        /** "At this pace you reach N4 on 12 May", when there is a plan date to give. */
        val paceLine: String?,
        /** "Study more" is offered when there is more to take. */
        val canStudyMore: Boolean
    ) : UnitMoment
}

@Composable
fun UnitMomentDialog(moment: UnitMoment, onDismiss: () -> Unit, onStudyMore: () -> Unit) {
    val haptic = rememberHaptic()
    LaunchedEffect(moment) { haptic(Haptic.Confirm) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        when (moment) {
            is UnitMoment.Unlocked -> UnlockedMoment(moment, onDismiss)
            is UnitMoment.DayDone -> DayDoneMoment(moment, onDismiss, onStudyMore)
            is UnitMoment.LevelDone -> LevelDoneMoment(moment, onDismiss)
        }
    }
}

/** Pops in from small, with a little spring. */
@Composable
private fun popScale(): Float {
    val scale = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
    return scale.value
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnlockedMoment(moment: UnitMoment.Unlocked, onDismiss: () -> Unit) {
    val blue = StudyTint.Words.color
    Box(Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(StudyTint.Words.soft, MaterialTheme.colorScheme.background)))
            .padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "UNLOCKED", style = MaterialTheme.typography.labelLarge, letterSpacing = 1.4.sp,
            fontWeight = FontWeight.Bold, color = blue
        )
        Spacer(Modifier.height(28.dp))
        Box(
            modifier = Modifier.scale(popScale()).size(184.dp).clip(CircleShape).background(blue.copy(alpha = 0.09f)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(150.dp).clip(CircleShape).background(blue),
                contentAlignment = Alignment.Center
            ) {
                Text("${moment.words.size}", fontSize = 72.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
        Spacer(Modifier.height(36.dp))
        Text(
            text = if (moment.words.size == 1) "1 word now open" else "${moment.words.size} words now open",
            fontSize = 28.sp, letterSpacing = (-0.6).sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
        )
        Text(
            "You can read them with the kanji you just learned.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp)
        )
        Spacer(Modifier.height(22.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            moment.words.take(12).forEach { word ->
                Text(
                    text = word,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .border(1.5.dp, blue, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
        Spacer(Modifier.weight(1f))
        MomentButton("Learn them", blue, Color.White, onDismiss)
    }
    ColorBurst(originY = 0.3f, waves = 2)
    }
}

@Composable
private fun DayDoneMoment(moment: UnitMoment.DayDone, onDismiss: () -> Unit, onStudyMore: () -> Unit) {
    val green = StudyTint.Sentences.light
    Box(Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier.fillMaxSize()
            .background(Brush.linearGradient(listOf(green, Color(0xFF138A45))))
            .padding(horizontal = 28.dp, vertical = 40.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Text(
            "完", fontFamily = MaterialTheme.japaneseFontFamily, fontWeight = FontWeight.Bold,
            fontSize = 120.sp, lineHeight = 130.sp, color = Color.White, modifier = Modifier.scale(popScale())
        )
        Text(
            "Today's study done!", fontSize = 32.sp, letterSpacing = (-1).sp,
            fontWeight = FontWeight.Bold, color = Color.White
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DoneStat("${moment.streak}", if (moment.streak == 1) "day" else "days in a row", Modifier.weight(1f))
            DoneStat("${moment.wordsOpened}", "words opened", Modifier.weight(1f))
        }
        moment.paceLine?.let {
            Text(
                text = it,
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.16f)).padding(14.dp)
            )
        }
        Spacer(Modifier.weight(1f))
        MomentButton("See you tomorrow", Color.White, Color(0xFF138A45), onDismiss)
        if (moment.canStudyMore) {
            Text(
                "Study more",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp)
                    .clip(RoundedCornerShape(12.dp)).clickable { onDismiss(); onStudyMore() }.padding(12.dp)
            )
        }
    }
    ColorBurst(originX = 0.3f, originY = 0.2f, waves = 3)
    }
}

/**
 * A level learned: the level's mark popping in on a rose page, what was learned in it, the next
 * level, and the biggest burst of all.
 */
@Composable
private fun LevelDoneMoment(moment: UnitMoment.LevelDone, onDismiss: () -> Unit) {
    val rose = StudyTint.Kanji.light
    val deep = Color(0xFFB3132E)
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize()
                .background(Brush.linearGradient(listOf(rose, deep)))
                .padding(horizontal = 28.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "LEVEL DONE", style = MaterialTheme.typography.labelLarge, letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.9f)
            )
            Spacer(Modifier.height(28.dp))
            Box(
                modifier = Modifier.scale(popScale()).size(170.dp).clip(RoundedCornerShape(44.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Text(moment.level, fontSize = 72.sp, fontWeight = FontWeight.Bold, color = deep)
            }
            Spacer(Modifier.height(32.dp))
            Text(
                "${moment.level} learned!", fontSize = 32.sp, letterSpacing = (-1).sp,
                fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center
            )
            Text(
                text = moment.next?.let { "$it opens now: new kanji, words and grammar from today." }
                    ?: "That was the last level of your course.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.92f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DoneStat("${moment.kanji}", "kanji", Modifier.weight(1f))
                DoneStat("${moment.words}", "words", Modifier.weight(1f))
            }
            Spacer(Modifier.weight(1f))
            MomentButton(moment.next?.let { "On to $it" } ?: "Done", Color.White, deep, onDismiss)
        }
        ColorBurst(originY = 0.28f, waves = 4, pieces = 80)
    }
}

@Composable
private fun DoneStat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.16f)).padding(14.dp)
    ) {
        Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.9f))
    }
}

@Composable
private fun MomentButton(text: String, background: Color, content: Color, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(CircleShape).background(background)
            .clickable { haptic(Haptic.Confirm); onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = content)
    }
}
