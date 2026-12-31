package com.arkhins.nihonjo.presentation.screen.main.screen.course.common

import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.parseFuriganaMarkup
import com.arkhins.nihonjo.core.course.unmetKanjiAsKana

/** A piece of a notice, as it is drawn. */
sealed interface NoticeBlock {
    data class Heading(val text: String) : NoticeBlock
    data class Label(val text: String) : NoticeBlock

    data class Table(val rows: List<List<String>>) : NoticeBlock {
        val columns: Int get() = rows.maxOf { it.size }

        /**
         * Whether the first row names the columns. A row that starts with a time or a number, or
         * that holds a price, is a row of the table like the others.
         */
        val titled: Boolean
            get() = rows.size > 2 && rows.first().size == columns &&
                    rows.first().first().none { it.isDigit() } && rows.first().none { '円' in it }
    }

    data class Bullet(val text: String) : NoticeBlock
    data class Line(val text: String) : NoticeBlock
    data object Gap : NoticeBlock
}

private const val CellSpace = '　'

private fun cellsOf(line: String): List<String> = line.split(CellSpace).map { it.trim() }.filter { it.isNotEmpty() }

private fun isTableRow(line: String): Boolean =
    !line.startsWith("・") && !line.startsWith("※") && !line.startsWith("【") && cellsOf(line).size >= 2

/**
 * Reads a notice's text: the first line is its heading, 【…】 lines label a section, lines whose
 * cells are set apart by a full-width space are table rows when two or more follow each other,
 * and ・ lines are list rows.
 */
fun parseNotice(text: String): List<NoticeBlock> {
    val lines = text.split("\n").map { it.trimEnd() }
    val blocks = mutableListOf<NoticeBlock>()
    var index = 0
    var headed = false
    while (index < lines.size) {
        val line = lines[index]
        when {
            line.isBlank() -> {
                if (blocks.isNotEmpty() && blocks.last() != NoticeBlock.Gap) blocks += NoticeBlock.Gap
                index++
            }

            !headed -> {
                blocks += NoticeBlock.Heading(line.trim())
                headed = true
                index++
            }

            line.startsWith("【") -> {
                blocks += NoticeBlock.Label(line.trim())
                index++
            }

            isTableRow(line) && index + 1 < lines.size && isTableRow(lines[index + 1]) -> {
                val rows = mutableListOf<List<String>>()
                while (index < lines.size && isTableRow(lines[index])) rows += cellsOf(lines[index++])
                blocks += NoticeBlock.Table(rows)
            }

            line.startsWith("・") -> {
                blocks += NoticeBlock.Bullet(line.removePrefix("・").trim())
                index++
            }

            else -> {
                blocks += NoticeBlock.Line(line.trim())
                index++
            }
        }
    }
    while (blocks.lastOrNull() == NoticeBlock.Gap) blocks.removeAt(blocks.lastIndex)
    return blocks
}

// A reading is set in smaller type than the text under it, and its box is drawn a little wide.
private const val ReadingScale = 0.8f
private const val ReadingBoxSlack = 1.1f

private fun charsWide(text: String): Float = text.fold(0f) { sum, char -> sum + if (char.code < 0x2E80) 0.56f else 1f }

/**
 * How wide [markup] is drawn, counted in full-width characters. Latin letters and digits take
 * about half of one, and a reading longer than its kanji widens them. A word with a kanji not in
 * [met] is written in its reading (see LocalMetKanji), so it takes the reading's width.
 */
internal fun noticeTextWidth(markup: String, showFurigana: Boolean, met: Set<Char>? = null): Float =
    parseFuriganaMarkup(markup).unmetKanjiAsKana(met).compounds.fold(0f) { sum, part ->
        val reading = part.annotation
        sum + when {
            reading == null || !showFurigana -> charsWide(part.text)
            else -> maxOf(charsWide(part.text), charsWide(reading) * ReadingScale) * ReadingBoxSlack
        }
    }

/**
 * The width each column asks for, in full-width characters: that of its widest cell. The last
 * cell of a row shorter than the others spreads over the columns left, so it is not counted.
 */
internal fun noticeColumnWidths(rows: List<List<String>>, showFurigana: Boolean, met: Set<Char>? = null): List<Float> {
    val columns = rows.maxOf { it.size }
    return List(columns) { column ->
        rows.filter { it.size == columns || column < it.lastIndex }
            .maxOfOrNull { noticeTextWidth(it.getOrNull(column).orEmpty(), showFurigana, met) } ?: 0f
    }
}

private val CellPadding = 8.dp
private val Rule = 1.dp
private val NarrowestColumn = 44.dp
private val WidestColumn = 152.dp

