package com.arkhins.nihonjo.updater

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/**
 * GitHub release notes, drawn the way the in-app changelog looks: headings become coloured group titles,
 * list items get a dot, and **bold**, `code` and [links](url) lose their marks.
 */
@Composable
fun UpdateNotes(markdown: String, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val text = MaterialTheme.colorScheme.onSurface
    val codeBackground = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        markdown.lines().map { it.trimEnd() }.forEach { raw ->
            val line = raw.trimStart()
            when {
                line.isEmpty() || line.matches(Regex("^-{3,}$")) -> Unit
                line.startsWith("#") -> {
                    val level = line.takeWhile { it == '#' }.length
                    val title = line.drop(level).trim()
                    Text(
                        inline(title, codeBackground),
                        style = if (level <= 2) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (level <= 2) text else accent,
                        modifier = Modifier.padding(top = if (level <= 2) 0.dp else 8.dp)
                    )
                }
                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("+ ") -> {
                    val nested = raw.length - line.length >= 2
                    Row(
                        Modifier.padding(start = if (nested) 16.dp else 0.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            Modifier.padding(top = 7.dp).size(6.dp)
                                .background(if (nested) accent.copy(alpha = 0.5f) else accent, CircleShape)
                        )
                        Text(
                            inline(line.drop(2).trim(), codeBackground),
                            style = MaterialTheme.typography.bodyMedium,
                            color = text
                        )
                    }
                }
                else -> Text(
                    inline(line, codeBackground),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private val InlinePattern = Regex("""\*\*(.+?)\*\*|__(.+?)__|`([^`]+)`|\[([^\]]+)]\(([^)]+)\)|\*(.+?)\*""")

/** Turns **bold**, `code`, [text](url) and *italic* into styled text without the marks. */
private fun inline(source: String, codeBackground: Color): AnnotatedString = buildAnnotatedString {
    var at = 0
    InlinePattern.findAll(source).forEach { match ->
        append(source.substring(at, match.range.first))
        val g = match.groupValues
        when {
            g[1].isNotEmpty() || g[2].isNotEmpty() ->
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(g[1].ifEmpty { g[2] }) }
            g[3].isNotEmpty() ->
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground)) { append(g[3]) }
            g[4].isNotEmpty() ->
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(g[4]) }
            else ->
                withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) { append(g[6]) }
        }
        at = match.range.last + 1
    }
    append(source.substring(at))
}
