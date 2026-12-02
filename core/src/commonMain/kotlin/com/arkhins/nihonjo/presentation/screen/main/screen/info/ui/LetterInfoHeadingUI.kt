package com.arkhins.nihonjo.presentation.screen.main.screen.info.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.resolveString
import com.arkhins.nihonjo.presentation.common.resources.icon.Copy
import com.arkhins.nihonjo.presentation.common.resources.icon.ExtraIcons
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.ui.kanji.AnimatedKanji
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiBackground
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiReadingsContainer
import com.arkhins.nihonjo.presentation.screen.main.screen.info.LetterInfoData

/*
 * The top of a kana or kanji page: the character writing itself in a practice
 * square, the facts about it as chips, then (for kanji) the meaning set big and
 * the readings. Same page language as the rest of the app.
 */

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LetterInfoKanaHeading(data: LetterInfoData.Kana) {

    val readings = data.reading.let {
        if (it.alternative != null) listOf(it.nihonShiki) + it.alternative
        else listOf(it.nihonShiki)
    }

    HeadingLayout(
        strokes = data.strokes,
        copyData = data.character,
        facts = listOf(data.kanaSystem.resolveString())
    ) {
        Text(
            text = readings.joinToString(" · "),
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Romaji",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LetterInfoKanjiHeading(data: LetterInfoData.Kanji) {

    val facts = listOfNotNull(
        data.jlptLevel?.let { resolveString { info.jlptMessage(it) } },
        data.grade?.let { resolveString { info.gradeMessage(it) } },
        data.frequency?.let { resolveString { info.frequencyMessage(it) } }
    )

    HeadingLayout(
        strokes = data.strokes,
        copyData = data.character,
        facts = facts
    ) {
        if (data.meanings.isNotEmpty()) {
            Text(
                text = data.meanings.joinToString(", "),
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        KanjiReadingsContainer(
            on = data.on,
            kun = data.kun,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        )
    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeadingLayout(
    strokes: List<Path>,
    copyData: String,
    facts: List<String>,
    body: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin).padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            AnimatableCharacter(strokes)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    CopyButton(copyData)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    facts.forEachIndexed { i, fact -> EditorialChip(fact, emphasis = i == 0) }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { body() }
    }
}

/** The character drawing itself stroke by stroke on a practice square, flat like every card. */
@Composable
private fun AnimatableCharacter(strokes: List<Path>) {

    Column(horizontalAlignment = Alignment.CenterHorizontally) {

        Box(
            modifier = Modifier
                .size(132.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            KanjiBackground(Modifier.fillMaxSize())
            AnimatedKanji(
                strokes = strokes,
                modifier = Modifier.fillMaxSize()
            )
        }

        Text(
            text = resolveString { info.strokesMessage(strokes.size) },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )

    }

}

private const val CopyAnimationDuration = 800L

@Composable
private fun CopyButton(
    copyData: String,
    modifier: Modifier = Modifier
) {

    val clipboardManager = LocalClipboardManager.current
    var copying by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        snapshotFlow { copying }
            .filter { it }
            .collect {
                delay(CopyAnimationDuration)
                copying = false
            }
    }

    IconButton(
        onClick = {
            clipboardManager.setText(AnnotatedString(copyData))
            copying = true
        },
        modifier = modifier
    ) {
        AnimatedContent(
            targetState = copying,
            transitionSpec = { fadeIn() + scaleIn() togetherWith fadeOut() + scaleOut() }
        ) {
            if (it) Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Copied",
                tint = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .background(MaterialTheme.extraColorScheme.success, CircleShape)
                    .size(24.dp)
                    .padding(2.dp)
            )
            else Icon(ExtraIcons.Copy, "Copy", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

}
