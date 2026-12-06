package com.arkhins.nihonjo.presentation.common.ui

import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
            inlineContent = { index, text, annotation, shift ->
                DefaultInlineFurigana(
                    text = text,
                    annotation = annotation,
                    contentTextStyle = coloredTextStyle,
                    annotationTextStyle = if (index in alwaysShownParts) shownAnnotationStyle else coloredAnnotationStyle,
                    shift = shift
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
    // Readings side by side join into one (十[じゅう]四[し] is 十四[じゅうし]): each kanji's own
    // reading is wider than it, and with a reading on both sides it had nowhere to hang.
    val joined = remember(furiganaString) { furiganaString.joinedReadings() }

    BasicText(
        text = getFuriganaAnnotatedString(joined),
        inlineContent = getInlineContent(
            furiganaString = joined,
            contentTextStyle = coloredTextStyle,
            annotationTextStyle = coloredAnnotationStyle,
            inlineContent = { _, text, annotation, shift ->
                ClickableInlineFurigana(
                    text = text,
                    annotation = annotation,
                    contentTextStyle = coloredTextStyle,
                    annotationTextStyle = coloredAnnotationStyle,
                    onCLick = onClick,
                    shift = shift
                )
            }
        ),
        style = coloredTextStyle,
        modifier = modifier,
    )

}

private const val ZeroWidthSpace = "\u200B"

/** The string with each run of parts that have readings joined into one part. */
private fun FuriganaString.joinedReadings(): FuriganaString {
    val out = mutableListOf<FuriganaStringCompound>()
    compounds.forEach { part ->
        val last = out.lastOrNull()
        if (part.annotation != null && last?.annotation != null) {
            out[out.lastIndex] = FuriganaStringCompound(last.text + part.text, last.annotation + part.annotation)
        } else out += part
    }
    return FuriganaString(out)
}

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
    inlineContent: @Composable (index: Int, text: String, annotation: String, shift: Dp) -> Unit = { _, text, annotation, shift ->
        DefaultInlineFurigana(
            text = text,
            annotation = annotation,
            contentTextStyle = contentTextStyle,
            annotationTextStyle = annotationTextStyle,
            shift = shift
        )
    }
): Map<String, InlineTextContent> {

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val compounds = furiganaString.compounds
    // Each part's width, and its reading's width where it has one.
    val textWidths = compounds.map { textMeasurer.measure(AnnotatedString(it.text), contentTextStyle).size.width.toFloat() }
    val readingWidths = compounds.map { compound ->
        compound.annotation?.let { textMeasurer.measure(AnnotatedString(it), annotationTextStyle, maxLines = 1).size.width.toFloat() }
    }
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
            // own). Over a word with a reading of its own it hangs only into the room that reading
            // leaves free (ろくじはん is narrower than 六時半), so 毎朝 六時半 don't stand apart. At the
            // start or end of the text it takes the room of its other side, so a choice that starts
            // with 先生 isn't pushed apart either.
            val characterWidth = textMeasures.width.toFloat() / furiganaAnnotatedCharacter.text.length.coerceAtLeast(1)
            // How far the reading of a part reaches past its own text on each side.
            fun reach(part: Int): Float {
                val reading = readingWidths.getOrNull(part) ?: return 0f
                return ((reading - textWidths[part]) / 2).coerceAtLeast(0f)
            }
            fun room(neighbour: Int, beyond: Int): Float? {
                val compound = compounds.getOrNull(neighbour) ?: return null
                val reading = readingWidths[neighbour]
                return when {
                    reading != null -> ((textWidths[neighbour] - reading) / 2).coerceAtLeast(0f)
                    // Plain kana or punctuation: a reading may hang over what the reading beyond
                    // it can't take (わたし and えんぴつ share the は of 私は鉛筆; を in 果物を食べる
                    // is all くだもの's), less a sliver, and at most a character's width. The reading
                    // beyond may hang to one side only, so all it could take is kept for it.
                    else -> (minOf(textWidths[neighbour] - minOf(2 * reach(beyond), characterWidth * 0.75f), characterWidth) -
                        characterWidth * 0.12f).coerceAtLeast(0f)
                }
            }
            val before = room(index - 1, index - 2)
            val after = room(index + 1, index + 2)
            // At most three quarters of a character past each side, so that at the start of a
            // wrapped line it stays within the usual padding of a card.
            val roomLeft = minOf(before ?: after ?: 0f, characterWidth * 0.75f)
            val roomRight = minOf(after ?: before ?: 0f, characterWidth * 0.75f)
            // Each side hangs as far as its own room lets it, evenly where both have room: with a
            // single は after 湖 the reading みずうみ hangs mostly over その, not leaving a gap there
            // because the other side was short of room.
            val excess = (furiganaMeasures.width * 1.02f - textMeasures.width.toFloat() * 1.01f).coerceAtLeast(0f)
            val total = minOf(excess, roomLeft + roomRight)
            var left = minOf(roomLeft, total / 2)
            val right = minOf(roomRight, total - left)
            left = minOf(roomLeft, total - right)
            // The kanji take their own width exactly; they are drawn unclipped (see
            // DefaultInlineFurigana), so the extra tenth that once kept them from being cut off
            // isn't needed, and it was a gap between every two words with readings.
            val itemWidthPx = max(textMeasures.width.toFloat() * 1.01f, furiganaMeasures.width * 1.02f - left - right)
            // The reading moves toward the side it hangs over more; the kanji stays centred.
            val shift = with(density) { ((right - left) / 2).toDp() }
            val itemHeightPx = textMeasures.height + furiganaMeasures.height * 1.1f

            index to InlineTextContent(
                placeholder = Placeholder(
                    width = with(density) { itemWidthPx.toSp() },
                    height = with(density) { itemHeightPx.toSp() },
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextBottom
                ),
                children = {
                    inlineContent(index, furiganaAnnotatedCharacter.text, annotation, shift)
                }
            )
        }
        .filter { it.second != null }
        .map { it.first.toString() to it.second!! }
        .toMap()
}

/**
 * For a reading drawn over its text in a column: it takes only [share] of its width in the
 * layout, centred, so a reading wider than its kanji (あたら over 新) hangs over the kana beside
 * it instead of pushing them away.
 */
fun Modifier.hangingAnnotation(share: Float = 0.6f): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    val width = (placeable.width * share).toInt()
    layout(width, placeable.height) { placeable.place((width - placeable.width) / 2, 0) }
}

@Composable
private fun DefaultInlineFurigana(
    text: String,
    annotation: String,
    contentTextStyle: TextStyle,
    annotationTextStyle: TextStyle,
    shift: Dp = 0.dp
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
            modifier = Modifier.wrapContentWidth(unbounded = true).offset(x = shift),
            textAlign = TextAlign.Center
        )
        Text(
            text = text,
            style = contentTextStyle,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.wrapContentWidth(unbounded = true),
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
    onCLick: (text: String) -> Unit,
    shift: Dp = 0.dp
) {
    // Each kanji opens on its own, so a joined word (十四) still opens 十 or 四.
    Column(
        modifier = Modifier.fillMaxSize().clickable { onCLick(text.take(1)) },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = annotation,
            style = annotationTextStyle,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(1f).wrapContentSize(Alignment.BottomCenter, unbounded = true).offset(x = shift)
        )
        Row {
            text.forEach { letter ->
                Text(
                    text = letter.toString(),
                    style = contentTextStyle,
                    modifier = Modifier.clickable { onCLick(letter.toString()) }
                )
            }
        }
    }
}