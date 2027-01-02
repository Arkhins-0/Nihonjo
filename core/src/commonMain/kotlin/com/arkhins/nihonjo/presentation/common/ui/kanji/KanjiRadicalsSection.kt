package com.arkhins.nihonjo.presentation.common.ui.kanji

import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextOverflow
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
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

/** The radical's strokes picked out in red inside the whole kanji, on a small plain square. */
@Composable
private fun RadicalStrokesPreview(
    strokes: List<Path>,
    radicalDetails: KanjiRadicalDetails,
    modifier: Modifier = Modifier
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
    Box(
        modifier = modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface).padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        RadicalKanji(strokes = coloredStrokes, modifier = Modifier.size(40.dp))
    }
}

/** One part of a kanji as a row: its glyph, its meaning, and where it sits in the kanji. */
@Composable
fun KanjiRadicalUI(
    strokes: List<Path>,
    radicalDetails: KanjiRadicalDetails,
    onRadicalClick: (String) -> Unit,
) {
    val haptic = rememberHaptic()
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp)
            .plainCard(RoundedCornerShape(22.dp))
            .clickable { haptic(Haptic.Tick); onRadicalClick(radicalDetails.value) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlyphTile(radicalDetails.value, StudyTint.Kanji.block, 48.dp, fontSize = 26.sp)
        Text(
            text = radicalDetails.meanings.joinToString(", "),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        RadicalStrokesPreview(strokes, radicalDetails)
    }
}

/**
 * One part of a kanji as a tile, for two to a row: the glyph on red and the strokes it takes up
 * on top, its meaning under them. Tapping it opens that radical's page.
 */
@Composable
fun KanjiRadicalTile(
    strokes: List<Path>,
    radicalDetails: KanjiRadicalDetails,
    onRadicalClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHaptic()
    Column(
        modifier = modifier
            .plainCard(RoundedCornerShape(24.dp))
            .clickable { haptic(Haptic.Tick); onRadicalClick(radicalDetails.value) }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphTile(radicalDetails.value, StudyTint.Kanji.block, 56.dp, fontSize = 30.sp)
            Spacer(Modifier.weight(1f))
            RadicalStrokesPreview(strokes, radicalDetails)
        }
        Text(
            text = radicalDetails.meanings.joinToString(", "),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
