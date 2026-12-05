package com.arkhins.nihonjo.presentation.common.editorial

import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily

/*
 * Nihonjo's page language: a large title with a faint kanji set behind it
 * like a printed page, section labels pairing a Japanese word with a thin
 * rule, and kanji used as the icon for every part of the course.
 * Colours all come from the theme, so every colour theme and OLED black work.
 */

/** The horizontal margin every editorial page lines its text up on. */
val EditorialMargin = 24.dp

/**
 * Page opening: a small rose line above a large title, with [glyph] printed
 * big and faint behind the right side.
 */
@Composable
fun EditorialHeader(
    title: String,
    glyph: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    margin: Dp = EditorialMargin,
    topPadding: Dp = 40.dp,
    /** A small pill after the eyebrow, such as the study streak. */
    badge: String? = null,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Box(modifier.fillMaxWidth().clipToBounds()) {
        // The glyph only decorates: it takes the header's size and never adds to it.
        // It shrinks to fit, so wide labels like "N5" stay whole instead of running off the edge.
        BoxWithConstraints(Modifier.matchParentSize()) {
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val family = MaterialTheme.japaneseFontFamily
            val fullSize = 150.sp
            val inset = 12.dp
            val fontSize = remember(glyph, maxWidth, maxHeight, family) {
                val style = TextStyle(fontSize = fullSize, lineHeight = fullSize, fontFamily = family, fontWeight = FontWeight.Bold)
                val measured = measurer.measure(glyph, style, maxLines = 1, softWrap = false).size
                with(density) {
                    val widthScale = (maxWidth * 0.6f).toPx() / measured.width
                    val heightScale = (maxHeight - 8.dp).toPx() / measured.height
                    fullSize * minOf(1f, widthScale, heightScale).coerceAtLeast(0.3f)
                }
            }
            Text(
                text = glyph,
                fontSize = fontSize,
                lineHeight = fontSize,
                fontFamily = family,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.align(Alignment.TopEnd)
                    .wrapContentSize(align = Alignment.TopEnd, unbounded = true)
                    .offset(x = -inset, y = 4.dp)
            )
        }
        Column(
            modifier = Modifier.padding(start = margin, end = 12.dp, top = topPadding, bottom = 16.dp)
        ) {
            if (eyebrow != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = eyebrow,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 0.6.sp
                    )
                    if (badge != null) {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontSize = 40.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.2).sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                trailing()
            }
        }
    }
}

/** A section label: the Japanese word in rose, the English in quiet capitals, then a hairline. */
@Composable
fun EditorialSection(
    english: String,
    japanese: String,
    modifier: Modifier = Modifier,
    margin: Dp = EditorialMargin,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = margin, end = margin, top = 24.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = japanese,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = english.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            letterSpacing = 1.4.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        trailing()
    }
}

/**
 * A section label that opens and closes what is under it, with how many items
 * it holds. It has the page background so it can stay pinned while scrolling.
 */