/** Readings make a cell wider than its words; a narrow cap would fold it into five lines. */
private val WidestColumnWithReadings = 216.dp

/**
 * A notice, flyer or timetable drawn as the 情報検索 question prints it: a framed sheet with its
 * heading on top, tables as ruled rows and lists as bullet rows.
 */
@Composable
fun NoticeCard(text: String, showFurigana: Boolean, modifier: Modifier = Modifier) {
    val blocks = remember(text) { parseNotice(text) }
    val shape = RoundedCornerShape(14.dp)
    val body = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp)

    Column(
        modifier = modifier.fillMaxWidth().clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.5.dp, MaterialTheme.colorScheme.outline, shape)
    ) {
        blocks.forEach { block ->
            when (block) {
                is NoticeBlock.Heading -> Box(
                    Modifier.fillMaxWidth().background(StudyTint.Sentences.soft)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    CourseJapaneseText(
                        markup = block.text,
                        showFurigana = showFurigana,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                is NoticeBlock.Label -> CourseJapaneseText(
                    markup = block.text,
                    showFurigana = showFurigana,
                    style = body.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 2.dp)
                )

                is NoticeBlock.Table -> NoticeTable(block, showFurigana, body.copy(fontSize = 15.sp))

                is NoticeBlock.Bullet -> Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CourseJapaneseText(markup = "・", showFurigana = false, style = body)
                    CourseJapaneseText(markup = block.text, showFurigana = showFurigana, style = body, modifier = Modifier.weight(1f))
                }

                is NoticeBlock.Line -> CourseJapaneseText(
                    markup = block.text,
                    showFurigana = showFurigana,
                    style = body,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp)
                )

                NoticeBlock.Gap -> Box(Modifier.height(8.dp))
            }
        }
        Box(Modifier.height(10.dp))
    }
}

/**
 * A table whose columns are as wide as what they hold. One narrower than the card is spread over
 * the card's width; a wider one slides sideways, as a timetable too wide for the phone has to.
 */
@Composable
private fun NoticeTable(table: NoticeBlock.Table, showFurigana: Boolean, style: TextStyle) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val shape = RoundedCornerShape(8.dp)
    val character = with(LocalDensity.current) { style.fontSize.toDp() }
    val widest = if (showFurigana) WidestColumnWithReadings else WidestColumn
    val met = LocalMetKanji.current
    val asked = remember(table, showFurigana, character, met) {
        noticeColumnWidths(table.rows, showFurigana, met).map {
            (character * (it * 1.06f) + CellPadding * 2).coerceIn(NarrowestColumn, widest)
        }
    }

    BoxWithConstraints(Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth()) {
        val rules = Rule * (asked.size - 1)
        val natural = asked.fold(0.dp) { sum, width -> sum + width }
        val fits = natural + rules <= maxWidth
        val widths = if (fits) asked.map { it * ((maxWidth - rules) / natural) } else asked
        val whole = widths.fold(0.dp) { sum, width -> sum + width } + rules

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Column(
                (if (fits) Modifier else Modifier.horizontalScroll(rememberScrollState()))
                    .clip(shape).border(1.dp, line, shape)
            ) {
                table.rows.forEachIndexed { rowIndex, row ->
                    val titles = table.titled && rowIndex == 0
                    // The last cell of a short row takes the columns left over.
                    val cells: List<Dp> = row.indices.map { column ->
                        if (column < row.lastIndex) widths[column]
                        else widths.drop(column).fold(0.dp) { sum, width -> sum + width } + Rule * (widths.size - column - 1)
                    }
                    if (rowIndex > 0) Box(Modifier.width(whole).height(Rule).background(line))
                    Row(
                        modifier = Modifier.width(whole)
                            .background(
                                if (titles) StudyTint.Sentences.soft
                                else MaterialTheme.colorScheme.surface
                            )
                            .drawBehind {
                                var x = 0f
                                cells.dropLast(1).forEach { width ->
                                    x += width.toPx()
                                    drawRect(line, topLeft = Offset(x, 0f), size = Size(Rule.toPx(), size.height))
                                    x += Rule.toPx()
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        row.forEachIndexed { column, cell ->
                            CourseJapaneseText(
                                markup = cell,
                                showFurigana = showFurigana,
                                style = style.copy(fontWeight = if (titles) FontWeight.Bold else FontWeight.Normal),
                                modifier = Modifier.padding(start = if (column > 0) Rule else 0.dp)
                                    .width(cells[column])
                                    .padding(horizontal = CellPadding, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
            if (!fits) Text(
                text = "Slide the table sideways to see all of it.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
