package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint

/** The warm orange to red of the streak card. */
private val StreakGradient = Brush.linearGradient(listOf(Color(0xFFFF8A3D), Color(0xFFE8304F)))

/**
 * The study streak as a warm card: a flame, the days in a row, and the last seven
 * days as small squares, filled where something was studied (today on the right).
 */
@Composable
fun StreakCard(
    current: Int,
    longest: Int,
    lastWeek: List<Boolean>,
    modifier: Modifier = Modifier,
    margin: Dp = 4.dp
) {
    Row(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = margin, vertical = 6.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(StreakGradient)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Rounded.LocalFireDepartment, null, Modifier.size(44.dp), Color.White)
        Column(Modifier.weight(1f)) {
            Text(
                text = current.toString(),
                fontSize = 30.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = when {
                    current == 1 -> "day in a row"
                    current > 1 -> "days in a row"
                    else -> "Study today to start a streak"
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.9f)
            )
            if (longest > 1 && longest > current) {
                Text(
                    text = "Longest $longest days",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }
        if (lastWeek.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                lastWeek.forEachIndexed { index, studied ->
                    val shape = RoundedCornerShape(5.dp)
                    Box(
                        Modifier.size(16.dp).clip(shape)
                            .background(if (studied) Color.White else Color.White.copy(alpha = 0.3f))
                            // Today has a thin rim so the week reads left to right.
                            .then(
                                if (index == lastWeek.lastIndex) Modifier.border(1.5.dp, Color.White, shape)
                                else Modifier
                            )
                    )
                }
            }
        }
    }
}

/** One figure on a tinted tile: the value in the tint's colour, its name under it. */
data class StatTile(val value: String, val label: String, val tint: StudyTint)

/** Figures as soft tinted tiles, [columns] to a row. */
@Composable
fun StatTiles(
    tiles: List<StatTile>,
    modifier: Modifier = Modifier,
    columns: Int = tiles.size,
    margin: Dp = 4.dp
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = margin),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tiles.chunked(columns.coerceAtLeast(1)).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { tile ->
                    Column(
                        modifier = Modifier.weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(tile.tint.soft)
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = tile.value,
                            fontSize = 22.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                            color = tile.tint.color,
                            maxLines = 1
                        )
                        Text(
                            text = tile.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                // Keeps a short last row lined up with the rows above it.
                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}
