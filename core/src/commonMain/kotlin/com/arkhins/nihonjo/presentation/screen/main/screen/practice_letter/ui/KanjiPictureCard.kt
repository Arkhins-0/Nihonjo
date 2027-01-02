package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.ui

import com.arkhins.nihonjo.presentation.common.editorial.solid
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.app_data.data.KanjiPart
import com.arkhins.nihonjo.core.kanji.BookPicture
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.decodeToImageBitmap
import com.arkhins.nihonjo.core.kanji.KanjiPicture
import com.arkhins.nihonjo.core.kanji.SceneColors
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiSize

/** The colours a kanji's parts are drawn in, in the order the parts are listed. */
@Composable
fun partColors(): List<Color> = listOf(
    StudyTint.Kanji, StudyTint.Words, StudyTint.Grammar, StudyTint.Dialogue, StudyTint.Sentences, StudyTint.Skill
).map { it.color }

/**
 * A new kanji's picture: its drawing (for kanji that began as pictures) with the kanji's own
 * strokes over it, or, without a drawing, the kanji with each of its parts in its own colour.
 * A tap shows the kanji alone and back.
 */
@Composable
fun KanjiPictureCard(
    strokes: List<Path>,
    parts: List<KanjiPart>,
    picture: KanjiPicture?,
    tint: StudyTint,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHaptic()
    var showPicture by rememberSaveable { mutableStateOf(true) }
    val pictured by animateFloatAsState(if (showPicture) 1f else 0f, tween(500), label = "picture")

    val scene = remember(picture) {
        picture?.scene.orEmpty().mapNotNull { shape ->
            runCatching { PathParser().parsePathString(shape.d).toPath() }.getOrNull()?.let { shape to it }
        }
    }
    val hasScene = scene.isNotEmpty()
    val colors = partColors()
    val tintColor = tint.color
    val ink = MaterialTheme.colorScheme.onSurface
    val strokeColors = remember(parts, colors) {
        buildMap { parts.forEachIndexed { i, part -> part.strokeIndices.forEach { put(it, colors[i % colors.size]) } } }
    }

    Box(
        modifier = modifier.fillMaxWidth().plainCard(RoundedCornerShape(28.dp))
            .clickable { haptic(Haptic.Tick); showPicture = !showPicture }
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1f)) {
            val s = size.minDimension / KanjiSize
            translate((size.width - KanjiSize * s) / 2f, (size.height - KanjiSize * s) / 2f) {
                scale(s, s, pivot = Offset.Zero) {
                    if (pictured > 0f) scene.forEach { (shape, path) ->
                        val color = if (shape.c == SceneColors.Tint) tintColor.copy(alpha = 0.2f)
                        else Color(SceneColors.colors[shape.c] ?: 0xFF9A8F96)
                        drawPath(
                            path = path,
                            color = color,
                            alpha = pictured * color.alpha,
                            style = if (shape.w > 0f) Stroke(shape.w, cap = StrokeCap.Round, join = StrokeJoin.Round) else Fill
                        )
                    }
                    strokes.forEachIndexed { index, path ->
                        // Over a drawing the strokes are the kanji red; on their own, each part has its colour.
                        val pictureColor = if (hasScene) tintColor.copy(alpha = 0.9f) else strokeColors[index] ?: tintColor
                        val color = lerpColor(tintColor, pictureColor, pictured)
                        val width = if (hasScene) 4f + 2f * pictured else 4f + pictured
                        drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.align(Alignment.TopEnd).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)).padding(3.dp)
        ) {
            SwitchLabel("Picture", showPicture, tint.solid)
            SwitchLabel("Kanji", !showPicture, tint.solid)
        }
    }
}

