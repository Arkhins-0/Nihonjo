package com.arkhins.nihonjo.presentation.screen.main.screen.course.common

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes.GrammarScenePlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.GrammarPoint
import com.arkhins.nihonjo.core.course.GrammarUsage
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.parseFuriganaMarkup
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.course.unmetKanjiParts
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily

/**
 * Everything a grammar point teaches, in the grammar amber: the pattern big on its soft card
 * with how it's formed as blocks (Noun + で + Verb), the explanation, then the examples, each
 * on its own card with the point picked out.
 */
@Composable
fun GrammarLessonContent(
    level: JlptLevel,
    point: GrammarPoint,
    showFurigana: Boolean,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    val amber = StudyTint.Grammar
    val keys = remember(point) { grammarKeys(point.pattern) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {

        Row(
            modifier = Modifier.padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CourseLevelBadge(level, tinted = true)
            if (label != null) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = amber.color
                )
            }
        }

        // The pattern on its soft amber card, and how it's formed.
        Column(
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(amber.soft)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CourseJapaneseText(
                markup = point.pattern,
                showFurigana = showFurigana,
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold),
                color = amber.color
            )
            Text(
                text = point.meaning,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (point.formation.isNotEmpty()) {
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    point.formation.forEach { FormationLine(it, showFurigana, amber) }
                }
            }
        }

        // The point acted out, with one of its examples building underneath.
        GrammarScenePlayer(point, showFurigana, Modifier.padding(horizontal = 16.dp))

        point.usage?.let { UsageRow(it) }

        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CourseJapaneseText(
                markup = point.explanation,
                showFurigana = showFurigana,
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = null
            )
            point.notes?.takeIf { it.isNotBlank() }?.let {
                CourseJapaneseText(
                    markup = it,
                    showFurigana = showFurigana,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = null
                )
            }
        }

        if (point.examples.isNotEmpty()) {
            Text(
                text = "EXAMPLES",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                point.examples.forEach { example ->
                    val shape = RoundedCornerShape(18.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(shape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
                            .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            GrammarSentence(
                                markup = example.ja,
                                showFurigana = showFurigana,
                                tint = amber,
                                highlights = keys
                            )
                            Text(
                                text = example.en,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            NewWordsRow(example.words, Modifier.padding(top = 4.dp))
                        }
                        PlayButton(remember(example) { speakTextOfMarkup(example.ja) }, tint = amber.color)
                    }
                }
            }
        }

    }
}

/**
 * Who says it: the register as a small coloured label (Casual, Polite, Written...) and a line on
 * where it's used, so a learner doesn't write a casual ending in an email or say a written one.
 */
@Composable
private fun UsageRow(usage: GrammarUsage) {
    val tint = when (usage.register) {
        "casual" -> StudyTint.Sentences
        "polite" -> StudyTint.Words
        "formal" -> StudyTint.Dialogue
        "written" -> StudyTint.Kanji
        "literary" -> StudyTint.Skill
        else -> StudyTint.Neutral
    }
    Row(
        modifier = Modifier.padding(horizontal = 24.dp).fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = usage.register.replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = tint.color,
            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                .background(tint.soft)
                .border(1.dp, tint.color.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        )
        Text(
            text = usage.line,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(top = 1.dp)
        )
    }
}

/** One way of forming the point: blocks joined by "+", or the line as it is when it has no "+". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormationLine(line: String, showFurigana: Boolean, tint: StudyTint) {
    val formation = remember(line) { formationBlocks(line) }
    if (formation == null) {
        CourseJapaneseText(line, showFurigana, style = MaterialTheme.typography.bodyLarge)
        return
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        formation.blocks.forEachIndexed { index, block ->
            if (index > 0) {
                Text(
                    text = "+",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }
            // The grammar's own words in solid amber; the slots (Noun, Verb) on white.
            val japanese = block.firstOrNull()?.isJapanese() == true
            Text(
                text = block,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = if (japanese) MaterialTheme.japaneseFontFamily else null,
                color = if (japanese) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.CenterVertically)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (japanese) tint.light else MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        if (formation.note != null) {
            Text(
                text = formation.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
        }
    }
}

internal class Formation(val blocks: List<String>, val note: String?)

/**
 * "Noun + じゃありません (more conversational)" as blocks [Noun, じゃありません] and the note.
 * Null when the line has no "+" to split on.
 */
