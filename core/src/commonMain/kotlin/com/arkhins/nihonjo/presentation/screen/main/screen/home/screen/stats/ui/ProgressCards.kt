package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard

/**
 * The study streak as the page's hero block, in flat accent colour: the days in a row very big,
 * then the last seven days as tiles, ticked where something was studied (today on the right).
 * [margin] is the side space the block sits at.
 */
@Composable
fun StreakCard(
    current: Int,
    longest: Int,
    lastWeek: List<Boolean>,
    modifier: Modifier = Modifier,
    margin: Dp = 4.dp
) {
    val blockColor = accentBlockColor()
    HeroBlock(
        color = blockColor,
        modifier = modifier.padding(horizontal = margin, vertical = 6.dp),
        art = "連"
    ) {
        BlockEyebrow("Study streak")
        Row(
            modifier = Modifier.padding(top = 2.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // The flame of the streak, dim until there is one.
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = Color.White.copy(alpha = if (current > 0) 1f else 0.5f),
                modifier = Modifier.padding(bottom = 12.dp).size(54.dp)
            )
            Text(
                text = current.toString(),
                fontSize = 76.sp,
                lineHeight = 80.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-2.5).sp,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = when {
                    current == 1 -> "day in a row"
                    current > 1 -> "days in a row"
                    else -> ""
                },
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.padding(bottom = 14.dp)
            )
        }
        if (current <= 0) {
            Text(
                text = "Study today to start a streak",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.9f)
            )
        }
        if (longest > 1 && longest > current) {
            Text(
                text = "Longest $longest days",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.82f)
            )
        }
        if (lastWeek.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                lastWeek.forEach { studied ->
                    Box(
                        modifier = Modifier.weight(1f).height(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (studied) Color.White else Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (studied) Icon(Icons.Rounded.Check, "Studied", Modifier.size(20.dp), blockColor)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Text(
                    text = "Last ${lastWeek.size} days",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.82f),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Today",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

/** One figure on a tile: the value big, its name under it, in the tint's colour. */
data class StatTile(val value: String, val label: String, val tint: StudyTint)

/**
 * Figures as tiles, [columns] to a row. [solid] makes each a block in its study colour with white
 * figures; otherwise they are plain cards with the figure in the colour.
 */
@Composable
fun StatTiles(
    tiles: List<StatTile>,
    modifier: Modifier = Modifier,
    columns: Int = tiles.size,
    margin: Dp = 4.dp,
    solid: Boolean = true
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = margin),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        tiles.chunked(columns.coerceAtLeast(1)).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile ->
                    val shape = RoundedCornerShape(if (solid) 28.dp else 22.dp)
                    Column(
                        modifier = Modifier.weight(1f)
                            .then(if (solid) Modifier.clip(shape).background(tile.tint.block) else Modifier.plainCard(shape))
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = tile.value,
                            fontSize = 30.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.8).sp,
                            color = if (solid) Color.White else tile.tint.color,
                            maxLines = 1
                        )
                        Text(
                            text = tile.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (solid) Color.White.copy(alpha = 0.86f) else MaterialTheme.colorScheme.onSurfaceVariant,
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

/** The space from the edge for a plain card, given the text margin: the card sits 8 dp outside the text. */
internal fun cardSide(margin: Dp): Dp = (margin - 8.dp).coerceAtLeast(0.dp)

/** A plain card that holds rows on the Progress tab, [side] from the edge. */
@Composable
internal fun SideGroup(side: Dp, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = side)
            .plainCard()
            .padding(vertical = 6.dp),
        content = content
    )
}
