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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.rotate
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
 * Page opening: a small accent line over a large title, and the page's kanji on a solid tag of
 * the accent at the right. Two kanji are set one under the other, like the label on a book's spine.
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
    Row(
        modifier = modifier.fillMaxWidth()
            .padding(start = margin, end = EditorialMargin - 4.dp, top = topPadding, bottom = 18.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(Modifier.weight(1f)) {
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
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
            Text(
                text = title,
                fontSize = 38.sp,
                lineHeight = 42.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1.2).sp,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        trailing()
        if (glyph.isNotBlank()) {
            Spacer(Modifier.width(12.dp))
            HeaderTag(glyph)
        }
    }
}

/**
 * The page's kanji on a solid tag of the accent. Kanji stand one under the other; a label in
 * letters, like "N5", stays on one line.
 */
@Composable
private fun HeaderTag(glyph: String) {
    val kanji = glyph.none { it.code < 0x2E80 }
    // The same deep accent as the page's hero block, so white sits on it in every theme.
    val ink = Color.White
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(accentBlockColor())
            .then(
                if (kanji) Modifier.width(52.dp).heightIn(min = 52.dp).padding(vertical = 9.dp)
                else Modifier.heightIn(min = 52.dp).padding(horizontal = 14.dp)
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (kanji) {
            glyph.forEach { letter ->
                Text(
                    text = letter.toString(),
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    lineHeight = 31.sp,
                    color = ink
                )
            }
        } else {
            Text(text = glyph, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ink, maxLines = 1)
        }
    }
}

/** A section label: its name set bold, with the Japanese word after it in the accent. */
@Composable
fun EditorialSection(
    english: String,
    japanese: String,
    modifier: Modifier = Modifier,
    margin: Dp = EditorialMargin,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = margin, end = margin, top = 26.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionWords(english, japanese, Modifier.weight(1f))
        trailing()
    }
}

/** The words of a section label, shared by the plain and the collapsible one. */
@Composable
private fun SectionWords(english: String, japanese: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = english,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (japanese.isNotBlank()) {
            Text(
                text = japanese,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                softWrap = false,
                color = MaterialTheme.colorScheme.primary
            )
        }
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
        SectionWords(english, japanese, Modifier.weight(1f, fill = false))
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
        Spacer(Modifier.weight(1f))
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

/** A kanji standing in for an icon: quiet while open, filled with the accent once done. */
@Composable
fun KanjiTile(glyph: String, state: TileState = TileState.Open, size: Int = 52) {
    if (state != TileState.Open) {
        GlyphTile(glyph, accentBlockColor(), size.dp, locked = state == TileState.Locked)
        return
    }
    Box(
        modifier = Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.3f).dp)).background(plainCardColor()),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = glyph,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (size * 0.5f).sp,
            maxLines = 1,
            softWrap = false,
            color = MaterialTheme.colorScheme.onSurface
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
            state == TileState.Done -> DoneStamp(MaterialTheme.colorScheme.primary, size = 26.dp)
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
            .then(if (enabled) Modifier.clickable { haptic(Haptic.Press); onClick() } else Modifier),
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

/** Section tabs as pills: the current one solid in the accent, the others quiet. */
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
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Text(
                text = label(option),
                fontSize = 15.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.clip(CircleShape)
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else plainCardColor())
                    .clickable { haptic(Haptic.Tick); onSelect(option) }
                    .padding(horizontal = 18.dp, vertical = 9.dp)
            )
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
                        LevelNodeState.Locked -> circle.background(primary.copy(alpha = 0.18f))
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