@Composable
fun EditorialCollapsibleSection(
    english: String,
    japanese: String,
    count: Int?,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    margin: Dp = EditorialMargin
) {
    Row(
        modifier = modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .clickable(onClick = onToggle)
            .padding(start = margin, end = margin - 6.dp, top = 18.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = japanese,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = english.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            letterSpacing = 1.4.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Icon(
            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = if (expanded) "Collapse" else "Expand",
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.outline
        )
    }
}

/** A small rounded label: a fact about something, like its level or grade. */
@Composable
fun EditorialChip(text: String, modifier: Modifier = Modifier, emphasis: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = if (emphasis) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.clip(RoundedCornerShape(10.dp))
            .background(
                if (emphasis) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

enum class TileState { Open, Done, Locked }

/** A kanji standing in for an icon: outlined while open, filled once done. */
@Composable
fun KanjiTile(glyph: String, state: TileState = TileState.Open, size: Int = 52) {
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape((size * 0.28f).dp)
    Box(
        modifier = Modifier.size(size.dp).clip(shape)
            .then(
                when (state) {
                    TileState.Done -> Modifier.background(primary.copy(alpha = 0.16f))
                    TileState.Open -> Modifier.border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                    TileState.Locked -> Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = glyph,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (size * 0.5f).sp,
            color = when (state) {
                TileState.Done -> primary
                TileState.Open -> MaterialTheme.colorScheme.onSurface
                TileState.Locked -> MaterialTheme.colorScheme.outline
            }
        )
    }
}

/** One line of a list: kanji tile, title and detail, then a check, chevron or custom end. */
@Composable
fun EditorialRow(
    glyph: String,
    title: String,
    detail: String?,
    modifier: Modifier = Modifier,
    state: TileState = TileState.Open,
    onClick: (() -> Unit)? = null,
    margin: Dp = EditorialMargin,
    tileSize: Int = 52,
    trailing: (@Composable () -> Unit)? = null
) {
    val haptic = rememberHaptic()
    Row(
        modifier = modifier.fillMaxWidth()
            .then(if (onClick != null && state != TileState.Locked) Modifier.clickable { haptic(Haptic.Tick); onClick() } else Modifier)
            .padding(horizontal = margin, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        KanjiTile(glyph, state, tileSize)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (state == TileState.Locked) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        when {
            trailing != null -> trailing()
            state == TileState.Done -> Icon(Icons.Rounded.Check, "Done", Modifier.size(22.dp), MaterialTheme.colorScheme.primary)
            state == TileState.Locked -> Icon(Icons.Rounded.Lock, "Locked", Modifier.size(18.dp), MaterialTheme.colorScheme.outline)
            onClick != null -> Icon(Icons.Rounded.ChevronRight, null, Modifier.size(22.dp), MaterialTheme.colorScheme.outline)
        }
    }
}

/** The one big action on a page: a full-width rose pill with a title, a line under it and an arrow. */
@Composable
fun EditorialStartButton(
    title: String,
    detail: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** Off and done (a tick) or off until something is filled in (nothing at the end). */
    doneWhenDisabled: Boolean = true
) {
    val haptic = rememberHaptic()
    val container = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
    val content = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = EditorialMargin).heightIn(min = 68.dp)
            .clip(CircleShape)
            .then(if (enabled) Modifier.clickable { haptic(Haptic.Confirm); onClick() } else Modifier),
        color = container,
        contentColor = content,
        shape = CircleShape
    ) {
        Row(
            modifier = Modifier.padding(start = 28.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                if (detail != null) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = content.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (enabled) {
                Box(
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(content.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.ArrowForward, null, Modifier.size(24.dp), content)
                }
            } else if (doneWhenDisabled) {
                Icon(Icons.Rounded.Check, null, Modifier.padding(end = 14.dp).size(24.dp), MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** Section tabs set as words: the current one bold with a short rose underline. */
@Composable
fun <T> EditorialTabs(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHaptic()
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(horizontal = EditorialMargin - 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Column(
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { haptic(Haptic.Tick); onSelect(option) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = label(option),
                    fontSize = 17.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier.width(20.dp).height(3.dp).clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                )
            }
        }
    }
}

/** A thin rose bar on a quiet track. */
@Composable
fun EditorialProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: Int = 4,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier = modifier.fillMaxWidth().height(height.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(height.dp).clip(CircleShape)
                .background(color)
        )
    }
}

enum class LevelNodeState { Done, Current, Locked }

data class LevelNode(
    val label: String,
    val state: LevelNodeState,
    /** 0f to 1f, how much of the level is started. */
    val fraction: Float
)

/**
 * The course as a path: finished levels filled, the current one ringed with
 * its percentage, later ones locked until the one before is finished.
 */
@Composable
fun LevelPath(
    nodes: List<LevelNode>,
    modifier: Modifier = Modifier,
    /** Off when the path sits in a card that has its own padding. */
    margins: Boolean = true,
    /** Opens a level when its circle is tapped. */
    onClick: ((Int) -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = if (margins) EditorialMargin else 0.dp),
        verticalAlignment = Alignment.Top
    ) {
        nodes.forEachIndexed { index, node ->
            // Each level in its own colour.
            val primary = levelTint(node.label).color
            if (index > 0) {
                Box(
                    Modifier.weight(1f).padding(top = 20.dp).height(4.dp).clip(CircleShape)
                        .background(if (node.state == LevelNodeState.Locked) primary.copy(alpha = 0.25f) else primary)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(52.dp)
                    .then(if (onClick != null) Modifier.clip(RoundedCornerShape(12.dp)).clickable { onClick(index) } else Modifier)
            ) {
                val circle = Modifier.size(44.dp).clip(CircleShape)
                Box(
                    modifier = when (node.state) {
                        LevelNodeState.Done -> circle.background(primary)
                        LevelNodeState.Current -> circle.background(primary)
                            .border(3.dp, primary.copy(alpha = 0.35f), CircleShape)

                        LevelNodeState.Locked -> circle.background(primary.copy(alpha = 0.14f))
                            .border(1.5.dp, primary.copy(alpha = 0.35f), CircleShape)
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = node.label,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = when (node.state) {
                            LevelNodeState.Done -> Color.White
                            LevelNodeState.Current -> Color.White
                            LevelNodeState.Locked -> primary.copy(alpha = 0.75f)
                        }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when (node.state) {
                        LevelNodeState.Done -> "Done"
                        LevelNodeState.Current -> "${(node.fraction * 100).toInt()}%"
                        LevelNodeState.Locked -> "Locked"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (node.state == LevelNodeState.Current) FontWeight.Bold else null,
                    color = if (node.state == LevelNodeState.Locked) primary.copy(alpha = 0.7f) else primary
                )
            }
        }
    }
}

/** A short line of quieter text on the page margin. */
@Composable
fun EditorialNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = EditorialMargin, vertical = 6.dp)
    )
}
