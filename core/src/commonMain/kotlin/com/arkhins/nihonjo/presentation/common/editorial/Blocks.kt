package com.arkhins.nihonjo.presentation.common.editorial

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily

/*
 * The building blocks of a page. Everything is flat colour: no gradients, no rings, no shadows.
 * A page is built in three levels, so the eye knows where to go:
 *   1. one hero block in a solid colour, for what to do now;
 *   2. colour blocks in the study colours, for the main choices;
 *   3. plain cards and grouped lists, for everything else.
 * Numbers are set big on the block they belong to.
 */

@Composable
internal fun isDarkPage(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** The fill of a plain card: a step off the page, visible on OLED black too. */
@Composable
fun plainCardColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.background == Color.Black) scheme.surfaceContainerHigh else scheme.surfaceContainer
}

/** A plain card: flat, no border. */
@Composable
fun Modifier.plainCard(shape: Shape = RoundedCornerShape(26.dp)): Modifier =
    clip(shape).background(plainCardColor())

/** A card in a colour, faint: the colour at a low strength over the page. Flat, no border. */
@Composable
fun Modifier.tintCard(color: Color, shape: Shape = RoundedCornerShape(26.dp)): Modifier =
    clip(shape).background(lerp(MaterialTheme.colorScheme.surface, color, if (isDarkPage()) 0.22f else 0.13f))

/** A locked card: quiet grey. */
@Composable
fun Modifier.lockedCard(shape: Shape): Modifier =
    clip(shape).background(MaterialTheme.colorScheme.surfaceContainerLow)

/** The accent deep enough for white text on it, in every theme: the fill of an accent hero block. */
@Composable
fun accentBlockColor(): Color {
    val scheme = MaterialTheme.colorScheme
    // Dark pages use a bright accent; its deep shade is kept as the inverse.
    return if (isDarkPage()) scheme.inversePrimary else scheme.primary
}

/** A study colour as the fill of a solid block with white text on it. */
val StudyTint.block: Color
    get() = lerp(light, Color.Black, 0.08f)

/** The same fill, with the user's accent for [StudyTint.Accent]. */
val StudyTint.solid: Color
    @Composable get() = if (this == StudyTint.Accent) accentBlockColor() else block

/** The solid kanji tile: flat colour with the kanji in white. Locked, it is grey. */
@Composable
fun GlyphTile(
    glyph: String,
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    locked: Boolean = false,
    fontSize: TextUnit = (size.value * 0.5f).sp
) {
    Box(
        modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.3f))
            .background(if (locked) MaterialTheme.colorScheme.surfaceContainerHighest else color),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = glyph,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            maxLines = 1,
            softWrap = false,
            color = if (locked) MaterialTheme.colorScheme.outline else Color.White
        )
    }
}

/** Done, as a stamp: 済 in a round mark, pressed a little askew. */
@Composable
fun DoneStamp(color: Color, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    Box(
        modifier = modifier.size(size).rotate(-12f).clip(CircleShape).background(color)
            .semantics { contentDescription = "Done" },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "済",
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.5f).sp,
            lineHeight = (size.value * 0.54f).sp,
            color = Color.White
        )
    }
}

/** The arrow that says a card opens: a small round chip in the card's colour. */
@Composable
fun GoChip(color: Color, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.ArrowForward, null, Modifier.size(size * 0.56f), color)
    }
}

/** A kanji set very large and faint on a solid block, as its picture. It never adds to the block's size. */
@Composable
fun BoxScope.BlockArt(glyph: String, fontSize: TextUnit = 150.sp, alpha: Float = 0.16f) {
    if (glyph.isBlank()) return
    Box(Modifier.matchParentSize().clipToBounds()) {
        Text(
            text = glyph.take(1),
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            lineHeight = fontSize,
            maxLines = 1,
            softWrap = false,
            color = Color.White.copy(alpha = alpha),
            modifier = Modifier.align(Alignment.CenterEnd)
                .wrapContentSize(align = Alignment.CenterEnd, unbounded = true)
                .offset(x = 22.dp)
        )
    }
}

/**
 * The hero of a page: one solid block of colour holding what to do now, with white text on it.
 * [art] prints a kanji big and faint on its right side.
 */
@Composable
fun HeroBlock(
    color: Color,
    modifier: Modifier = Modifier,
    art: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val haptic = rememberHaptic()
    Box(
        modifier = modifier.fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(color)
            .then(if (onClick != null) Modifier.clickable { haptic(Haptic.Press); onClick() } else Modifier)
    ) {
        if (art != null) BlockArt(art)
        Column(Modifier.padding(22.dp), content = content)
    }
}

/** The small capitals line at the top of a block. */
@Composable
fun BlockEyebrow(text: String, color: Color = Color.White.copy(alpha = 0.82f)) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/** The action on a hero block: a white pill with dark words and an arrow. */
@Composable
fun HeroPill(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val haptic = rememberHaptic()
    val ink = Color(0xFF1E1A1C)
    Row(
        modifier = modifier.clip(CircleShape).background(Color.White)
            .then(if (onClick != null) Modifier.clickable { haptic(Haptic.Press); onClick() } else Modifier)
            .heightIn(min = 48.dp)
            .padding(start = 22.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ink)
        Icon(Icons.Rounded.ArrowForward, null, Modifier.size(20.dp), ink)
    }
}

