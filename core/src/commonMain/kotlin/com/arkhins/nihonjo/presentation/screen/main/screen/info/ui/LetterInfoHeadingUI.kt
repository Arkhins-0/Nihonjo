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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.resolveString
import com.arkhins.nihonjo.presentation.common.resources.icon.Copy
import com.arkhins.nihonjo.presentation.common.resources.icon.ExtraIcons
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.kanji.AnimatedKanji
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiBackground
import com.arkhins.nihonjo.presentation.dialog.SaveLettersDialog
import com.arkhins.nihonjo.core.kanji.BookPicture
import com.arkhins.nihonjo.core.kanji.KanjiBookPictures
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.ui.BookDescription
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.ui.BookPictureImage
import com.arkhins.nihonjo.presentation.screen.main.screen.info.LetterInfoData

/*
 * The top of a kana or kanji page: a hero in the part's colour with the character
 * drawing itself, its meaning or romaji, and its facts as chips. Kanji get their
 * on and kun readings as two soft boxes under the hero.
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
        title = readings.joinToString(" · "),
        facts = listOf(
            Pair<String, StudyTint?>(data.kanaSystem.resolveString().toString(), null),
            Pair<String, StudyTint?>(resolveString { info.strokesMessage(data.strokes.size) }.toString(), null)
        )
    )

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LetterInfoKanjiHeading(data: LetterInfoData.Kanji, onBack: () -> Unit) {

    val levelLabel = data.jlptLevel?.let { "N$it" }
    val facts: List<Pair<String, StudyTint?>> = listOfNotNull(
        levelLabel?.let { Pair<String, StudyTint?>(it, levelTint(it)) },
        Pair<String, StudyTint?>(resolveString { info.strokesMessage(data.strokes.size) }.toString(), null),
        data.grade?.let { Pair<String, StudyTint?>(resolveString { info.gradeMessage(it) }.toString(), null) },
        data.frequency?.let { Pair<String, StudyTint?>(resolveString { info.frequencyMessage(it) }.toString(), null) }
    )

    // The book's picture, where a book has the kanji (Look and Learn first, else Pict-O-Graphix), as in its lesson.
    val bookPicture by produceState<BookPicture?>(null, data.character) {
        value = KanjiBookPictures.of(data.character).firstOrNull()
    }

    Column {
        HeroLayout(
            tint = StudyTint.Kanji,
            character = data.character,
            strokes = data.strokes,
            onBack = onBack,
            title = data.meanings.joinToString(", ").ifEmpty { null },
            facts = facts,
            picture = bookPicture
        )
        KanjiReadingBoxes(on = data.on, kun = data.kun)
    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroLayout(
    tint: StudyTint,
    character: String,
    strokes: List<Path>,
    onBack: () -> Unit,
    title: String?,
    facts: List<Pair<String, StudyTint?>>,
    /** A book's picture of the kanji: shown on the left with the drawn kanji on the right, the book's words under them. */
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
        actions = {
            CopyButton(character)
            HeroPill(text = "+ Add", onClick = { showAddDialog = true })
        }
    ) {
        if (picture != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BookPictureImage(picture, character, Modifier.weight(1.3f))
                AnimatableCharacter(strokes, tint, Modifier.weight(1f).aspectRatio(1f))
            }
            picture.hint?.takeIf { it.isNotBlank() }?.let { BookDescription(it, tint) }
        } else {
            AnimatableCharacter(strokes, tint, Modifier.padding(top = 4.dp).size(150.dp))
        }
        if (title != null) {
            Text(
                text = title,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
        if (facts.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                facts.forEach { (text, factTint) ->
                    HeroChip(text, factTint?.color ?: MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/** The character drawing itself stroke by stroke in the part's colour; tap to draw it again. */
@Composable
private fun AnimatableCharacter(strokes: List<Path>, tint: StudyTint, modifier: Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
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

/** On and kun readings side by side on two soft boxes; a dash where there are none. */
@Composable
private fun KanjiReadingBoxes(on: List<String>, kun: List<String>) {
    if (on.isEmpty() && kun.isEmpty()) return
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp).padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ReadingBox(resolveString { onyomi }, on, Modifier.weight(1f))
        ReadingBox(resolveString { kunyomi }, kun, Modifier.weight(1f))
    }
}

@Composable
private fun ReadingBox(label: String, readings: List<String>, modifier: Modifier) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = readings.joinToString("、").ifEmpty { "—" },
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontSize = 17.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 2.dp)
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
