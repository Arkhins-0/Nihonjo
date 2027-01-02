package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.arkhins_logo
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.SheetButton
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.share.rememberImageSharer
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.AppIconMark
import org.jetbrains.compose.resources.painterResource

/**
 * True inside a chart card on screen, false in the shared picture: taps that open a page (a memory
 * band, the Memory page) only work on screen.
 */
internal val LocalChartInteractive = staticCompositionLocalOf { false }

/** What a chart card shows, kept so the same chart can be drawn again in the share picture. */
class ChartSpec(
    val title: String,
    val glyph: String,
    val tint: StudyTint,
    val summary: String,
    /** The chart's key number, set big in the card's heading ("62%", "+140"); null for none. */
    val figure: String? = null,
    /** The file name of the shared picture, without ".png". */
    val fileName: String,
    /** The eyebrow of the shared picture: the page the chart comes from. */
    val eyebrow: String = "Progress",
    val eyebrowJapanese: String = "歩",
    val chart: @Composable ColumnScope.() -> Unit
)

/**
 * One chart on the Progress tab: a plain card with the chart's kanji tile, its title, its key
 * number big in the study colour and one plain line, then the chart, and a share button in the
 * corner (where the device can share pictures).
 */
@Composable
fun ChartCard(spec: ChartSpec, modifier: Modifier = Modifier) {
    val sharer = rememberImageSharer()
    var sharing by remember { mutableStateOf(false) }
    val haptic = rememberHaptic()
    Column(
        modifier.fillMaxWidth()
            .plainCard(ChartCardShape)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            GlyphTile(spec.glyph, spec.tint.block, 40.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(spec.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                if (spec.figure != null) {
                    Text(
                        spec.figure,
                        fontSize = 32.sp,
                        lineHeight = 36.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        color = spec.tint.color,
                        maxLines = 1
                    )
                }
                Text(
                    spec.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (sharer.available) {
                Box(
                    Modifier.size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable { haptic(Haptic.Tick); sharing = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Share ${spec.title}", tint = spec.tint.color, modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        CompositionLocalProvider(LocalChartInteractive provides true) { spec.chart(this) }
    }
    if (sharing) ShareChartSheet(spec, onDismiss = { sharing = false })
}

/** A solid tile in [color] with a white kanji, as on the study cards. */
@Composable
internal fun GlyphTile(glyph: String, color: Color, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(color),
        contentAlignment = Alignment.Center
    ) {
        Text(
            glyph,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.48f).sp,
            color = Color.White
        )
    }
}

/**
 * The sheet that shows the picture about to be shared, then shares exactly that: the share
 * template drawn into a layer, saved as a PNG and handed to the share sheet.
 */
@Composable
fun ShareChartSheet(spec: ChartSpec, onDismiss: () -> Unit) {
    SharePictureSheet(
        fileName = spec.fileName,
        onDismiss = onDismiss
    ) {
        ShareTemplate(eyebrow = spec.eyebrow, eyebrowJapanese = spec.eyebrowJapanese, title = spec.title, glyph = spec.glyph, summary = spec.summary) {
            Column(
                Modifier.fillMaxWidth()
                    .plainCard(ChartCardShape)
                    .padding(16.dp)
            ) { spec.chart(this) }
        }
    }
}

/** A sheet with [picture] as a preview and Share and Close buttons under it. */
@Composable
fun SharePictureSheet(
    fileName: String,
    onDismiss: () -> Unit,
    picture: @Composable () -> Unit
) {
    val sharer = rememberImageSharer()
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    MultiplatformDialog(onDismissRequest = onDismiss) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
            // What is drawn here is also recorded into the layer that becomes the picture.
            Box(
                Modifier.fillMaxWidth()
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    }
            ) { picture() }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetButton(primary = false, onClick = onDismiss) { Text("Close") }
                SheetButton(primary = true, onClick = {
                    haptic(Haptic.Press)
                    scope.launch {
                        val image = layer.toImageBitmap()
                        sharer.share(image, fileName)
                    }
                }) { Text("Share") }
            }
        }
    }
}

/**
 * The picture that gets shared: the page colour, a rose eyebrow, a big title with its kanji
 * printed faintly behind, the [content], and at the foot the date on the left and the
 * watermark on the right: the Nihonjo mark, "Nihonjo", the site and the Arkhins logo.
 */
@Composable
fun ShareTemplate(
    eyebrow: String,
    eyebrowJapanese: String,
    title: String,
    glyph: String,
    summary: String?,
    content: @Composable () -> Unit
) {
    val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp)
    ) {
        Box(Modifier.fillMaxWidth()) {
            // The faint kanji only decorates: it may reach below the title block (behind the chart)
            // but never makes the header taller.
            Box(Modifier.matchParentSize()) {
                Text(
                    glyph,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 96.sp,
                    lineHeight = 96.sp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.TopEnd)
                        .padding(top = 14.dp)
                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                )
            }
            Column {
                // The eyebrow, with the day it was made at the top right.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$eyebrowJapanese  ${eyebrow.uppercase()}",
                        style = MaterialTheme.typography.labelLarge,
                        letterSpacing = 1.2.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${today.dayOfMonth} ${months[today.monthNumber - 1]} ${today.year}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    title,
                    fontSize = 30.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp, end = if (glyph.isEmpty()) 0.dp else 64.dp)
                )
                if (summary != null) {
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        // Clear of the faint kanji, which the words used to run into.
                        modifier = Modifier.padding(top = 4.dp, end = if (glyph.isEmpty()) 0.dp else 88.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        content()
        Spacer(Modifier.height(18.dp))
        // The footer: the studio's logo bottom left, the app's mark, name and site bottom right.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(Res.drawable.arkhins_logo),
                contentDescription = "Arkhins Studio",
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.weight(1f))
            AppIconMark(size = 30.dp)
            Column(Modifier.padding(start = 8.dp)) {
                Text("Nihonjo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text("nihonjo.arkhins.com", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