internal fun formationBlocks(line: String): Formation? {
    if (!line.contains('+')) return null
    val parts = line.split('+').map { stripFuriganaMarkup(it.trim()) }.filter { it.isNotEmpty() }
    if (parts.size < 2) return null
    // A note in brackets after the grammar's last words is said beside the blocks.
    val last = parts.last()
    val bracket = last.indexOf(" (")
    if (bracket > 0 && last.first().isJapanese()) {
        return Formation(parts.dropLast(1) + last.substring(0, bracket).trim(), last.substring(bracket + 1).trim())
    }
    return Formation(parts, null)
}

/** Kana, kanji and the marks that go with them. */
private fun Char.isJapanese(): Boolean =
    this in '぀'..'ヿ' || this in '一'..'鿿' || this in '㐀'..'䶿' ||
            this == '々' || this == 'ー' || this == '〜' || this == '～'

/**
 * The Japanese pieces of a pattern, to find it in its examples: "〜ではありません / 〜じゃありません"
 * gives ではありません and じゃありません. English notes in brackets are dropped.
 */
fun grammarKeys(pattern: String): List<String> {
    val plain = stripFuriganaMarkup(pattern).replace(Regex("\\(.*?\\)|（.*?）"), " ")
    return plain.split(Regex("[〜～~/・、,\\s]+"))
        .map { it.trim() }
        .filter { piece -> piece.isNotEmpty() && piece.all { it.isJapanese() && it != '〜' && it != '～' } }
        .distinct()
        .sortedByDescending { it.length }
}

/** One piece of a drawn sentence: a letter, a word with its reading, or the blank. */
private class SentencePiece(
    val text: String,
    val annotation: String? = null,
    val showAnnotation: Boolean = false,
    val marked: Boolean = false,
    val isBlank: Boolean = false
)

/**
 * A course sentence drawn piece by piece so parts of it can be marked: the [highlights] (a
 * grammar point, at its first place) on a soft background in the [tint], and a blank (＿＿) as
 * an underline in the tint with [blankFill] written in once answered. Furigana follow the switch
 * and, inside ProvideKnownKanji, show only over kanji not met yet. With nothing to mark it is
 * plain course text.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrammarSentence(
    markup: String,
    showFurigana: Boolean,
    tint: StudyTint,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
    highlights: List<String> = emptyList(),
    blankFill: String? = null,
    blankColor: Color? = null
) {
    val known = LocalKnownKanji.current
    val pieces = remember(markup, highlights, known) { sentencePieces(markup, highlights, known) }
    if (pieces.none { it.marked || it.isBlank }) {
        CourseJapaneseText(markup, showFurigana, modifier, style = style)
        return
    }

    val textStyle = style.copy(fontFamily = MaterialTheme.japaneseFontFamily)
    val annotationStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MaterialTheme.japaneseFontFamily)
    val color = MaterialTheme.colorScheme.onSurface
    val accent = tint.color
    val soft = tint.soft

    // Plain text is cut into letters so a line can break between any two, as Japanese does;
    // a letter that may not start a line (、。」 small kana, ー) stays with the one before it.
    val units = remember(pieces) { sentenceUnits(pieces) }
    FlowRow(modifier = modifier) {
      units.forEach { unit ->
       Row(verticalAlignment = Alignment.Bottom) {
        unit.forEach { (piece, room) ->
            // The mark sits behind the letters only: a reading may hang over its neighbours, each
            // side as far as the kana there allow (room, in letters).
            val letter = with(LocalDensity.current) { textStyle.fontSize.toPx() }
            HangingReading(roomLeft = room.first * letter, roomRight = room.second * letter) {
                if (showFurigana) {
                    Text(
                        text = piece.annotation.orEmpty(),
                        style = annotationStyle,
                        color = if (piece.showAnnotation) color else Color.Transparent,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                if (piece.isBlank) {
                    val underline = blankColor ?: accent
                    Box(
                        modifier = Modifier.widthIn(min = 54.dp)
                            .drawBehind {
                                val thickness = 3.dp.toPx()
                                drawRect(underline, Offset(0f, size.height - thickness), Size(size.width, thickness))
                            }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = blankFill?.let { stripFuriganaMarkup(it) } ?: "　",
                            style = textStyle,
                            color = blankColor ?: accent
                        )
                    }
                } else {
                    Text(
                        text = piece.text,
                        style = textStyle,
                        color = if (piece.marked) accent else color,
                        modifier = if (piece.marked) Modifier.background(soft) else Modifier
                    )
                }
            }
        }
       }
      }
    }
}

/** Letters that may not start a line. */
private const val NoLineStart = "、。，．・！？!?」』）)〕】〉》ー…ぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮヵヶ々"