@Composable
private fun SwitchLabel(text: String, selected: Boolean, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clip(CircleShape).background(if (selected) color else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

private fun lerpColor(from: Color, to: Color, f: Float): Color = Color(
    red = from.red + (to.red - from.red) * f,
    green = from.green + (to.green - from.green) * f,
    blue = from.blue + (to.blue - from.blue) * f,
    alpha = from.alpha + (to.alpha - from.alpha) * f
)

/**
 * The first page's card when a book has the kanji: the book's picture on the left, on white as in
 * the book, and the kanji on the right drawn from its strokes with each part in its colour. Under
 * them the book's description as text: the English with the word the book prints in bold in bold
 * and the kanji's colour, and the Japanese under it.
 */
@Composable
fun SideBySidePictureCard(
    character: String,
    picture: BookPicture,
    strokes: List<Path>,
    parts: List<KanjiPart>,
    tint: StudyTint,
    modifier: Modifier = Modifier
) {
    val colors = partColors()
    val ink = MaterialTheme.colorScheme.onSurface
    val strokeColors = remember(parts, colors) {
        buildMap { parts.forEachIndexed { i, part -> part.strokeIndices.forEach { put(it, colors[i % colors.size]) } } }
    }
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier = modifier.fillMaxWidth().plainCard(shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // The book's pictures are mostly wider than tall, so the picture has more of the row than the kanji.
            BookPictureImage(picture, character, Modifier.weight(1.3f))
            Canvas(Modifier.weight(1f).aspectRatio(1f).padding(6.dp)) {
                val s = size.minDimension / KanjiSize
                translate((size.width - KanjiSize * s) / 2f, (size.height - KanjiSize * s) / 2f) {
                    scale(s, s, pivot = Offset.Zero) {
                        strokes.forEachIndexed { index, path ->
                            drawPath(path, strokeColors[index] ?: ink, style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                }
            }
        }
        picture.hint?.takeIf { it.isNotBlank() }?.let { BookDescription(it, tint) }
    }
}

/**
 * A book's picture, black on white as in the book: kept on its white, with round corners, at the
 * book's own shape (mostly wider than tall). Used beside the kanji in a lesson and on the kanji's page.
 */
@Composable
fun BookPictureImage(picture: BookPicture, character: String, modifier: Modifier = Modifier) {
    val bitmap = remember(picture) { runCatching { picture.image.decodeToImageBitmap() }.getOrNull() }
    Box(
        modifier.aspectRatio(1.3f).clip(RoundedCornerShape(18.dp)).background(Color.White).padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) Image(bitmap, "Picture of $character", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
    }
}

/**
 * The book's description: its first line the English, with the book's bold words between double
 * stars ("the shape of the **sun**"); the lines after it the Japanese.
 */
@Composable
fun BookDescription(
    description: String,
    tint: StudyTint,
    /** Set on a solid colour block: white words, with the marked ones in gold. */
    onBlock: Boolean = false
) {
    val lines = description.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val english = lines.firstOrNull() ?: return
    val highlight = SpanStyle(fontWeight = FontWeight.Bold, color = if (onBlock) Color(0xFFFFE08A) else tint.color)
    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = remember(english, highlight) { boldMarked(english, highlight) },
            style = MaterialTheme.typography.bodyLarge,
            color = if (onBlock) Color.White else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        lines.drop(1).forEach { japanese ->
            Text(
                text = japanese,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = MaterialTheme.japaneseFontFamily,
                color = if (onBlock) Color.White.copy(alpha = 0.86f) else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** "a **bold** word" as text with the starred words in [style]. */
internal fun boldMarked(text: String, style: SpanStyle): AnnotatedString = buildAnnotatedString {
    text.split("**").forEachIndexed { i, piece ->
        if (i % 2 == 1) withStyle(style) { append(piece) } else append(piece)
    }
}

/**
 * The kanji's pictures from the owner's own books, on white like the page they came from. Only
 * the alpha has them; elsewhere [pictures] is empty and nothing shows.
 */
@Composable
fun BookPicturesSection(pictures: List<BookPicture>, tint: StudyTint, modifier: Modifier = Modifier) {
    if (pictures.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "FROM YOUR BOOKS",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            color = tint.color
        )
        pictures.forEach { picture ->
            val bitmap = remember(picture) { runCatching { picture.image.decodeToImageBitmap() }.getOrNull() }
            val shape = RoundedCornerShape(22.dp)
            Column(
                modifier = Modifier.fillMaxWidth().plainCard(shape).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)
                            .clip(RoundedCornerShape(16.dp)).background(Color.White).padding(8.dp)
                    )
                }
                picture.hint?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                // No source name: picture credits are on the website only.
            }
        }
    }
}

/** The hint, with each part named in it shown in its own colour. */
@Composable
fun KanjiPictureHint(hint: String, parts: List<KanjiPart>, modifier: Modifier = Modifier) {
    val colors = partColors()
    val jp = MaterialTheme.japaneseFontFamily
    val text: AnnotatedString = remember(hint, parts, colors) {
        val colorOf = parts.mapIndexed { i, p -> p.radical to colors[i % colors.size] }.toMap()
        buildAnnotatedString {
            var i = 0
            while (i < hint.length) {
                val match = colorOf.keys.filter { hint.startsWith(it, i) }.maxByOrNull { it.length }
                if (match != null) {
                    withStyle(SpanStyle(color = colorOf.getValue(match), fontFamily = jp, fontWeight = FontWeight.Bold)) { append(match) }
                    i += match.length
                } else {
                    val cp = if (hint[i].isHighSurrogate() && i + 1 < hint.length) 2 else 1
                    append(hint, i, i + cp)
                    i += cp
                }
            }
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.fillMaxWidth()
    )
}
