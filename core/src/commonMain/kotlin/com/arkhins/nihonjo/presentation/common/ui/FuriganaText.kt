package com.arkhins.nihonjo.presentation.common.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.app_data.data.FuriganaStringCompound
import com.arkhins.nihonjo.presentation.common.copyCentered
import kotlin.math.max


@Composable
fun FuriganaText(
    furiganaString: FuriganaString,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    textStyle: TextStyle = LocalTextStyle.current.copyCentered(),
    annotationTextStyle: TextStyle = MaterialTheme.typography.bodySmall.copyCentered(),
    /** The furigana's own colour. Fading it leaves the text exactly where it is. */
    annotationColor: Color = color,
    /**
     * Parts (indices into the string's compounds) whose furigana always shows in [color],
     * whatever [annotationColor] is: the readings of kanji the learner hasn't met yet.
     */
    alwaysShownParts: Set<Int> = emptySet()
) {

    val coloredTextStyle = textStyle.copy(color)
    val coloredAnnotationStyle = annotationTextStyle.copy(annotationColor)
    val shownAnnotationStyle = annotationTextStyle.copy(color)

    BasicText(
        text = getFuriganaAnnotatedString(furiganaString),
        inlineContent = getInlineContent(
            furiganaString = furiganaString,
            contentTextStyle = coloredTextStyle,
            annotationTextStyle = coloredAnnotationStyle,
            inlineContent = { index, text, annotation ->
                DefaultInlineFurigana(
                    text = text,
                    annotation = annotation,
                    contentTextStyle = coloredTextStyle,
                    annotationTextStyle = if (index in alwaysShownParts) shownAnnotationStyle else coloredAnnotationStyle
                )
            }
        ),
        style = coloredTextStyle,
        modifier = modifier
    )

}

@Composable
fun ClickableFuriganaText(
    furiganaString: FuriganaString,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    annotationTextStyle: TextStyle = MaterialTheme.typography.bodySmall
) {

    val coloredTextStyle = textStyle.copy(color)
    val coloredAnnotationStyle = annotationTextStyle.copy(color)

    BasicText(
        text = getFuriganaAnnotatedString(furiganaString),
        inlineContent = getInlineContent(
            furiganaString = furiganaString,
            contentTextStyle = coloredTextStyle,
            annotationTextStyle = coloredAnnotationStyle,
            inlineContent = { _, text, annotation ->
                ClickableInlineFurigana(
                    text = text,
                    annotation = annotation,
                    contentTextStyle = coloredTextStyle,
                    annotationTextStyle = coloredAnnotationStyle,
                    onCLick = onClick
                )
            }
        ),
        style = coloredTextStyle,
        modifier = modifier,
    )

}

private const val ZeroWidthSpace = "\u200B"

private fun getFuriganaAnnotatedString(furiganaString: FuriganaString): AnnotatedString {
    return buildAnnotatedString {
        furiganaString.compounds.forEachIndexed { index, furigana ->
            if (furigana.annotation == null) {
                append(furigana.text)
            } else {
                /*
                 * Adding invisible character to fix alignment issues when there's nothing except
                 * for inline content in the text
                 */
                append(ZeroWidthSpace)
                appendInlineContent(index.toString(), furigana.text)
            }
        }
    }
}

@Composable
private fun getInlineContent(
    furiganaString: FuriganaString,
    contentTextStyle: TextStyle,
    annotationTextStyle: TextStyle,
    inlineContent: @Composable (index: Int, text: String, annotation: String) -> Unit = { _, text, annotation ->
        DefaultInlineFurigana(
            text = text,
            annotation = annotation,
            contentTextStyle = contentTextStyle,
            annotationTextStyle = annotationTextStyle
        )
    }
): Map<String, InlineTextContent> {

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val compounds = furiganaString.compounds
    return compounds.asSequence()
        .mapIndexed { index, furiganaAnnotatedCharacter ->
            val annotation = furiganaAnnotatedCharacter.annotation
                ?: return@mapIndexed index to null

            val textMeasures = AnnotatedString(furiganaAnnotatedCharacter.text)
                .let { textMeasurer.measure(it, contentTextStyle) }
                .size

            val furiganaMeasures = AnnotatedString(annotation)
                .let { textMeasurer.measure(it, annotationTextStyle, maxLines = 1) }
                .size

            // A reading wider than its kanji (しゅくだい over 宿題) may hang over the plain kana or
            // punctuation beside it, as in printed Japanese; it used to push them away and leave a
            // gap ("宿題 は"). It hangs as far as a character each side over two or more plain
            // characters, three quarters of one over a single one (whose other side may have a reading of its
            // own), and not at all over another reading. At the start or end of the text it takes
            // the room of its other side, so a choice that starts with 先生 isn't pushed apart either.
            val characterWidth = textMeasures.width.toFloat() / furiganaAnnotatedCharacter.text.length.coerceAtLeast(1)
            fun room(neighbour: FuriganaStringCompound?): Float? = when {
                neighbour == null -> null
                neighbour.annotation != null -> 0f
                neighbour.text.length >= 2 -> characterWidth
                else -> characterWidth * 0.75f
            }
            val before = room(compounds.getOrNull(index - 1))
            val after = room(compounds.getOrNull(index + 1))
            // At most three quarters of a character past each side, so that at the start of a
            // wrapped line it stays within the usual padding of a card.
            val overhang = 2 * minOf(before ?: after ?: 0f, after ?: before ?: 0f, characterWidth * 0.75f)
            // A little larger than measured: an exact size gets clipped sometimes, especially on desktop.
            val itemWidthPx = max(textMeasures.width * 1.1f, furiganaMeasures.width * 1.05f - overhang)
            val itemHeightPx = textMeasures.height + furiganaMeasures.height * 1.1f

            index to InlineTextContent(
                placeholder = Placeholder(
                    width = with(density) { itemWidthPx.toSp() },
                    height = with(density) { itemHeightPx.toSp() },
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextBottom
                ),
                children = {
                    inlineContent(index, furiganaAnnotatedCharacter.text, annotation)
                }
            )
        }
        .filter { it.second != null }
        .map { it.first.toString() to it.second!! }
        .toMap()
}

@Composable
private fun DefaultInlineFurigana(
    text: String,
    annotation: String,
    contentTextStyle: TextStyle,
    annotationTextStyle: TextStyle
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        // The reading may be wider than the space kept for it (see getInlineContent): it is drawn
        // centred, hanging over the text beside it.
        Text(
            text = annotation,
            style = annotationTextStyle,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.wrapContentWidth(unbounded = true),
            textAlign = TextAlign.Center
        )
        Text(
            text = text,
            style = contentTextStyle,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ClickableInlineFurigana(
    text: String,
    annotation: String,
    contentTextStyle: TextStyle,
    annotationTextStyle: TextStyle,
    onCLick: (text: String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().clickable { onCLick(text) },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = annotation,
            style = annotationTextStyle,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(1f).wrapContentSize(Alignment.BottomCenter, unbounded = true)
        )
        Text(
            text = text,
            style = contentTextStyle
        )
    }
}