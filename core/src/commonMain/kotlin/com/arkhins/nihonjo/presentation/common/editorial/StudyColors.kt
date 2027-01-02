package com.arkhins.nihonjo.presentation.common.editorial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily

/**
 * One colour for each kind of study, so a part is known by its colour anywhere in the app.
 * Built from the app's own new / success / due colours and the Nihonjo red, made brighter.
 */
enum class StudyTint(val light: Color, val dark: Color) {
    Kanji(Color(0xFFE8304F), Color(0xFFFF5A75)),
    Words(Color(0xFF1A8FE0), Color(0xFF4DB3FF)),
    Sentences(Color(0xFF23A55A), Color(0xFF4FD483)),
    Grammar(Color(0xFFE09400), Color(0xFFFFC24A)),
    Dialogue(Color(0xFF8A5CF6), Color(0xFFA98BFF)),
    Skill(Color(0xFF0FA9A2), Color(0xFF3FD9D2)),
    Neutral(Color(0xFF6E5F66), Color(0xFFB4A4AC)),

    /**
     * The accent the user chose, for a page that should follow it instead of a study colour:
     * the practice sessions. Its shades come from the theme; the two here only stand in.
     */
    Accent(Color(0xFFC2102F), Color(0xFFFF4F6D));

    val color: Color
        @Composable get() = when {
            this == Accent -> MaterialTheme.colorScheme.primary
            isDarkPage() -> dark
            else -> light
        }

    /** The tint faintly over the page: the background of a tile. */
    val soft: Color
        @Composable get() = color.copy(alpha = if (isDarkPage()) 0.2f else 0.13f)
            .compositeOver(MaterialTheme.colorScheme.surface)
}

/**
 * A part of the day as a square tile, two to a row: a seal with the kanji, a stamp, lock or
 * arrow in the corner, then the title and a line under it, with the kanji printed faint into
 * the far corner. Done parts are dimmed.
 */
@Composable
fun PartTile(
    glyph: String,
    title: String,
    detail: String?,
    tint: StudyTint,
    modifier: Modifier = Modifier,
    state: TileState = TileState.Open,
    onClick: (() -> Unit)? = null
) {
    val haptic = rememberHaptic()
    val shape = RoundedCornerShape(28.dp)
    val color = tint.color
    val locked = state == TileState.Locked
    Box(
        modifier = modifier
            .alpha(if (state == TileState.Done) 0.62f else 1f)
            .then(if (locked) Modifier.lockedCard(shape) else Modifier.tintCard(color, shape))
            .then(if (onClick != null && !locked) Modifier.clickable { haptic(Haptic.Tick); onClick() } else Modifier)
            .heightIn(min = 142.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                GlyphTile(glyph, tint.block, 50.dp, locked = locked)
                Box(Modifier.weight(1f), contentAlignment = Alignment.TopEnd) {
                    when {
                        state == TileState.Done -> DoneStamp(color)
                        locked -> Icon(Icons.Rounded.Lock, "Locked", Modifier.size(18.dp), MaterialTheme.colorScheme.outline)
                        onClick != null -> GoChip(color)
                    }
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (locked) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 12.dp)
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * [PartTile] as a full-width row, for lists: the pressed-colour card with its seal, the title
 * and a line under it, then a stamp, lock or arrow in the tint.
 */
@Composable
fun PartRow(
    glyph: String,
    title: String,
    detail: String?,
    tint: StudyTint,
    modifier: Modifier = Modifier,
    state: TileState = TileState.Open,
    onClick: (() -> Unit)? = null
) {
    val haptic = rememberHaptic()
    val shape = RoundedCornerShape(24.dp)
    val color = tint.color
    val locked = state == TileState.Locked
    Row(
        modifier = modifier.fillMaxWidth()
            .alpha(if (state == TileState.Done) 0.62f else 1f)
            .then(if (locked) Modifier.lockedCard(shape) else Modifier.tintCard(color, shape))
            .then(if (onClick != null && !locked) Modifier.clickable { haptic(Haptic.Tick); onClick() } else Modifier)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlyphTile(glyph, tint.block, 48.dp, locked = locked)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (locked) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        when {
            state == TileState.Done -> DoneStamp(color)
            locked -> Icon(Icons.Rounded.Lock, "Locked", Modifier.size(18.dp), MaterialTheme.colorScheme.outline)
            onClick != null -> GoChip(color)
        }
    }
}

/** Each JLPT level has its own colour, on the level path and the level choice. */
fun levelTint(label: String): StudyTint = when (label) {
    "N5" -> StudyTint.Sentences
    "N4" -> StudyTint.Words
    "N3" -> StudyTint.Dialogue
    "N2" -> StudyTint.Grammar
    "N1" -> StudyTint.Kanji
    else -> StudyTint.Neutral
}

/**
 * A part of the day as a card: a seal with the kanji, title and detail, then a stamp, lock or
 * arrow. Parts done today are dimmed; locked ones can't be opened.
 */
@Composable
fun PartCard(
    glyph: String,
    title: String,
    detail: String?,
    tint: StudyTint,
    modifier: Modifier = Modifier,
    state: TileState = TileState.Open,
    /** 0f to 1f when the part shows how far it has come; null for no bar. */
    progress: Float? = null,
    onClick: (() -> Unit)? = null,
    /** In place of the arrow, such as one that opens and closes a list. */
    trailing: (@Composable () -> Unit)? = null
) {
    val haptic = rememberHaptic()
    val shape = RoundedCornerShape(22.dp)
    val color = tint.color
    val locked = state == TileState.Locked
    Row(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 5.dp)
            .alpha(if (state == TileState.Done) 0.62f else 1f)
            .then(if (locked) Modifier.lockedCard(shape) else Modifier.tintCard(color, shape))
            .then(if (onClick != null && !locked) Modifier.clickable { haptic(Haptic.Tick); onClick() } else Modifier)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlyphTile(glyph, tint.block, 52.dp, locked = locked)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (locked) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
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
            if (progress != null) {
                Box(
                    Modifier.padding(top = 6.dp).fillMaxWidth().height(6.dp).clip(CircleShape)
                        .background(color.copy(alpha = 0.16f))
                ) {
                    Box(
                        Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(6.dp).clip(CircleShape)
                            .background(color)
                    )
                }
            }
        }
        when {
            trailing != null -> trailing()
            state == TileState.Done -> DoneStamp(color)
            locked -> Icon(Icons.Rounded.Lock, "Locked", Modifier.size(18.dp), MaterialTheme.colorScheme.outline)
            onClick != null -> GoChip(color)
        }
    }
}

/** The tint's soft card by hand, as a modifier: background, a faint border in the colour, and the shape. */
@Composable
fun Modifier.softCard(tint: StudyTint, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp)): Modifier =
    tintCard(tint.color, shape)

/** A short note on a soft card in the tint: a warning in red, a tip in teal. */
@Composable
fun SoftNote(text: String, tint: StudyTint, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.fillMaxWidth().softCard(tint).padding(horizontal = 14.dp, vertical = 12.dp)
    )
}