/**
 * A reading over its text ([content]: the reading, then the text) where the reading may be wider
 * than the text: it hangs over the letters beside it, each side at most its room in px, and moves
 * toward the side with more room, as printed Japanese does (その湖は: みずうみ hangs mostly over
 * その). The text stays centred in the space it takes.
 */
@Composable
private fun HangingReading(roomLeft: Float, roomRight: Float, content: @Composable () -> Unit) {
    Layout(content = content) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity)
        val placeables = measurables.map { it.measure(loose) }
        val reading = placeables.takeIf { it.size > 1 }?.first()
        val body = placeables.last()
        val readingWidth = reading?.width ?: 0
        val excess = (readingWidth - body.width).coerceAtLeast(0).toFloat()
        val total = minOf(excess, roomLeft + roomRight)
        var left = minOf(roomLeft, total / 2)
        val right = minOf(roomRight, total - left)
        left = minOf(roomLeft, total - right)
        val width = maxOf(body.width, (readingWidth - left - right).toInt())
        val height = placeables.sumOf { it.height }
        layout(width, height) {
            var y = 0
            reading?.let {
                // Centred, then moved toward the side it hangs over more.
                it.place(((width - it.width) / 2f + (right - left) / 2f).toInt(), y)
                y += it.height
            }
            body.place((width - body.width) / 2, y)
        }
    }
}

/**
 * The [pieces] in the groups a line may not break inside: one reading or blank, or one letter of
 * plain text with any letters after it that may not start a line. Each piece carries how far, in
 * letters, a reading may hang over each side: none over another reading, less over a single kana
 * with a reading beyond it (that one may hang over it too).
 */
private fun sentenceUnits(pieces: List<SentencePiece>): List<List<Pair<SentencePiece, Pair<Float, Float>>>> {
    val units = mutableListOf<MutableList<Pair<SentencePiece, Pair<Float, Float>>>>()
    fun room(neighbour: Int, beyond: Int): Float {
        val piece = pieces.getOrNull(neighbour) ?: return 0.75f
        return when {
            piece.annotation != null || piece.isBlank -> 0f
            piece.text.length == 1 && pieces.getOrNull(beyond)?.annotation != null -> 0.4f
            else -> 0.75f
        }
    }
    val none = 0f to 0f
    pieces.forEachIndexed { index, piece ->
        if (piece.annotation != null || piece.isBlank) {
            units += mutableListOf(piece to (room(index - 1, index - 2) to room(index + 1, index + 2)))
            return@forEachIndexed
        }
        var chunk = StringBuilder()
        fun flush() {
            if (chunk.isEmpty()) return
            val part = SentencePiece(chunk.toString(), marked = piece.marked)
            if (part.text.first() in NoLineStart && units.isNotEmpty()) units.last() += part to none
            else units += mutableListOf(part to none)
            chunk = StringBuilder()
        }
        piece.text.forEach { c ->
            if (chunk.isNotEmpty() && c !in NoLineStart) flush()
            chunk.append(c)
        }
        flush()
    }
    return units
}

/** Splits course text into pieces to draw, marking the first place of each highlight. */
private fun sentencePieces(markup: String, highlights: List<String>, known: Set<Char>?): List<SentencePiece> {
    val pieces = mutableListOf<SentencePiece>()
    val segments = markup.split(Regex("＿+"))
    // Each highlight is marked once, at its first place in the sentence.
    val found = mutableSetOf<String>()
    segments.forEachIndexed { index, segment ->
        if (index > 0) pieces += SentencePiece(text = "", isBlank = true)
        val furigana = parseFuriganaMarkup(segment)
        val plain = furigana.compounds.joinToString("") { it.text }
        val marked = BooleanArray(plain.length)
        highlights.forEach { key ->
            if (key in found) return@forEach
            var at = plain.indexOf(key)
            // Not over a place already marked by a longer piece.
            while (at >= 0 && (at until at + key.length).any { marked[it] }) at = plain.indexOf(key, at + 1)
            if (at >= 0) {
                found += key
                for (i in at until at + key.length) marked[i] = true
            }
        }
        val unmet = if (known != null) furigana.unmetKanjiParts(known) else null
        var offset = 0
        furigana.compounds.forEachIndexed { part, compound ->
            val text = compound.text
            if (compound.annotation == null) {
                text.forEachIndexed { i, c -> pieces += SentencePiece(c.toString(), marked = marked[offset + i]) }
            } else {
                pieces += SentencePiece(
                    text = text,
                    annotation = compound.annotation,
                    showAnnotation = unmet?.contains(part) ?: true,
                    marked = (offset until offset + text.length).any { marked[it] }
                )
            }
            offset += text.length
        }
    }
    return pieces
}
