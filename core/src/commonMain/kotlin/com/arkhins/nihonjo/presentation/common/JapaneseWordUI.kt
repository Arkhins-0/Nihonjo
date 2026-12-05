package com.arkhins.nihonjo.presentation.common

import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.app_data.data.VocabReading
import com.arkhins.nihonjo.core.app_data.data.formattedVocabDefinition
import com.arkhins.nihonjo.core.speech.SpeakText
import com.arkhins.nihonjo.core.speech.speakTextOfWord
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenData
import com.arkhins.nihonjo.presentation.common.ui.ClickableFuriganaText
import com.arkhins.nihonjo.presentation.common.ui.FuriganaText

@Composable
fun JapaneseWordUI(
    index: Int,
    onClick: (() -> Unit)? = null,
    addWordToVocabDeckClick: (() -> Unit)? = null,
    headline: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    speakText: SpeakText? = null
) {

    val trailingContent: @Composable (() -> Unit)?

    if (addWordToVocabDeckClick != null) {
        trailingContent = {
            IconButton(onClick = addWordToVocabDeckClick) {
                Icon(Icons.Default.AddCircleOutline, "Add to a deck", tint = StudyTint.Words.color)
            }
        }
    } else {
        trailingContent = null
    }

    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp)
            .clip(shape)
            .background(StudyTint.Words.soft)
            .border(1.dp, StudyTint.Words.color.copy(alpha = 0.2f), shape)
            .clickable(onClick)
            .padding(start = 14.dp, end = if (trailingContent != null) 4.dp else 14.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = (index + 1).toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = StudyTint.Words.color,
            modifier = Modifier.width(22.dp)
        )
        Box(Modifier.weight(1f)) { headline() }
        if (speakText != null) PlayButton(speakText, tint = StudyTint.Words.color)
        trailingContent?.invoke()
    }

}

@Composable
fun JapaneseWordUI(
    index: Int,
    word: JapaneseWord,
    onClick: (() -> Unit)? = null,
    onFuriganaClick: ((String) -> Unit)? = null,
    addWordToVocabDeckClick: (() -> Unit)? = null,
    headline: @Composable () -> Unit = {
        FuriganaWordHeadline(word.reading, word.combinedGlossary(), onFuriganaClick)
    },
    modifier: Modifier = Modifier,
    speakText: SpeakText? = null
) = JapaneseWordUI(
    index = index,
    onClick = onClick,
    addWordToVocabDeckClick = addWordToVocabDeckClick,
    headline = headline,
    modifier = modifier,
    speakText = speakText
)

/** What the voice is given for a word: its kana reading, so a kanji can't be misread. */
fun JapaneseWord.speakText(): SpeakText = speakTextOfWord(reading.kanaReading, reading.kanjiReading)

fun InfoScreenData.Vocab.speakText(): SpeakText? = kanaReading?.let { speakTextOfWord(it, kanjiReading) }

@Composable
fun FuriganaWordHeadline(
    reading: VocabReading,
    glossary: String,
    onFuriganaClick: ((String) -> Unit)? = null
) {
    val furigana = formattedVocabDefinition(reading, glossary)
    if (onFuriganaClick != null) ClickableFuriganaText(furigana, onFuriganaClick)
    else FuriganaText(furigana)
}


@Composable
fun NewStyleJapaneseWordUI(
    index: Int,
    partOfSpeechList: List<String> = emptyList(),
    onClick: (() -> Unit)? = null,
    addWordToVocabDeckClick: (() -> Unit)? = null,
    headline: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {

    NewStyleLayout(
        modifier = modifier.clickable(onClick),
        topContent = {
            Text(
                text = "${index + 1}",
                modifier = Modifier.weight(1f)
            )

            addWordToVocabDeckClick?.let {
                Box(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .clickable(it)
                        .height(30.dp)
                        .padding(6.dp)
                ) {
                    Icon(Icons.Default.Add, null)
                }
            }
        },
        middleContent = { headline() },
        bottomContent = {
            Text(
                text = partOfSpeechList.joinToString(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    )

}

@Composable
private fun NewStyleLayout(
    modifier: Modifier,
    topContent: @Composable RowScope.() -> Unit,
    middleContent: @Composable RowScope.() -> Unit,
    bottomContent: @Composable RowScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 16.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp, Alignment.Start)
        ) {
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant,
                LocalTextStyle provides MaterialTheme.typography.bodySmall
            ) {

                topContent()

            }
        }
        Row {
            middleContent()
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant,
                LocalTextStyle provides MaterialTheme.typography.bodySmall
            ) {
                bottomContent()
            }
        }

    }
}
