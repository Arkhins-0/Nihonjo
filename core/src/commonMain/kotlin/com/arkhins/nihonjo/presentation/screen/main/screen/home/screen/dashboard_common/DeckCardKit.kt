package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import kotlin.math.roundToInt
import kotlin.time.Duration

/*
 * The deck card used by My decks, the deck lists and the deck page: a progress
 * ring with the share done, the title and a line under it, and coloured count
 * pills (new in blue, to review in red).
 */

/** A ring filled to [fraction] in [color] on a quiet track, with the percentage inside. */
@Composable
fun DeckProgressRing(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    strokeWidth: Dp = 6.dp,
    labelSize: TextUnit = 12.sp,
    track: Color = MaterialTheme.colorScheme.surfaceContainerHigh
) {
    val shown = animateFloatAsState(fraction.coerceIn(0f, 1f)).value
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = Offset(stroke / 2, stroke / 2)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            if (shown > 0f) {
                drawArc(
                    color = color,
                    startAngle = 270f,
                    sweepAngle = shown * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = "${(fraction.coerceIn(0f, 1f) * 100).roundToInt()}%",
            fontSize = labelSize,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** A count in a part's soft colour: "4 new", "9 to review". */
@Composable
fun CountPill(text: String, tint: StudyTint, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = tint.color,
        maxLines = 1,
        modifier = modifier.clip(CircleShape)
            .background(tint.soft)
            .padding(horizontal = 9.dp, vertical = 3.dp)
    )
}

/** The card every deck sits on: white, or in the soft colour of its level or part when given [tint]. */
@Composable
fun DeckCardSurface(
    modifier: Modifier = Modifier,
    tint: StudyTint? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 5.dp)
            .clip(shape)
            .background(tint?.soft ?: MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(
                1.dp,
                tint?.color?.copy(alpha = 0.22f) ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                shape
            ),
        content = content
    )
}

/**
 * The top of a deck card: ring, title, the line under it and the count pills,
 * then [trailing] (a chevron by default, or menus).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeckCardHeader(
    title: String,
    detail: String?,
    fraction: Float,
    tint: StudyTint,
    new: Int,
    due: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {
        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(22.dp), tint.color)
    }
) {
    val haptic = rememberHaptic()
    Row(
        modifier = modifier.fillMaxWidth()
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(start = 14.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        DeckProgressRing(fraction = fraction, color = tint.color, track = MaterialTheme.colorScheme.surfaceContainerLowest)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (new > 0 || due > 0) {
                FlowRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (new > 0) CountPill("$new new", StudyTint.Words)
                    if (due > 0) CountPill("$due to review", StudyTint.Kanji)
                }
            }
        }
        trailing()
    }
}

/** A JLPT deck ("JLPT N4 Kanji") in its level's colour, any other in [fallback]. */
fun deckTint(title: String, fallback: StudyTint): StudyTint =
    Regex("""\bN[1-5]\b""").find(title)?.value?.let(::levelTint) ?: fallback

/** "last today", "last yesterday", "last 3 days ago", or "not studied yet". */
fun lastStudiedText(elapsed: Duration?): String = when {
    elapsed == null -> "not studied yet"
    elapsed.inWholeDays < 1L -> "last today"
    elapsed.inWholeDays == 1L -> "last yesterday"
    else -> "last ${elapsed.inWholeDays} days ago"
}

fun lastStudiedSince(lastReview: Instant?): String =
    lastStudiedText(lastReview?.let { Clock.System.now() - it })
