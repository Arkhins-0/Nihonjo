package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.softCard
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.kanji.Kanji
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiBackground
import com.arkhins.nihonjo.presentation.common.ui.kanji.StrokeInput
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.DrawSearchState

private val PadGap = 12.dp
private val TileGap = 6.dp
private val MinTileSize = 42.dp
private val MaxPadSize = 260.dp

/**
 * Draw to search: a soft red square to write a kanji in with a finger, like the writing practice
 * box, and the kanji it looks like beside it, best first. They change after every stroke; tapping
 * one puts it in the search, as a kanji found by its radicals does.
 */
@Composable
fun DrawSearchPad(
    strokes: MutableState<List<Path>>,
    state: State<DrawSearchState>,
    onStrokesChanged: (List<Path>) -> Unit,
    onCandidateClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {

    val haptic = rememberHaptic()
    val setStrokes: (List<Path>) -> Unit = {
        strokes.value = it
        onStrokesChanged(it)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp)
    ) {
        val padSize = min((maxWidth - PadGap) * 0.56f, MaxPadSize)
        val candidatesWidth = maxWidth - PadGap - padSize

        Row(horizontalArrangement = Arrangement.spacedBy(PadGap)) {

            val padShape = RoundedCornerShape(24.dp)
            Box(
                modifier = Modifier
                    .size(padSize)
                    .softCard(StudyTint.Kanji, padShape)
                    .padding(2.dp)
            ) {
                KanjiBackground(Modifier.fillMaxSize())
                Kanji(
                    strokes = strokes.value,
                    modifier = Modifier.fillMaxSize()
                )
                StrokeInput(
                    onUserPathDrawn = { path -> setStrokes(strokes.value + path) },
                    modifier = Modifier.fillMaxSize()
                )
                if (strokes.value.isNotEmpty()) {
                    // Undo and clear in the kanji red, as on the writing practice box.
                    CompositionLocalProvider(LocalContentColor provides StudyTint.Kanji.color) {
                        IconButton(
                            onClick = {
                                haptic(Haptic.Tick)
                                setStrokes(strokes.value.dropLast(1))
                            },
                            modifier = Modifier.align(Alignment.BottomStart)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, "Undo stroke")
                        }
                        IconButton(
                            onClick = {
                                haptic(Haptic.Tick)
                                setStrokes(emptyList())
                            },
                            modifier = Modifier.align(Alignment.BottomEnd)
                        ) {
                            Icon(Icons.Default.Close, "Clear")
                        }
                    }
                }
            }

            Candidates(
                hasStrokes = strokes.value.isNotEmpty(),
                state = state.value,
                width = candidatesWidth,
                height = padSize,
                onClick = {
                    haptic(Haptic.Tick)
                    onCandidateClick(it)
                }
            )
        }
    }

}

@Composable
private fun Candidates(
    hasStrokes: Boolean,
    state: DrawSearchState,
    width: Dp,
    height: Dp,
    onClick: (String) -> Unit
) {

    Column(modifier = Modifier.width(width).height(height)) {

        Text(
            text = if (hasStrokes) "Looks like" else "Write a kanji",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = StudyTint.Kanji.color
        )
        Spacer(Modifier.height(6.dp))

        val candidates = state.candidates
        when {
            !hasStrokes -> Caption(
                "Draw it in the box, stroke by stroke. The kanji it looks like show here; tap one to search it."
            )

            candidates.isEmpty() && state.isLoading -> Caption("Looking…")

            candidates.isEmpty() -> Caption("Nothing yet. Keep writing, or undo the last stroke.")

            else -> CandidateGrid(
                candidates = candidates,
                width = width,
                height = height - 30.dp,
                onClick = onClick
            )
        }
    }

}

@Composable
private fun Caption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** The candidates as soft red tiles, as many as fit; the best one is solid red. */
@Composable
private fun CandidateGrid(
    candidates: List<String>,
    width: Dp,
    height: Dp,
    onClick: (String) -> Unit
) {

    val columns = ((width + TileGap) / (MinTileSize + TileGap)).toInt().coerceIn(2, 6)
    val tileSize = (width - TileGap * (columns - 1)) / columns
    val rows = ((height + TileGap) / (tileSize + TileGap)).toInt().coerceAtLeast(1)
    val shown = candidates.take(columns * rows)

    Column(verticalArrangement = Arrangement.spacedBy(TileGap)) {
        shown.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(TileGap)) {
                row.forEach { character ->
                    val best = character == shown.first()
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .size(tileSize)
                            .then(
                                if (best) Modifier.clip(shape).background(StudyTint.Kanji.block)
                                else Modifier.softCard(StudyTint.Kanji, shape)
                            )
                            .clickable { onClick(character) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = character,
                            fontFamily = MaterialTheme.japaneseFontFamily,
                            fontSize = (tileSize.value * 0.52f).sp,
                            fontWeight = if (best) FontWeight.Bold else null,
                            color = if (best) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

}