/**
 * A main choice as a solid block in its study colour: the kanji big at the top, an arrow in the
 * corner, then a figure if it has one, its name and a line under it. Two or three to a row, or wide.
 */
@Composable
fun ColorBlock(
    glyph: String,
    title: String,
    detail: String?,
    color: Color,
    modifier: Modifier = Modifier,
    /** A number worth showing big, such as how many are waiting. */
    figure: String? = null,
    minHeight: Dp = 156.dp,
    onClick: (() -> Unit)? = null
) {
    val haptic = rememberHaptic()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(color)
            .then(if (onClick != null) Modifier.clickable { haptic(Haptic.Tick); onClick() } else Modifier)
            .heightIn(min = minHeight)
    ) {
        Column(Modifier.padding(16.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = glyph,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 38.sp,
                    lineHeight = 42.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                if (onClick != null) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.ArrowForward, null, Modifier.size(17.dp), Color.White) }
                }
            }
            Column(Modifier.padding(top = 14.dp)) {
                if (figure != null) {
                    Text(
                        text = figure,
                        fontSize = 34.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        color = Color.White,
                        maxLines = 1
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (detail != null) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Rows that belong together, in one plain card. */
@Composable
fun ListGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp)
            .plainCard()
            .padding(vertical = 6.dp),
        content = content
    )
}

/**
 * One row of a [ListGroup]: a small kanji tile in the row's colour, the name and a line under it,
 * then its figure in the colour, a stamp, a lock or an arrow.
 */
@Composable
fun ListRow(
    glyph: String,
    title: String,
    detail: String?,
    color: Color,
    modifier: Modifier = Modifier,
    /** A number or short word shown at the end in the row's colour. */
    value: String? = null,
    state: TileState = TileState.Open,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val haptic = rememberHaptic()
    val locked = state == TileState.Locked
    Row(
        modifier = modifier.fillMaxWidth()
            .alpha(if (state == TileState.Done) 0.6f else 1f)
            .then(if (onClick != null && !locked) Modifier.clickable { haptic(Haptic.Tick); onClick() } else Modifier)
            .heightIn(min = 64.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlyphTile(glyph, color, 44.dp, locked = locked)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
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
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (value != null) {
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = if (locked) MaterialTheme.colorScheme.outline else color,
                maxLines = 1
            )
        }
        when {
            trailing != null -> trailing()
            state == TileState.Done -> DoneStamp(color, size = 26.dp)
            locked -> Icon(Icons.Rounded.Lock, "Locked", Modifier.size(18.dp), MaterialTheme.colorScheme.outline)
            onClick != null -> Icon(Icons.Rounded.ChevronRight, null, Modifier.size(22.dp), MaterialTheme.colorScheme.outline)
        }
    }
}

/** A number set big over its name, for a row of figures. */
@Composable
fun Figure(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    size: TextUnit = 30.sp
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = value,
            fontSize = size,
            lineHeight = size * 1.12f,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp,
            color = color,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A ring filled as far as [fraction], with anything in its middle. */
@Composable
fun ProgressRing(
    fraction: Float,
    color: Color,
    track: Color,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    stroke: Dp = 8.dp,
    content: @Composable BoxScope.() -> Unit = {}
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val width = stroke.toPx()
            val inset = width / 2
            val arc = Size(this.size.width - width, this.size.height - width)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(width))
            drawArc(
                color, -90f, 360f * fraction.coerceIn(0f, 1f), false, Offset(inset, inset), arc,
                style = Stroke(width, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

enum class StepState { Done, Next, Ahead, Locked }

/**
 * One step of a path down the page: its number on a rail at the left, joined to the steps above
 * and below, and the step itself beside it. Done steps are ticked, the next one stands out.
 */
@Composable
fun PathStep(
    number: Int,
    state: StepState,
    color: Color,
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val rail = MaterialTheme.colorScheme.outlineVariant
    val node = 30.dp
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(
            modifier = Modifier.width(46.dp).fillMaxHeight().drawBehind {
                val x = size.width / 2
                val mid = size.height / 2
                val gap = node.toPx() / 2 + 4.dp.toPx()
                val width = 2.dp.toPx()
                if (!first) drawLine(rail, Offset(x, 0f), Offset(x, mid - gap), width, StrokeCap.Round)
                if (!last) drawLine(rail, Offset(x, mid + gap), Offset(x, size.height), width, StrokeCap.Round)
            },
            contentAlignment = Alignment.Center
        ) {
            val fill = when (state) {
                StepState.Done, StepState.Next -> color
                StepState.Ahead -> plainCardColor()
                StepState.Locked -> MaterialTheme.colorScheme.surfaceContainerLow
            }
            Box(Modifier.size(node).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
                when (state) {
                    StepState.Done -> Icon(Icons.Rounded.Check, "Done", Modifier.size(17.dp), Color.White)
                    StepState.Locked -> Icon(Icons.Rounded.Lock, "Locked", Modifier.size(14.dp), MaterialTheme.colorScheme.outline)
                    else -> Text(
                        text = number.toString(),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state == StepState.Next) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Box(Modifier.weight(1f).padding(vertical = 5.dp)) { content() }
        Spacer(Modifier.width(EditorialMargin - 8.dp))
    }
}
