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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.resolveString
import com.arkhins.nihonjo.presentation.common.resources.icon.Copy
import com.arkhins.nihonjo.presentation.common.resources.icon.ExtraIcons
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.kanji.AnimatedKanji
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiBackground
import com.arkhins.nihonjo.presentation.dialog.SaveLettersDialog
import com.arkhins.nihonjo.core.kanji.AncientKanjiForms
import com.arkhins.nihonjo.core.kanji.BookPicture
import com.arkhins.nihonjo.core.kanji.KanjiBookPictures
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.ui.BookDescription
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.ui.BookPictureImage
import com.arkhins.nihonjo.presentation.screen.main.screen.info.LetterInfoData

/*
 * The top of a kana or kanji page: one solid block in the part's colour with the character
 * drawing itself, its meaning or romaji big in white, and "Add to deck" as the main action.
 * A kanji then has its key facts as figures on a plain card, and its readings as a grouped list.
 */

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LetterInfoKanaHeading(data: LetterInfoData.Kana, onBack: () -> Unit) {

    val readings = data.reading.let {
        if (it.alternative != null) listOf(it.nihonShiki) + it.alternative
        else listOf(it.nihonShiki)
    }

    HeroLayout(
        tint = StudyTint.Skill,
        character = data.character,
        strokes = data.strokes,
        onBack = onBack,
        eyebrow = data.kanaSystem.resolveString().toString(),
        title = readings.joinToString(" · "),
        facts = listOf(
            resolveString { info.strokesMessage(data.strokes.size) }.toString()
        )
    )

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LetterInfoKanjiHeading(data: LetterInfoData.Kanji, onBack: () -> Unit) {

    // The book's picture, where a book has the kanji (Look and Learn first, else Pict-O-Graphix), as in its lesson.
    val bookPicture by produceState<BookPicture?>(null, data.character) {
        value = KanjiBookPictures.of(data.character).firstOrNull() ?: AncientKanjiForms.of(data.character)
    }

    Column {
        HeroLayout(
            tint = StudyTint.Kanji,
            character = data.character,
            strokes = data.strokes,
            onBack = onBack,
            eyebrow = "Kanji",
            title = data.meanings.joinToString(", ").ifEmpty { null },
            facts = emptyList(),
            picture = bookPicture
        )
        KanjiFactsCard(data)
        KanjiReadingGroups(on = data.on, kun = data.kun)
    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroLayout(
    tint: StudyTint,
    character: String,
    strokes: List<Path>,
    onBack: () -> Unit,
    eyebrow: String,
    title: String?,
    /** Small facts as pills on the block; a kanji shows its facts as figures instead. */
    facts: List<String>,
    /** A book's picture of the kanji: shown on the left with the drawn kanji on the right. */
    picture: BookPicture? = null
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    if (showAddDialog) {
        SaveLettersDialog(
            letters = listOf(character),
            onSaved = {},
            onDismissRequest = { showAddDialog = false }
        )
    }

    InfoHero(
        tint = tint,
        onBack = onBack,
        actions = { CopyButton(character) }
    ) {
        BlockEyebrow(eyebrow)
        if (title != null) {
            Text(
                text = title,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                color = Color.White,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        if (picture != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BookPictureImage(picture, character, Modifier.weight(1.3f))
                AnimatableCharacter(strokes, tint, Modifier.weight(1f).aspectRatio(1f))
            }
            // The book's own words for the picture, under it in the same block.
            picture.hint?.takeIf { it.isNotBlank() }?.let { hint ->
                Box(Modifier.fillMaxWidth().padding(top = 14.dp)) { BookDescription(hint, tint, onBlock = true) }
            }
        } else {
            AnimatableCharacter(
                strokes, tint,
                Modifier.padding(top = 16.dp).size(160.dp).align(Alignment.CenterHorizontally)
            )
        }
        if (facts.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                facts.forEach { HeroChip(it) }
            }
        }
        HeroPill(
            text = "Add to deck",
            onClick = { showAddDialog = true },
            modifier = Modifier.padding(top = 18.dp)
        )
    }
}

/** The character drawing itself stroke by stroke in the part's colour; tap to draw it again. */
@Composable
private fun AnimatableCharacter(strokes: List<Path>, tint: StudyTint, modifier: Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White)
    ) {
        KanjiBackground(Modifier.fillMaxSize(), lineColor = tint.color.copy(alpha = 0.25f))
        AnimatedKanji(
            strokes = strokes,
            modifier = Modifier.fillMaxSize(),
            strokeColor = tint.color,
            autoPlay = true
        )
    }
}

/** A kanji's key facts as big figures on one plain card, with what grade and frequency mean under them. */
@Composable
private fun KanjiFactsCard(data: LetterInfoData.Kanji) {
    val level = data.jlptLevel?.let { "N$it" }
    val grade = data.grade
    val frequency = data.frequency
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp)
            .padding(top = 10.dp)
            .plainCard()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Figure(data.strokes.size.toString(), "Strokes", Modifier.weight(1f), size = 26.sp)
            if (level != null) {
                Figure(level, "JLPT", Modifier.weight(1f), color = levelTint(level).color, size = 26.sp)
            }
            if (grade != null) {
                Figure(
                    value = when {
                        grade <= 6 -> grade.toString()
                        grade <= 8 -> "JH"
                        else -> "名"
                    },
                    label = "Grade",
                    modifier = Modifier.weight(1f),
                    size = 26.sp
                )
            }
            if (frequency != null) {
                Figure("#$frequency", "Frequency", Modifier.weight(1f), size = 26.sp)
            }
        }
        if (grade != null) {
            Text(
                text = resolveString { info.gradeMessage(grade) }.toString(),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (frequency != null) {
            Text(
                text = resolveString { info.frequencyMessage(frequency) }.toString(),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** On and kun readings as two rows of one list, the readings large; a dash where there are none. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KanjiReadingGroups(on: List<String>, kun: List<String>) {
    if (on.isEmpty() && kun.isEmpty()) return
    EditorialSection(english = "Readings", japanese = "読")
    ListGroup {
        ReadingRow(resolveString { onyomi }, on)
        ReadingRow(resolveString { kunyomi }, kun)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadingRow(label: String, readings: List<String>) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = StudyTint.Kanji.color,
            modifier = Modifier.width(48.dp)
        )
        if (readings.isEmpty()) {
            Text(text = "—", fontSize = 22.sp, color = MaterialTheme.colorScheme.outline)
        } else {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                readings.forEach {
                    Text(
                        text = it,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        fontSize = 22.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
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
