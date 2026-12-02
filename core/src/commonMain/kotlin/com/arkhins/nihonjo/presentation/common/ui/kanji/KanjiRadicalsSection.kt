package com.arkhins.nihonjo.presentation.common.ui.kanji

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.AppListItem

data class KanjiRadicalsSectionData(
    val strokes: List<Path>,
    val radicals: List<KanjiRadicalDetails>
)

data class KanjiRadicalDetails(
    val value: String,
    val strokeIndicies: IntRange,
    val meanings: List<String>
)

@Composable
fun KanjiRadicalUI(
    strokes: List<Path>,
    radicalDetails: KanjiRadicalDetails,
    onRadicalClick: (String) -> Unit,
) {
    val coloredStrokes = strokes.mapIndexed { index, path ->
        ColoredStroke(
            path = path,
            color = when (index in radicalDetails.strokeIndicies) {
                true -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable { onRadicalClick(radicalDetails.value) }
            .padding(horizontal = EditorialMargin, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        HighlightedLetter(
            letter = radicalDetails.value,
            onClick = onRadicalClick,
            modifier = Modifier.size(52.dp)
        )
        Text(
            text = radicalDetails.meanings.joinToString(", "),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        RadicalKanji(
            strokes = coloredStrokes,
            modifier = Modifier.size(44.dp)
        )
    }
}