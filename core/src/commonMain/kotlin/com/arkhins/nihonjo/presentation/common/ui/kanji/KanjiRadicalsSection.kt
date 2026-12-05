package com.arkhins.nihonjo.presentation.common.ui.kanji

import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.background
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
    val strokeIndicies: Set<Int>,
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
                true -> StudyTint.Kanji.color
                else -> StudyTint.Kanji.color.copy(alpha = 0.18f)
            }
        )
    }

    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp)
            .clip(shape)
            .background(StudyTint.Kanji.soft)
            .border(1.dp, StudyTint.Kanji.color.copy(alpha = 0.22f), shape)
            .clickable { onRadicalClick(radicalDetails.value) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(StudyTint.Kanji.color),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = radicalDetails.value,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = MaterialTheme.japaneseFontFamily,
                color = Color.White
            )
        }
        Text(
            text = radicalDetails.meanings.joinToString(", "),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface).padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            RadicalKanji(strokes = coloredStrokes, modifier = Modifier.size(40.dp))
        }
    }
}