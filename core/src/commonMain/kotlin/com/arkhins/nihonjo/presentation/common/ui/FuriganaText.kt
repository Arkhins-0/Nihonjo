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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.app_data.data.FuriganaStringCompound
import com.arkhins.nihonjo.presentation.common.copyCentered
import androidx.compose.ui.layout.Layout
import kotlin.math.roundToInt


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
    alwaysShownParts: Set<Int> = emptySet(),
    /** Parts without a reading drawn underlined, as the test underlines the word it asks about. */
    underlinedParts: Set<Int> = emptySet()
) {

    val coloredTextStyle = textStyle.copy(color)
    val coloredAnnotationStyle = annotationTextStyle.copy(annotationColor)
    val shownAnnotationStyle = annotationTextStyle.copy(color)

    BasicText(
        text = getFuriganaAnnotatedString(furiganaString, underlinedParts),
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

private fun getFuriganaAnnotatedString(furiganaString: FuriganaString, underlined: Set<Int> = emptySet()): AnnotatedString {
    return buildAnnotatedString {
        furiganaString.compounds.forEachIndexed { index, furigana ->
            if (furigana.annotation == null && index in underlined) {
                withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(furigana.text) }
            } else if (furigana.annotation == null) {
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
    val textSizes = compounds.map { textMeasurer.measure(AnnotatedString(it.text), contentTextStyle).size }
    val readingSizes = compounds.map { compound ->
        compound.annotation?.let { textMeasurer.measure(AnnotatedString(it), annotationTextStyle, maxLines = 1).size }
    }
    val letter = textMeasurer.measure(AnnotatedString("あ"), contentTextStyle).size.width.toFloat()
    // A word with a reading takes a little more than its text (and its reading a little more than
    // its own width), so neither is ever cut off; plain text takes what it measures.
    val places = furiganaLayout(
        parts = compounds.mapIndexed { index, compound ->
            val reading = readingSizes[index]
            if (compound.annotation == null || reading == null) FuriganaPart(textSizes[index].width.toFloat())
            else FuriganaPart(textSizes[index].width * 1.01f, reading.width * 1.02f)
        },
        edgeRoom = letter * 0.75f,
        spacing = letter * 0.12f
    )
    return compounds.asSequence()
        .mapIndexed { index, furiganaAnnotatedCharacter ->
            val annotation = furiganaAnnotatedCharacter.annotation
                ?: return@mapIndexed index to null
            val reading = readingSizes[index] ?: return@mapIndexed index to null
            val place = places[index]
            val itemHeightPx = textSizes[index].height + reading.height * 1.1f
            val shift = with(density) { place.shift.toDp() }

            index to InlineTextContent(
                placeholder = Placeholder(
                    width = with(density) { place.width.toSp() },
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

/** One part of a line for [furiganaLayout]: its text's width and its reading's, in px. */
class FuriganaPart(
    val textWidth: Float,
    /** The reading's width, or null for plain kana and punctuation, which a reading may hang over. */
    val readingWidth: Float? = null,
    /** A part no reading may hang over and that stands between readings, such as a blank to fill in. */
    val solid: Boolean = false
)

/**
 * Where [furiganaLayout] puts a part: the [width] it takes in the line (its text's, or more when
 * its reading has no room to hang), and how far its reading moves from the centre ([shift], to the
 * right when positive).
 */
class FuriganaPlace(val width: Float, val shift: Float)

/**
 * Lays out readings over a line of [parts] the way printed Japanese does. A reading wider than
 * its text (みずうみ over 湖) hangs over the plain kana and punctuation beside it as far as it needs,
 * evenly where both sides have room and toward the side that has it where one doesn't (その湖は:
 * mostly over その), so no gap opens before or after the word. Two readings that share the kana
 * between them split it, never overlapping, with [spacing] left between them; a reading narrower
 * than its text (ろくじはん under 六時半) leaves its spare room to the reading beside it. Words with
 * readings side by side (去[きょ]年[ねん]) are one block whose readings sit end to end above them, each
 * over its own kanji as near as it can, so they don't push the kanji apart. At the start and end of
 * the line a reading hangs at most [edgeRoom] past the text; over a solid part, not at all. Only
 * what can't hang anywhere widens its part.
 */
fun furiganaLayout(parts: List<FuriganaPart>, edgeRoom: Float, spacing: Float): List<FuriganaPlace> {
    val count = parts.size
    fun hasReading(i: Int) = parts[i].readingWidth != null && !parts[i].solid

    // Runs of parts with readings side by side.
    val groups = mutableListOf<IntRange>()
    var i = 0
    while (i < count) {
        if (!hasReading(i)) { i++; continue }
        var end = i
        while (end + 1 < count && hasReading(end + 1)) end++
        groups += i..end
        i = end + 1
    }

    class Group(val range: IntRange) {
        val text = range.sumOf { parts[it].textWidth.toDouble() }.toFloat()
        val reading = range.sumOf { parts[it].readingWidth!!.toDouble() }.toFloat()
        // Each reading over its own text without help: nothing to place.
        val fits = range.all { parts[it].readingWidth!! <= parts[it].textWidth }
        val excess = if (fits) 0f else (reading - text).coerceAtLeast(0f)
        // Room its readings leave free over its own text, on each side.
        val freeLeft = when {
            fits -> (parts[range.first].textWidth - parts[range.first].readingWidth!!) / 2
            excess > 0f -> 0f
            else -> (text - reading) / (2 * range.count())
        }
        val freeRight = when {
            fits -> (parts[range.last].textWidth - parts[range.last].readingWidth!!) / 2
            excess > 0f -> 0f
            else -> (text - reading) / (2 * range.count())
        }
        var roomLeft = 0f
        var roomRight = 0f
    }
    val blocks = groups.map { Group(it) }

    // The plain text between two places, and what stands at each end: the line's edge, a solid
    // part, or a block of readings.
    fun plainWidth(from: Int, until: Int) =
        (from until until).sumOf { if (parts[it].solid) 0.0 else parts[it].textWidth.toDouble() }.toFloat()
    blocks.forEachIndexed { index, block ->
        // Left side: back to the block before, a solid part or the start.
        var j = block.range.first - 1
        while (j >= 0 && !parts[j].solid && !hasReading(j)) j--
        val before = blocks.getOrNull(index - 1)
        when {
            j < 0 -> block.roomLeft = plainWidth(0, block.range.first) + edgeRoom
            parts[j].solid -> block.roomLeft = plainWidth(j + 1, block.range.first)
            before != null -> {
                // Shared with the block before: each may take half, or more of what the other doesn't need.
                val space = (plainWidth(before.range.last + 1, block.range.first) +
                        before.freeRight + block.freeLeft - spacing).coerceAtLeast(0f)
                val right = minOf(before.excess, maxOf(space / 2, space - block.excess))
                before.roomRight = right
                block.roomLeft = minOf(block.excess, space - right)
            }
        }
        // Right side, when nothing with a reading comes after (the next block sets it otherwise).
        var k = block.range.last + 1
        while (k < count && !parts[k].solid && !hasReading(k)) k++
        when {
            k >= count -> block.roomRight = plainWidth(block.range.last + 1, count) + edgeRoom
            parts[k].solid -> block.roomRight = plainWidth(block.range.last + 1, k)
        }
    }

    val places = MutableList(count) { FuriganaPlace(parts[it].textWidth, 0f) }
    blocks.forEach { block ->
        if (block.fits) return@forEach
        // How far the block's readings hang on each side, evenly where both sides have room.
        val total = minOf(block.excess, block.roomLeft + block.roomRight)
        var left = minOf(block.roomLeft, total / 2)
        val right = minOf(block.roomRight, total - left)
        left = minOf(block.roomLeft, total - right)
        // What can't hang anywhere widens the parts, evenly.
        val size = block.range.count()
        val extra = (block.excess - left - right).coerceAtLeast(0f) / size
        // The readings end to end from the block's left edge less its hang, each in a slot of its
        // own width plus an even share of any room to spare, centred in it.
        val span = block.text + extra * size + left + right
        val spare = ((span - block.reading) / size).coerceAtLeast(0f)
        var textAt = 0f
        var slotAt = -left
        block.range.forEach { p ->
            val width = parts[p].textWidth + extra
            val slot = parts[p].readingWidth!! + spare
            places[p] = FuriganaPlace(width, (slotAt + slot / 2) - (textAt + width / 2))
            textAt += width
            slotAt += slot
        }
    }
    return places
}

/**
 * A reading over its text, where [furiganaLayout] placed it: [content] is the reading, then the
 * text (or the text alone). The text is centred in [width] px (never less than its own width) and
 * the reading moved [shift] px from the centre, so it may hang over the parts beside it.
 */
@Composable
fun FuriganaCell(
    width: Float,
    shift: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity)
        val placeables = measurables.map { it.measure(loose) }
        val reading = placeables.takeIf { it.size > 1 }?.first()
        val body = placeables.last()
        val cellWidth = maxOf(body.width, width.roundToInt())
        layout(cellWidth, placeables.sumOf { it.height }) {
            var y = 0
            reading?.let {
                it.place(((cellWidth - it.width) / 2f + shift).roundToInt(), y)
                y += it.height
            }
            body.place((cellWidth - body.width) / 2, y)
        }
    }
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