package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.exam.ExamQuestion
import com.arkhins.nihonjo.core.listening.ListeningPicture
import com.arkhins.nihonjo.core.listening.PictureKinds
import com.arkhins.nihonjo.core.listening.PicturePart
import com.arkhins.nihonjo.core.listening.clockTime
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.ChoiceState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseJapaneseText
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.courseChoiceColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// The pictures of the 聴解 picture questions, drawn from their parts: people, things, places,
// clocks and price tags in the app's study colours, with an arrow at the person who speaks.

/** How wide a scene is for its height. */
private const val SceneRatio = 1.6f

/** How wide a picture choice is for its height. */
private const val ChoiceRatio = 1.25f

/**
 * A 発話表現 scene: the picture across the width, the arrow at the person who speaks, and the
 * scene's one plain caption under it.
 */
@Composable
fun ListeningSceneCard(picture: ListeningPicture, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier.fillMaxWidth().clip(shape)
            .background(StudyTint.Dialogue.soft)
            .border(1.dp, StudyTint.Dialogue.color.copy(alpha = 0.22f), shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PictureCanvas(
            picture = picture,
            scene = true,
            modifier = Modifier.fillMaxWidth().aspectRatio(SceneRatio).clip(RoundedCornerShape(16.dp))
        )
        if (picture.caption.isNotBlank()) {
            Text(
                text = picture.caption,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

/**
 * A 課題理解 question's four pictures as a 2×2 grid of tiles numbered 1–4, each with its choice
 * written under it. A tile takes the same picked, right and wrong colours as a written choice.
 */
@Composable
fun PictureChoices(
    question: ExamQuestion,
    stateOf: (Int) -> ChoiceState,
    showFurigana: Boolean,
    onPick: (Int) -> Unit,
    tint: StudyTint = StudyTint.Dialogue
) {
    val pictures = question.choicePictures
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        pictures.indices.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { index ->
                    PictureTile(
                        number = index + 1,
                        picture = pictures[index],
                        choice = question.choices.getOrNull(index).orEmpty(),
                        state = stateOf(index),
                        showFurigana = showFurigana,
                        tint = tint,
                        onClick = { onPick(index) },
                        modifier = Modifier.weight(1f)
                    )
                }
                // An odd last row keeps its tile at half width.
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PictureTile(
    number: Int,
    picture: ListeningPicture,
    choice: String,
    state: ChoiceState,
    showFurigana: Boolean,
    tint: StudyTint,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHaptic()
    // A wrong pick is felt as well as seen, as with a written choice.
    LaunchedEffect(state) { if (state == ChoiceState.Wrong) haptic(Haptic.Reject) }
    val colors = courseChoiceColors(state, tint, colourful = true)
    val shape = RoundedCornerShape(20.dp)
    val strong = state == ChoiceState.Selected || state == ChoiceState.Right || state == ChoiceState.Wrong
    Column(
        modifier = modifier.clip(shape)
            .background(colors.container)
            .border(if (strong) 2.5.dp else 1.5.dp, colors.border, shape)
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.size(26.dp).clip(CircleShape)
                    .background(if (strong) colors.border else tint.color.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$number",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }
        PictureCanvas(
            picture = picture,
            modifier = Modifier.fillMaxWidth().aspectRatio(ChoiceRatio),
            dimmed = state == ChoiceState.Dimmed
        )
        if (choice.isNotBlank()) {
            CourseJapaneseText(
                markup = choice,
                showFurigana = showFurigana,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, textAlign = TextAlign.Center),
                color = colors.content
            )
        }
    }
}

/** A small picture for the answer review, beside a choice's reason. */
@Composable
fun PictureThumbnail(picture: ListeningPicture, modifier: Modifier = Modifier) {
    PictureCanvas(
        picture = picture,
        modifier = modifier.size(width = 84.dp, height = (84f / ChoiceRatio).dp)
            .clip(RoundedCornerShape(12.dp))
            .background(StudyTint.Dialogue.soft)
    )
}

/**
 * The picture itself. [scene] adds a wall and a floor behind the parts, and the speaker's arrow;
 * labels from the item go under their parts on a soft backing so they read on any colour.
 */
@Composable
fun PictureCanvas(
    picture: ListeningPicture,
    modifier: Modifier = Modifier,
    scene: Boolean = false,
    dimmed: Boolean = false
) {
    val palette = picturePalette()
    val measurer = rememberTextMeasurer()
    val family = MaterialTheme.japaneseFontFamily
    val wall = StudyTint.Dialogue.soft
    val floor = lerp(StudyTint.Dialogue.soft, StudyTint.Dialogue.color, 0.18f)
    val arrowColor = StudyTint.Dialogue.color
    val labelBack = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    val description = picture.description
    Canvas(modifier.semantics { contentDescription = description }) {
        val writer = PictureWriter(measurer, family, palette.ink, palette.muted)
        if (scene) {
            drawRect(wall)
            drawRect(floor, topLeft = Offset(0f, size.height * 0.8f), size = Size(size.width, size.height * 0.2f))
        }
        picture.parts.forEach { part -> drawPart(part, palette, writer) }
        if (scene) picture.arrow?.let { picture.parts.getOrNull(it) }?.let { speakerArrow(it, arrowColor) }
        picture.parts.forEach { part -> drawLabel(part, writer, labelBack) }
        if (dimmed) drawRect(Color.Gray.copy(alpha = 0.18f))
    }
}

// region Colours and text

private class PicturePalette(
    val red: Color,
    val blue: Color,
    val green: Color,
    val amber: Color,
    val violet: Color,
    val teal: Color,
    val ink: Color,
    val muted: Color,
    val dark: Boolean
) {
    val white = if (dark) Color(0xFFEDEAF2) else Color(0xFFFFFFFF)
    val black = Color(0xFF34303D)
    val brown = Color(0xFF9A6B4B)
    val wood = Color(0xFFC08A55)
    val skin = Color(0xFFF4CBA6)
    val hair = Color(0xFF3B2B28)
    val trousers = Color(0xFF414A66)
    val glass = Color(0xFFBFE3F5)
    val metal = Color(0xFFA9B1BF)
    val outline = Color(0xFF34303D).copy(alpha = 0.45f)

    fun named(name: String, default: Color): Color = when (name) {
        "red" -> red
        "blue" -> blue
        "green" -> green
        "amber" -> amber
        "violet" -> violet
        "teal" -> teal
        "white" -> white
        "black" -> black
        "brown" -> brown
        else -> default
    }
}

@Composable
private fun picturePalette(): PicturePalette {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    // The bright light-theme tints read best as drawn things on either page.
    return PicturePalette(
        red = StudyTint.Kanji.light,
        blue = StudyTint.Words.light,
        green = StudyTint.Sentences.light,
        amber = StudyTint.Grammar.light,
        violet = StudyTint.Dialogue.light,
        teal = StudyTint.Skill.light,
        ink = MaterialTheme.colorScheme.onSurface,
        muted = MaterialTheme.colorScheme.onSurfaceVariant,
        dark = dark
    )
}

private class PictureWriter(
    val measurer: TextMeasurer,
    val family: FontFamily,
    val ink: Color,
    val muted: Color
)

private fun Color.deeper(amount: Float = 0.25f): Color = lerp(this, Color.Black, amount)
private fun Color.paler(amount: Float = 0.45f): Color = lerp(this, Color.White, amount)

/** [text] centred on [center], [px] high. */
private fun DrawScope.centredText(
    writer: PictureWriter,
    text: String,
    center: Offset,
    px: Float,
    color: Color,
    bold: Boolean = true
) {
    if (text.isBlank() || px <= 1f) return
    val style = TextStyle(
        color = color,
        fontSize = px.toSp(),
        lineHeight = (px * 1.15f).toSp(),
        fontFamily = writer.family,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
    )
    val layout = writer.measurer.measure(text, style, maxLines = 1, softWrap = false)
    drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f))
}

/** A part's label and its English, under the part and kept inside the picture. */
private fun DrawScope.drawLabel(part: PicturePart, writer: PictureWriter, back: Color) {
    val label = stripFuriganaMarkup(part.label).trim()
    val english = part.en.trim()
    if (label.isEmpty() && english.isEmpty()) return
    val japaneseStyle = TextStyle(color = writer.ink, fontSize = 13.sp, fontFamily = writer.family, fontWeight = FontWeight.Bold)
    val englishStyle = TextStyle(color = writer.muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    val top = label.takeIf { it.isNotEmpty() }?.let { writer.measurer.measure(it, japaneseStyle, maxLines = 1, softWrap = false) }
    val bottom = english.takeIf { it.isNotEmpty() }?.let { writer.measurer.measure(it, englishStyle, maxLines = 1, softWrap = false) }
    val width = max(top?.size?.width ?: 0, bottom?.size?.width ?: 0).toFloat()
    val height = (top?.size?.height ?: 0) + (bottom?.size?.height ?: 0).toFloat()
    val pad = 4.dp.toPx()
    val lowest = width / 2f + pad
    val highest = size.width - width / 2f - pad
    val centerX = if (lowest <= highest) (part.x * size.width).coerceIn(lowest, highest) else size.width / 2f
    val y = (part.y * size.height + 2.dp.toPx()).coerceAtMost(size.height - height - pad)
    drawRoundRect(
        color = back,
        topLeft = Offset(centerX - width / 2f - pad, y - pad / 2f),
        size = Size(width + pad * 2f, height + pad),
        cornerRadius = CornerRadius(pad * 2f, pad * 2f)
    )
    var lineTop = y
    top?.let {
        drawText(it, topLeft = Offset(centerX - it.size.width / 2f, lineTop))
        lineTop += it.size.height
    }
    bottom?.let { drawText(it, topLeft = Offset(centerX - it.size.width / 2f, lineTop)) }
}

// endregion

// region Shapes

private fun DrawScope.box(color: Color, left: Float, top: Float, width: Float, height: Float, radius: Float = 0f) =
    drawRoundRect(color, Offset(left, top), Size(width, height), CornerRadius(radius, radius))

private fun DrawScope.outlineBox(color: Color, left: Float, top: Float, width: Float, height: Float, radius: Float, stroke: Float) =
    drawRoundRect(color, Offset(left, top), Size(width, height), CornerRadius(radius, radius), style = Stroke(stroke))

// Offset is a value class, which can't be a vararg: up to six corners, the rest left out.
private fun DrawScope.shape(
    color: Color, p0: Offset, p1: Offset, p2: Offset,
    p3: Offset? = null, p4: Offset? = null, p5: Offset? = null
) {
    val points = listOfNotNull(p0, p1, p2, p3, p4, p5)
    if (points.size < 3) return
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.line(color: Color, from: Offset, to: Offset, width: Float) =
    drawLine(color, from, to, width, StrokeCap.Round)

// endregion

// region Parts

/** How wide a thing is for its height, so several of it can stand side by side. */
private fun widthOf(kind: String): Float = when (kind) {
    "bus", "train", "counter" -> 2f
    "bed", "table", "desk" -> 1.7f
    "taxi", "bath", "station" -> 1.6f
    "shelf", "shop", "building", "house" -> 1.3f
    "bento", "plate", "computer", "aircon", "tv", "window", "papers", "letter" -> 1.1f
    else -> 0.85f
}

private fun DrawScope.drawPart(part: PicturePart, p: PicturePalette, writer: PictureWriter) {
    val bottom = part.y * size.height
    if (part.kind in PictureKinds.people) {
        person(part, part.x * size.width, bottom, p)
        return
    }
    var unit = size.height * 0.42f * part.size
    val count = part.count.coerceIn(1, PictureKinds.MaxCount)
    // A row of several shrinks to fit the picture.
    val rowWidth = unit * widthOf(part.kind) * 1.12f * count
    if (rowWidth > size.width * 0.92f) unit *= size.width * 0.92f / rowWidth
    val step = unit * widthOf(part.kind) * 1.12f
    for (i in 0 until count) {
        val x = part.x * size.width + (i - (count - 1) / 2f) * step
        thing(part, x, bottom, unit, p, writer)
    }
}

/** A person standing on ([x], [bottom]): hair, a face, clothes for the kind. */
private fun DrawScope.person(part: PicturePart, x: Float, bottom: Float, p: PicturePalette) {
    val child = part.kind == "boy" || part.kind == "girl"
    val height = size.height * 0.6f * part.size * if (child) 0.74f else 1f
    val top = bottom - height
    val r = height * 0.13f
    val headY = top + r
    val facing = if (part.flip) -1f else 1f
    val clothes = p.named(
        part.color, when (part.kind) {
            "man" -> p.blue
            "woman" -> p.red
            "boy" -> p.green
            "girl" -> p.amber
            "clerk" -> p.teal
            else -> p.white
        }
    )
    val feminine = part.kind == "woman" || part.kind == "girl"
    val legTop = bottom - height * 0.3f
    val torsoTop = top + r * 2.15f
    val shoulder = r * 1.25f

    // Long hair goes behind the head.
    if (part.kind == "woman") {
        drawCircle(p.hair, r * 1.18f, Offset(x - facing * r * 0.08f, headY + r * 0.1f))
        box(p.hair, x - r * 1.18f, headY, r * 2.36f, r * 1.55f, r * 0.5f)
    }
    if (part.kind == "girl") {
        drawCircle(p.hair, r * 0.42f, Offset(x - r * 1.15f, headY + r * 0.35f))
        drawCircle(p.hair, r * 0.42f, Offset(x + r * 1.15f, headY + r * 0.35f))
    }

    // Legs and shoes.
    val legWidth = r * 0.62f
    for (side in listOf(-1f, 1f)) {
        box(p.trousers, x + side * r * 0.42f - legWidth / 2f, legTop - r * 0.3f, legWidth, bottom - legTop + r * 0.3f - r * 0.2f, legWidth / 2f)
        drawOval(p.black, Offset(x + side * r * 0.42f - r * 0.4f + facing * r * 0.12f, bottom - r * 0.32f), Size(r * 0.8f, r * 0.34f))
    }

    // Arms, then the body over them.
    val coat = if (part.kind == "doctor") p.white else clothes
    for (side in listOf(-1f, 1f)) {
        val from = Offset(x + side * shoulder * 0.85f, torsoTop + r * 0.35f)
        val to = Offset(x + side * (shoulder + r * 0.25f), legTop - r * 0.15f)
        line(coat.deeper(0.12f), from, to, r * 0.55f)
        drawCircle(p.skin, r * 0.26f, to)
    }
    if (feminine) {
        // A dress: narrow at the shoulders, wide at the hem.
        shape(
            clothes,
            Offset(x - shoulder * 0.9f, torsoTop),
            Offset(x + shoulder * 0.9f, torsoTop),
            Offset(x + shoulder * 1.25f, legTop + r * 0.35f),
            Offset(x - shoulder * 1.25f, legTop + r * 0.35f)
        )
        box(clothes, x - shoulder * 0.9f, torsoTop - r * 0.05f, shoulder * 1.8f, r * 0.9f, r * 0.45f)
    } else {
        box(coat, x - shoulder, torsoTop, shoulder * 2f, legTop - torsoTop + r * 0.1f, r * 0.55f)
    }
    when (part.kind) {
        "doctor" -> {
            // The white coat over a blue shirt, and a stethoscope.
            box(p.blue, x - r * 0.35f, torsoTop, r * 0.7f, r * 1.1f, r * 0.2f)
            outlineBox(p.outline, x - shoulder, torsoTop, shoulder * 2f, legTop - torsoTop + r * 0.1f, r * 0.55f, r * 0.08f)
            drawCircle(p.metal, r * 0.22f, Offset(x + r * 0.55f, torsoTop + r * 1.35f))
            line(p.metal, Offset(x + r * 0.3f, torsoTop + r * 0.1f), Offset(x + r * 0.55f, torsoTop + r * 1.15f), r * 0.1f)
        }

        "clerk" -> {
            // An apron over the shirt.
            box(p.white, x - shoulder * 0.7f, torsoTop + r * 0.55f, shoulder * 1.4f, legTop - torsoTop + r * 0.1f - r * 0.55f, r * 0.3f)
            box(clothes.deeper(0.15f), x - shoulder * 0.4f, torsoTop + r * 1.05f, shoulder * 0.8f, r * 0.35f, r * 0.1f)
        }

        "man", "boy" -> shape(
            p.white,
            Offset(x - r * 0.4f, torsoTop),
            Offset(x + r * 0.4f, torsoTop),
            Offset(x, torsoTop + r * 0.5f)
        )
    }

    // Head, face and short hair.
    drawCircle(p.skin, r, Offset(x, headY))
    if (part.kind != "woman") {
        drawArc(
            color = p.hair,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(x - r * 1.04f, headY - r * 1.12f),
            size = Size(r * 2.08f, r * 1.7f)
        )
    } else {
        // A fringe across the forehead.
        drawArc(
            color = p.hair,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(x - r * 1.02f, headY - r * 1.05f),
            size = Size(r * 2.04f, r * 1.25f)
        )
    }
    val eyeY = headY + r * 0.12f
    for (side in listOf(-1f, 1f)) {
        drawCircle(p.black, r * 0.11f, Offset(x + side * r * 0.36f + facing * r * 0.18f, eyeY))
    }
    drawArc(
        color = p.black,
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(x - r * 0.25f + facing * r * 0.18f, eyeY + r * 0.1f),
        size = Size(r * 0.5f, r * 0.38f),
        style = Stroke(r * 0.08f, cap = StrokeCap.Round)
    )
    drawCircle(p.red.copy(alpha = 0.25f), r * 0.17f, Offset(x + facing * r * 0.62f, eyeY + r * 0.3f))
}

/** The arrow over the person who speaks: a thick violet arrow pointing down at their head. */
private fun DrawScope.speakerArrow(part: PicturePart, color: Color) {
    if (part.kind !in PictureKinds.people) return
    val child = part.kind == "boy" || part.kind == "girl"
    val height = size.height * 0.6f * part.size * if (child) 0.74f else 1f
    val x = part.x * size.width
    val headTop = part.y * size.height - height
    val tip = (headTop - 4.dp.toPx()).coerceAtLeast(18.dp.toPx())
    val tail = (tip - size.height * 0.2f).coerceAtLeast(2.dp.toPx())
    val width = 6.dp.toPx()
    val head = 9.dp.toPx()
    line(color, Offset(x, tail), Offset(x, tip - head * 0.8f), width)
    shape(color, Offset(x - head, tip - head * 1.3f), Offset(x + head, tip - head * 1.3f), Offset(x, tip))
}

/** One thing with its bottom centre at ([x], [b]), [u] its usual height. */
private fun DrawScope.thing(part: PicturePart, x: Float, b: Float, u: Float, p: PicturePalette, writer: PictureWriter) {
    val stroke = max(1.dp.toPx(), u * 0.035f)
    fun tinted(default: Color) = p.named(part.color, default)
    when (part.kind) {
        // region Food and drink
        "apple" -> {
            val c = Offset(x, b - u * 0.36f)
            drawCircle(tinted(p.red), u * 0.33f, c)
            drawCircle(Color.White.copy(alpha = 0.35f), u * 0.08f, Offset(c.x - u * 0.13f, c.y - u * 0.12f))
            line(p.brown, Offset(x, b - u * 0.66f), Offset(x + u * 0.04f, b - u * 0.8f), stroke * 1.4f)
            drawOval(p.green, Offset(x + u * 0.04f, b - u * 0.82f), Size(u * 0.22f, u * 0.11f))
        }

        "bread" -> {
            val color = tinted(p.amber.deeper(0.12f))
            box(color, x - u * 0.48f, b - u * 0.5f, u * 0.96f, u * 0.5f, u * 0.24f)
            for (i in -1..1) {
                line(color.paler(0.4f), Offset(x + i * u * 0.24f - u * 0.06f, b - u * 0.38f), Offset(x + i * u * 0.24f + u * 0.08f, b - u * 0.2f), stroke * 1.3f)
            }
        }

        "cake" -> {
            box(p.amber.paler(0.45f), x - u * 0.42f, b - u * 0.45f, u * 0.84f, u * 0.45f, u * 0.06f)
            box(p.white, x - u * 0.44f, b - u * 0.55f, u * 0.88f, u * 0.16f, u * 0.08f)
            outlineBox(p.outline, x - u * 0.44f, b - u * 0.55f, u * 0.88f, u * 0.55f, u * 0.08f, stroke * 0.8f)
            box(tinted(p.red).paler(0.3f), x - u * 0.42f, b - u * 0.3f, u * 0.84f, u * 0.06f)
            for (i in -1..1) drawCircle(tinted(p.red), u * 0.08f, Offset(x + i * u * 0.24f, b - u * 0.6f))
        }

        "egg" -> {
            drawOval(Color(0xFFFFF4E0), Offset(x - u * 0.24f, b - u * 0.62f), Size(u * 0.48f, u * 0.62f))
            drawOval(p.outline, Offset(x - u * 0.24f, b - u * 0.62f), Size(u * 0.48f, u * 0.62f), style = Stroke(stroke))
        }

        "milk" -> {
            val left = x - u * 0.26f
            box(p.white, left, b - u * 0.68f, u * 0.52f, u * 0.68f)
            shape(p.white, Offset(left, b - u * 0.68f), Offset(left + u * 0.52f, b - u * 0.68f), Offset(x, b - u * 0.92f))
            box(tinted(p.blue), left, b - u * 0.42f, u * 0.52f, u * 0.2f)
            outlineBox(p.outline, left, b - u * 0.68f, u * 0.52f, u * 0.68f, 0f, stroke * 0.8f)
            line(p.outline, Offset(left, b - u * 0.68f), Offset(x, b - u * 0.92f), stroke * 0.8f)
            line(p.outline, Offset(left + u * 0.52f, b - u * 0.68f), Offset(x, b - u * 0.92f), stroke * 0.8f)
        }

        "bento" -> {
            box(tinted(p.black), x - u * 0.55f, b - u * 0.5f, u * 1.1f, u * 0.5f, u * 0.08f)
            box(p.white, x - u * 0.48f, b - u * 0.43f, u * 0.5f, u * 0.36f, u * 0.05f)
            drawCircle(p.red, u * 0.06f, Offset(x - u * 0.23f, b - u * 0.25f))
            box(p.amber, x + u * 0.08f, b - u * 0.43f, u * 0.4f, u * 0.16f, u * 0.04f)
            box(p.green, x + u * 0.08f, b - u * 0.23f, u * 0.4f, u * 0.16f, u * 0.04f)
        }

        "bottle" -> {
            val color = tinted(p.blue).paler(0.35f)
            box(color, x - u * 0.18f, b - u * 0.62f, u * 0.36f, u * 0.62f, u * 0.08f)
            box(color, x - u * 0.08f, b - u * 0.8f, u * 0.16f, u * 0.22f, u * 0.04f)
            box(tinted(p.blue).deeper(0.1f), x - u * 0.09f, b - u * 0.88f, u * 0.18f, u * 0.09f, u * 0.03f)
            box(p.white, x - u * 0.18f, b - u * 0.42f, u * 0.36f, u * 0.16f)
        }

        "glass" -> {
            val glass = Path().apply {
                moveTo(x - u * 0.24f, b - u * 0.65f); lineTo(x + u * 0.24f, b - u * 0.65f)
                lineTo(x + u * 0.18f, b); lineTo(x - u * 0.18f, b); close()
            }
            drawPath(glass, p.glass.copy(alpha = 0.55f))
            shape(p.glass.deeper(0.1f), Offset(x - u * 0.21f, b - u * 0.42f), Offset(x + u * 0.21f, b - u * 0.42f), Offset(x + u * 0.18f, b), Offset(x - u * 0.18f, b))
            drawPath(glass, p.outline, style = Stroke(stroke))
        }

        "teacup" -> {
            val color = tinted(p.green)
            box(color, x - u * 0.24f, b - u * 0.5f, u * 0.48f, u * 0.5f, u * 0.12f)
            box(p.white.copy(alpha = 0.8f), x - u * 0.24f, b - u * 0.36f, u * 0.48f, u * 0.08f)
            for (i in -1..1 step 2) {
                line(p.metal.copy(alpha = 0.8f), Offset(x + i * u * 0.08f, b - u * 0.62f), Offset(x + i * u * 0.08f + u * 0.04f, b - u * 0.8f), stroke)
            }
        }

        "plate" -> {
            drawOval(p.white, Offset(x - u * 0.55f, b - u * 0.3f), Size(u * 1.1f, u * 0.3f))
            drawOval(p.outline, Offset(x - u * 0.55f, b - u * 0.3f), Size(u * 1.1f, u * 0.3f), style = Stroke(stroke))
            drawOval(p.outline, Offset(x - u * 0.34f, b - u * 0.24f), Size(u * 0.68f, u * 0.18f), style = Stroke(stroke * 0.7f))
        }
        // endregion

        // region Things to carry and wear
        "bag" -> {
            val color = tinted(p.red)
            drawArc(color.deeper(0.2f), 180f, 180f, false, Offset(x - u * 0.24f, b - u * 0.85f), Size(u * 0.48f, u * 0.5f), style = Stroke(stroke * 2f))
            box(color, x - u * 0.4f, b - u * 0.62f, u * 0.8f, u * 0.62f, u * 0.12f)
            box(color.deeper(0.15f), x - u * 0.4f, b - u * 0.62f, u * 0.8f, u * 0.16f, u * 0.08f)
            box(p.amber, x - u * 0.05f, b - u * 0.5f, u * 0.1f, u * 0.08f)
        }

        "suitcase" -> {
            val color = tinted(p.blue)
            outlineBox(p.black, x - u * 0.13f, b - u * 0.98f, u * 0.26f, u * 0.2f, u * 0.05f, stroke * 1.5f)
            box(color, x - u * 0.34f, b - u * 0.86f, u * 0.68f, u * 0.78f, u * 0.1f)
            for (i in -1..1 step 2) line(color.deeper(0.2f), Offset(x + i * u * 0.16f, b - u * 0.82f), Offset(x + i * u * 0.16f, b - u * 0.12f), stroke * 1.2f)
            for (i in -1..1 step 2) drawCircle(p.black, u * 0.06f, Offset(x + i * u * 0.24f, b - u * 0.06f))
        }

        "umbrella" -> {
            val color = tinted(p.blue)
            val half = u * 0.46f
            drawArc(color, 180f, 180f, true, Offset(x - half, b - u * 0.95f), Size(half * 2f, half * 1.1f))
            for (i in 0..3) {
                drawCircle(color.deeper(0.12f), half / 4f, Offset(x - half + half / 4f + i * half / 2f, b - u * 0.95f + half * 0.55f))
            }
            line(p.black, Offset(x, b - u * 0.42f), Offset(x, b - u * 0.12f), stroke * 1.3f)
            drawArc(p.black, 0f, 180f, false, Offset(x - u * 0.14f, b - u * 0.2f), Size(u * 0.14f, u * 0.16f), style = Stroke(stroke * 1.3f, cap = StrokeCap.Round))
        }

        "hat" -> {
            val color = tinted(p.amber)
            drawOval(color.deeper(0.1f), Offset(x - u * 0.48f, b - u * 0.2f), Size(u * 0.96f, u * 0.2f))
            box(color, x - u * 0.28f, b - u * 0.55f, u * 0.56f, u * 0.45f, u * 0.2f)
            box(tinted(p.red).takeIf { part.color.isEmpty() } ?: color.deeper(0.3f), x - u * 0.28f, b - u * 0.24f, u * 0.56f, u * 0.08f)
        }

        "shoes" -> {
            val color = tinted(p.teal)
            for (side in listOf(-1f, 1f)) {
                val left = x + side * u * 0.2f - u * 0.2f + if (side > 0) u * 0.04f else -u * 0.04f
                box(color, left, b - u * 0.3f, u * 0.4f, u * 0.24f, u * 0.1f)
                box(color, left + u * 0.02f, b - u * 0.42f, u * 0.2f, u * 0.2f, u * 0.06f)
                box(p.white, left, b - u * 0.08f, u * 0.4f, u * 0.08f, u * 0.03f)
            }
        }

        "shirt", "sweater", "coat" -> clothes(part, x, b, u, p, stroke)

        "key" -> {
            val color = tinted(p.amber)
            drawCircle(color, u * 0.16f, Offset(x - u * 0.24f, b - u * 0.3f), style = Stroke(stroke * 2.2f))
            line(color, Offset(x - u * 0.08f, b - u * 0.3f), Offset(x + u * 0.38f, b - u * 0.3f), stroke * 2.2f)
            line(color, Offset(x + u * 0.22f, b - u * 0.3f), Offset(x + u * 0.22f, b - u * 0.18f), stroke * 2f)
            line(color, Offset(x + u * 0.33f, b - u * 0.3f), Offset(x + u * 0.33f, b - u * 0.2f), stroke * 2f)
        }

        "money" -> {
            box(tinted(p.green).paler(0.3f), x - u * 0.45f, b - u * 0.5f, u * 0.62f, u * 0.36f, u * 0.04f)
            drawCircle(p.white.copy(alpha = 0.7f), u * 0.1f, Offset(x - u * 0.14f, b - u * 0.32f))
            for (i in 0..2) {
                drawOval(p.amber.deeper(0.15f), Offset(x + u * 0.02f, b - u * 0.12f - i * u * 0.09f), Size(u * 0.42f, u * 0.14f))
                drawOval(p.amber, Offset(x + u * 0.02f, b - u * 0.15f - i * u * 0.09f), Size(u * 0.42f, u * 0.14f))
            }
        }

        "phone" -> {
            box(tinted(p.black), x - u * 0.22f, b - u * 0.8f, u * 0.44f, u * 0.8f, u * 0.08f)
            box(p.teal.paler(0.55f), x - u * 0.18f, b - u * 0.72f, u * 0.36f, u * 0.6f, u * 0.04f)
            drawCircle(p.metal, u * 0.03f, Offset(x, b - u * 0.06f))
        }
        // endregion

        // region School and office
        "book" -> {
            val color = tinted(p.red)
            box(p.white, x - u * 0.32f, b - u * 0.82f, u * 0.66f, u * 0.82f, u * 0.04f)
            box(color, x - u * 0.36f, b - u * 0.84f, u * 0.64f, u * 0.84f, u * 0.05f)
            box(color.deeper(0.2f), x - u * 0.36f, b - u * 0.84f, u * 0.1f, u * 0.84f, u * 0.03f)
            box(p.white.copy(alpha = 0.85f), x - u * 0.14f, b - u * 0.66f, u * 0.32f, u * 0.12f, u * 0.02f)
        }

        "notebook" -> {
            val color = tinted(p.blue)
            box(color, x - u * 0.32f, b - u * 0.8f, u * 0.64f, u * 0.8f, u * 0.04f)
            box(p.white, x - u * 0.24f, b - u * 0.62f, u * 0.48f, u * 0.16f, u * 0.02f)
            for (i in 0..4) drawCircle(p.metal, u * 0.035f, Offset(x - u * 0.24f + i * u * 0.12f, b - u * 0.8f))
        }

        "pen" -> {
            val color = tinted(p.blue)
            val from = Offset(x - u * 0.3f, b - u * 0.08f)
            val to = Offset(x + u * 0.3f, b - u * 0.78f)
            line(color, from, to, u * 0.13f)
            line(p.black, from, Offset(from.x - u * 0.04f, from.y + u * 0.05f), u * 0.05f)
            line(color.deeper(0.3f), Offset(to.x - u * 0.12f, to.y + u * 0.14f), to, u * 0.13f)
        }

        "papers" -> {
            for (i in 2 downTo 0) {
                val left = x - u * 0.4f + i * u * 0.08f
                val top = b - u * 0.85f + i * u * 0.05f
                box(p.white, left, top, u * 0.62f, u * 0.78f, u * 0.03f)
                outlineBox(p.outline, left, top, u * 0.62f, u * 0.78f, u * 0.03f, stroke * 0.8f)
                if (i == 2) for (row in 0..3) {
                    line(p.metal, Offset(left + u * 0.1f, top + u * (0.18f + row * 0.14f)), Offset(left + u * 0.5f, top + u * (0.18f + row * 0.14f)), stroke)
                }
            }
        }

        "letter" -> {
            val left = x - u * 0.5f
            val top = b - u * 0.62f
            box(p.white, left, top, u, u * 0.62f, u * 0.04f)
            outlineBox(p.outline, left, top, u, u * 0.62f, u * 0.04f, stroke)
            line(p.outline, Offset(left, top), Offset(x, top + u * 0.34f), stroke)
            line(p.outline, Offset(left + u, top), Offset(x, top + u * 0.34f), stroke)
            drawCircle(tinted(p.red), u * 0.07f, Offset(x, top + u * 0.34f))
        }

        "computer" -> {
            box(p.black, x - u * 0.44f, b - u * 0.75f, u * 0.88f, u * 0.6f, u * 0.05f)
            box(tinted(p.teal).paler(0.5f), x - u * 0.38f, b - u * 0.7f, u * 0.76f, u * 0.5f, u * 0.03f)
            shape(p.metal, Offset(x - u * 0.5f, b - u * 0.15f), Offset(x + u * 0.5f, b - u * 0.15f), Offset(x + u * 0.56f, b), Offset(x - u * 0.56f, b))
        }

        "projector" -> {
            box(tinted(p.metal), x - u * 0.42f, b - u * 0.42f, u * 0.84f, u * 0.36f, u * 0.08f)
            drawCircle(p.black, u * 0.13f, Offset(x + u * 0.18f, b - u * 0.24f))
            drawCircle(p.glass, u * 0.08f, Offset(x + u * 0.18f, b - u * 0.24f))
            for (side in listOf(-1f, 1f)) box(p.black, x + side * u * 0.3f - u * 0.04f, b - u * 0.08f, u * 0.08f, u * 0.08f)
        }

        "seal" -> {
            val color = tinted(p.brown)
            box(color, x - u * 0.3f, b - u * 0.7f, u * 0.2f, u * 0.62f, u * 0.08f)
            drawCircle(color.deeper(0.2f), u * 0.1f, Offset(x - u * 0.2f, b - u * 0.72f))
            drawCircle(p.red, u * 0.17f, Offset(x + u * 0.22f, b - u * 0.22f), style = Stroke(stroke * 1.6f))
            drawCircle(p.red.copy(alpha = 0.35f), u * 0.12f, Offset(x + u * 0.22f, b - u * 0.22f))
        }

        "box" -> {
            val color = tinted(p.wood)
            box(color, x - u * 0.4f, b - u * 0.6f, u * 0.8f, u * 0.6f, u * 0.04f)
            box(color.paler(0.35f), x - u * 0.08f, b - u * 0.6f, u * 0.16f, u * 0.6f)
            line(color.deeper(0.2f), Offset(x - u * 0.4f, b - u * 0.48f), Offset(x + u * 0.4f, b - u * 0.48f), stroke)
        }
        // endregion

        // region Rooms and furniture
        "desk" -> {
            val color = tinted(p.wood)
            val top = b - u * 0.8f
            box(color, x - u * 0.8f, top, u * 1.6f, u * 0.12f, u * 0.04f)
            box(color.deeper(0.15f), x + u * 0.2f, top + u * 0.12f, u * 0.5f, u * 0.4f, u * 0.03f)
            box(p.amber.deeper(0.3f), x + u * 0.38f, top + u * 0.28f, u * 0.14f, u * 0.05f)
            for (side in listOf(-1f, 1f)) box(color.deeper(0.15f), x + side * u * 0.72f - u * 0.05f, top + u * 0.1f, u * 0.1f, u * 0.7f)
        }

        "chair" -> {
            val color = tinted(p.wood)
            val back = if (part.flip) 1f else -1f
            val seat = b - u * 0.42f
            box(color, x - u * 0.28f, seat, u * 0.56f, u * 0.09f, u * 0.03f)
            box(color, x + back * u * 0.24f - u * 0.05f, b - u * 0.95f, u * 0.1f, u * 0.55f, u * 0.03f)
            box(color, x + back * u * 0.1f - u * 0.17f, b - u * 0.92f, u * 0.34f, u * 0.2f, u * 0.05f)
            for (side in listOf(-1f, 1f)) box(color.deeper(0.15f), x + side * u * 0.22f - u * 0.04f, seat, u * 0.08f, u * 0.42f)
        }

        "table" -> {
            val color = tinted(p.wood)
            val top = b - u * 0.6f
            box(color, x - u * 0.85f, top, u * 1.7f, u * 0.1f, u * 0.04f)
            for (side in listOf(-1f, 1f)) box(color.deeper(0.15f), x + side * u * 0.72f - u * 0.05f, top + u * 0.08f, u * 0.1f, u * 0.52f)
        }

        "bed" -> {
            box(p.wood.deeper(0.1f), x - u * 0.95f, b - u * 0.8f, u * 0.14f, u * 0.8f, u * 0.05f)
            box(p.wood, x - u * 0.9f, b - u * 0.4f, u * 1.85f, u * 0.28f, u * 0.05f)
            box(p.white, x - u * 0.78f, b - u * 0.55f, u * 0.4f, u * 0.18f, u * 0.08f)
            box(tinted(p.blue), x - u * 0.34f, b - u * 0.55f, u * 1.28f, u * 0.2f, u * 0.06f)
            for (side in listOf(-1f, 1f)) box(p.wood.deeper(0.2f), x + side * u * 0.85f - u * 0.04f, b - u * 0.14f, u * 0.08f, u * 0.14f)
        }

        "door" -> {
            val color = tinted(p.brown)
            val width = u * 0.72f
            val height = u * 1.5f
            box(color, x - width / 2f, b - height, width, height, u * 0.04f)
            outlineBox(color.deeper(0.2f), x - width / 2f + u * 0.08f, b - height + u * 0.1f, width - u * 0.16f, height * 0.4f, u * 0.03f, stroke)
            drawCircle(p.amber, u * 0.05f, Offset(x + width / 2f - u * 0.12f, b - height * 0.45f))
            if (part.value.isNotBlank()) {
                box(p.white, x - width * 0.42f, b - height - u * 0.3f, width * 0.84f, u * 0.24f, u * 0.04f)
                outlineBox(p.outline, x - width * 0.42f, b - height - u * 0.3f, width * 0.84f, u * 0.24f, u * 0.04f, stroke * 0.8f)
                centredText(writer, part.value, Offset(x, b - height - u * 0.18f), u * 0.15f, p.black)
            }
        }

        "window" -> {
            val width = u * 1.0f
            val height = u * 0.85f
            box(tinted(p.white), x - width / 2f - u * 0.04f, b - height - u * 0.04f, width + u * 0.08f, height + u * 0.08f, u * 0.04f)
            box(p.glass, x - width / 2f, b - height, width, height)
            line(p.white, Offset(x, b - height), Offset(x, b), stroke * 1.6f)
            line(p.white, Offset(x - width / 2f, b - height / 2f), Offset(x + width / 2f, b - height / 2f), stroke * 1.6f)
            outlineBox(p.outline, x - width / 2f - u * 0.04f, b - height - u * 0.04f, width + u * 0.08f, height + u * 0.08f, u * 0.04f, stroke * 0.8f)
        }

        "shelf" -> {
            val color = tinted(p.wood)
            val width = u * 1.3f
            val height = u * 1.2f
            outlineBox(color, x - width / 2f, b - height, width, height, u * 0.03f, stroke * 2.2f)
            for (row in 1..2) line(color, Offset(x - width / 2f, b - height * row / 3f), Offset(x + width / 2f, b - height * row / 3f), stroke * 2f)
            val books = listOf(p.red, p.blue, p.green, p.amber, p.violet, p.teal)
            for (row in 0..2) for (i in 0..3) {
                val shelfBottom = b - height * row / 3f - stroke
                val bookHeight = height / 3f * (0.55f + 0.1f * ((i + row) % 3))
                box(books[(i + row * 2) % books.size], x - width / 2f + u * 0.1f + i * u * 0.16f, shelfBottom - bookHeight, u * 0.12f, bookHeight, u * 0.02f)
            }
        }

        "counter" -> {
            val color = tinted(p.wood)
            box(color, x - u * 1.0f, b - u * 0.55f, u * 2.0f, u * 0.55f, u * 0.04f)
            box(color.paler(0.3f), x - u * 1.05f, b - u * 0.6f, u * 2.1f, u * 0.1f, u * 0.04f)
        }

        "tv" -> {
            box(p.black, x - u * 0.5f, b - u * 0.8f, u, u * 0.62f, u * 0.05f)
            box(tinted(p.blue).paler(0.35f), x - u * 0.44f, b - u * 0.74f, u * 0.88f, u * 0.5f, u * 0.03f)
            box(p.black, x - u * 0.06f, b - u * 0.18f, u * 0.12f, u * 0.12f)
            box(p.black, x - u * 0.25f, b - u * 0.06f, u * 0.5f, u * 0.06f, u * 0.02f)
        }

        "aircon" -> {
            val left = x - u * 0.55f
            box(p.white, left, b - u * 0.34f, u * 1.1f, u * 0.34f, u * 0.08f)
            outlineBox(p.outline, left, b - u * 0.34f, u * 1.1f, u * 0.34f, u * 0.08f, stroke)
            line(p.outline, Offset(left + u * 0.1f, b - u * 0.08f), Offset(left + u, b - u * 0.08f), stroke)
            drawCircle(tinted(p.green), u * 0.03f, Offset(left + u * 0.95f, b - u * 0.24f))
            for (i in -1..1) {
                line(p.glass.deeper(0.15f), Offset(x + i * u * 0.3f, b + u * 0.06f), Offset(x + i * u * 0.3f + u * 0.05f, b + u * 0.22f), stroke * 1.2f)
            }
        }

        "sink" -> {
            box(p.metal, x + u * 0.05f, b - u * 0.75f, u * 0.08f, u * 0.4f, u * 0.03f)
            box(p.metal, x - u * 0.2f, b - u * 0.75f, u * 0.33f, u * 0.08f, u * 0.03f)
            for (i in 0..2) drawCircle(tinted(p.blue).paler(0.2f), u * 0.035f, Offset(x - u * 0.16f, b - u * 0.6f + i * u * 0.09f))
            box(p.white, x - u * 0.45f, b - u * 0.32f, u * 0.9f, u * 0.32f, u * 0.12f)
            outlineBox(p.outline, x - u * 0.45f, b - u * 0.32f, u * 0.9f, u * 0.32f, u * 0.12f, stroke)
        }

        "bath" -> {
            box(tinted(p.blue).paler(0.3f), x - u * 0.72f, b - u * 0.5f, u * 1.44f, u * 0.14f, u * 0.05f)
            for (i in 0..3) drawCircle(p.white, u * 0.07f, Offset(x - u * 0.45f + i * u * 0.3f, b - u * 0.52f))
            box(p.white, x - u * 0.8f, b - u * 0.42f, u * 1.6f, u * 0.38f, u * 0.14f)
            outlineBox(p.outline, x - u * 0.8f, b - u * 0.42f, u * 1.6f, u * 0.38f, u * 0.14f, stroke)
            for (side in listOf(-1f, 1f)) box(p.metal, x + side * u * 0.6f - u * 0.05f, b - u * 0.06f, u * 0.1f, u * 0.06f)
        }
        // endregion

        // region Getting about
        "bus" -> {
            val color = tinted(p.green)
            box(color, x - u * 0.95f, b - u * 0.82f, u * 1.9f, u * 0.7f, u * 0.12f)
            box(p.white.copy(alpha = 0.9f), x - u * 0.95f, b - u * 0.42f, u * 1.9f, u * 0.08f)
            for (i in 0..3) box(p.glass, x - u * 0.82f + i * u * 0.36f, b - u * 0.72f, u * 0.28f, u * 0.24f, u * 0.04f)
            box(p.glass.deeper(0.1f), x + u * 0.62f, b - u * 0.72f, u * 0.24f, u * 0.5f, u * 0.04f)
            for (side in listOf(-1f, 1f)) {
                drawCircle(p.black, u * 0.13f, Offset(x + side * u * 0.55f, b - u * 0.13f))
                drawCircle(p.metal, u * 0.05f, Offset(x + side * u * 0.55f, b - u * 0.13f))
            }
        }

        "taxi" -> {
            val color = tinted(p.amber)
            shape(color, Offset(x - u * 0.4f, b - u * 0.42f), Offset(x - u * 0.25f, b - u * 0.68f), Offset(x + u * 0.3f, b - u * 0.68f), Offset(x + u * 0.48f, b - u * 0.42f))
            box(p.glass, x - u * 0.22f, b - u * 0.63f, u * 0.22f, u * 0.18f, u * 0.03f)
            box(p.glass, x + u * 0.04f, b - u * 0.63f, u * 0.24f, u * 0.18f, u * 0.03f)
            box(color, x - u * 0.78f, b - u * 0.44f, u * 1.56f, u * 0.3f, u * 0.1f)
            box(p.white, x - u * 0.12f, b - u * 0.78f, u * 0.24f, u * 0.1f, u * 0.03f)
            box(p.black.copy(alpha = 0.7f), x - u * 0.78f, b - u * 0.3f, u * 1.56f, u * 0.05f)
            for (side in listOf(-1f, 1f)) {
                drawCircle(p.black, u * 0.13f, Offset(x + side * u * 0.48f, b - u * 0.13f))
                drawCircle(p.metal, u * 0.05f, Offset(x + side * u * 0.48f, b - u * 0.13f))
            }
        }

        "train" -> {
            val color = tinted(p.teal)
            box(p.white, x - u * 1.0f, b - u * 0.78f, u * 2.0f, u * 0.66f, u * 0.14f)
            outlineBox(p.outline, x - u * 1.0f, b - u * 0.78f, u * 2.0f, u * 0.66f, u * 0.14f, stroke * 0.8f)
            box(color, x - u * 1.0f, b - u * 0.36f, u * 2.0f, u * 0.1f)
            for (i in 0..4) box(p.glass, x - u * 0.88f + i * u * 0.36f, b - u * 0.68f, u * 0.26f, u * 0.22f, u * 0.04f)
            for (side in listOf(-1f, 1f)) for (w in listOf(0.2f, 0.45f)) {
                drawCircle(p.black, u * 0.07f, Offset(x + side * u * (0.4f + w), b - u * 0.07f))
            }
        }
        // endregion

        "medicine" -> {
            val color = tinted(p.red)
            box(p.white, x - u * 0.42f, b - u * 0.6f, u * 0.36f, u * 0.6f, u * 0.06f)
            outlineBox(p.outline, x - u * 0.42f, b - u * 0.6f, u * 0.36f, u * 0.6f, u * 0.06f, stroke)
            box(color, x - u * 0.44f, b - u * 0.72f, u * 0.4f, u * 0.14f, u * 0.04f)
            box(color, x - u * 0.3f, b - u * 0.42f, u * 0.08f, u * 0.22f)
            box(color, x - u * 0.37f, b - u * 0.35f, u * 0.22f, u * 0.08f)
            for (i in 0..1) {
                val left = x + u * 0.02f
                val top = b - u * 0.16f - i * u * 0.2f
                box(color, left, top, u * 0.2f, u * 0.14f, u * 0.07f)
                box(p.white, left + u * 0.17f, top, u * 0.2f, u * 0.14f, u * 0.07f)
                outlineBox(p.outline, left, top, u * 0.37f, u * 0.14f, u * 0.07f, stroke * 0.7f)
            }
        }

        // region Drawn from a value
        "clock" -> {
            val r = u * 0.45f
            val c = Offset(x, b - r)
            drawCircle(tinted(p.amber), r, c)
            drawCircle(p.white, r * 0.86f, c)
            for (i in 0 until 12) {
                val a = i * PI.toFloat() / 6f
                val outer = r * 0.78f
                val inner = if (i % 3 == 0) r * 0.62f else r * 0.7f
                line(p.black, Offset(c.x + sin(a) * inner, c.y - cos(a) * inner), Offset(c.x + sin(a) * outer, c.y - cos(a) * outer), stroke * if (i % 3 == 0) 1.4f else 0.8f)
            }
            clockTime(part.value)?.let { (hours, minutes) ->
                val hourAngle = ((hours % 12) + minutes / 60f) * PI.toFloat() / 6f
                val minuteAngle = minutes * PI.toFloat() / 30f
                line(p.black, c, Offset(c.x + sin(hourAngle) * r * 0.42f, c.y - cos(hourAngle) * r * 0.42f), stroke * 2.4f)
                line(tinted(p.amber).deeper(0.2f), c, Offset(c.x + sin(minuteAngle) * r * 0.66f, c.y - cos(minuteAngle) * r * 0.66f), stroke * 1.6f)
            }
            drawCircle(p.black, stroke * 1.6f, c)
        }

        "price" -> {
            val color = tinted(p.amber)
            val textHeight = u * 0.3f
            val style = TextStyle(fontSize = textHeight.toSp(), fontFamily = writer.family, fontWeight = FontWeight.Bold)
            val width = writer.measurer.measure(part.value, style, maxLines = 1, softWrap = false).size.width + u * 0.5f
            val top = b - u * 0.6f
            shape(
                color,
                Offset(x - width / 2f, top + u * 0.3f),
                Offset(x - width / 2f + u * 0.2f, top),
                Offset(x + width / 2f, top),
                Offset(x + width / 2f, top + u * 0.6f),
                Offset(x - width / 2f + u * 0.2f, top + u * 0.6f)
            )
            drawCircle(p.white, u * 0.05f, Offset(x - width / 2f + u * 0.2f, top + u * 0.3f))
            centredText(writer, part.value, Offset(x + u * 0.08f, top + u * 0.3f), textHeight, Color.White)
        }

        "sign" -> {
            val color = tinted(p.blue)
            val textHeight = u * 0.24f
            val style = TextStyle(fontSize = textHeight.toSp(), fontFamily = writer.family, fontWeight = FontWeight.Bold)
            val width = max(u * 0.7f, writer.measurer.measure(part.value, style, maxLines = 1, softWrap = false).size.width + u * 0.3f)
            val top = b - u * 0.5f
            box(p.white, x - width / 2f, top, width, u * 0.5f, u * 0.06f)
            box(color, x - width / 2f, top, width, u * 0.1f, u * 0.06f)
            outlineBox(p.outline, x - width / 2f, top, width, u * 0.5f, u * 0.06f, stroke)
            centredText(writer, part.value, Offset(x, top + u * 0.3f), textHeight, p.black)
        }
        // endregion

        // region Places
        "building", "shop", "house", "station" -> place(part, x, b, u, p, writer, stroke)
        // endregion

        // Unknown to this version: a soft placeholder, so nothing breaks.
        else -> box(p.metal.copy(alpha = 0.5f), x - u * 0.3f, b - u * 0.6f, u * 0.6f, u * 0.6f, u * 0.1f)
    }
}

/** A shirt, a sweater or a coat. A shirt's [PicturePart.value] "long" gives it long sleeves. */
private fun DrawScope.clothes(part: PicturePart, x: Float, b: Float, u: Float, p: PicturePalette, stroke: Float) {
    val color = p.named(
        part.color, when (part.kind) {
            "sweater" -> p.red
            "coat" -> p.brown
            else -> p.blue
        }
    )
    val longSleeves = part.kind != "shirt" || part.value == "long"
    val length = if (part.kind == "coat") u * 0.95f else u * 0.72f
    val top = b - length
    val half = u * 0.26f
    val sleeve = if (longSleeves) length * 0.85f else length * 0.32f
    // Sleeves, out and down from the shoulders.
    for (side in listOf(-1f, 1f)) {
        shape(
            color.deeper(0.08f),
            Offset(x + side * half, top),
            Offset(x + side * (half + u * 0.2f), top + u * 0.04f),
            Offset(x + side * (half + u * 0.26f), top + sleeve),
            Offset(x + side * (half + u * 0.08f), top + sleeve),
            Offset(x + side * half, top + u * 0.2f)
        )
    }
    box(color, x - half, top, half * 2f, length, u * 0.05f)
    // The neck.
    drawArc(p.white.takeIf { color != p.white } ?: p.metal, 0f, 180f, true, Offset(x - u * 0.1f, top - u * 0.08f), Size(u * 0.2f, u * 0.16f))
    if (color == p.white) {
        outlineBox(p.outline, x - half, top, half * 2f, length, u * 0.05f, stroke * 0.8f)
    }
    when (part.kind) {
        "sweater" -> {
            box(color.deeper(0.18f), x - half, b - u * 0.08f, half * 2f, u * 0.08f, u * 0.03f)
            for (i in 1..3) line(color.paler(0.3f), Offset(x - half, top + length * i / 4.5f), Offset(x + half, top + length * i / 4.5f), stroke)
        }

        "coat" -> {
            line(color.deeper(0.3f), Offset(x, top + u * 0.08f), Offset(x, b), stroke)
            for (i in 0..2) drawCircle(p.amber, u * 0.03f, Offset(x + u * 0.06f, top + u * (0.25f + i * 0.2f)))
            shape(color.deeper(0.15f), Offset(x - u * 0.12f, top), Offset(x, top + u * 0.25f), Offset(x - u * 0.2f, top + u * 0.1f))
            shape(color.deeper(0.15f), Offset(x + u * 0.12f, top), Offset(x, top + u * 0.25f), Offset(x + u * 0.2f, top + u * 0.1f))
        }
    }
}

/** A building, a shop with an awning, a house or a station, with [PicturePart.value] on its sign. */
private fun DrawScope.place(part: PicturePart, x: Float, b: Float, u: Float, p: PicturePalette, writer: PictureWriter, stroke: Float) {
    val color = p.named(
        part.color, when (part.kind) {
            "shop" -> p.red
            "house" -> p.amber
            "station" -> p.teal
            else -> p.blue
        }
    )
    val width = u * widthOf(part.kind)
    val height = when (part.kind) {
        "building" -> u * 1.4f
        "station" -> u * 0.95f
        else -> u * 1.05f
    }
    val left = x - width / 2f
    val top = b - height
    val wall = if (part.kind == "house") p.white else color.paler(0.72f)
    when (part.kind) {
        "house" -> {
            box(wall, left + width * 0.08f, top + height * 0.35f, width * 0.84f, height * 0.65f)
            outlineBox(p.outline, left + width * 0.08f, top + height * 0.35f, width * 0.84f, height * 0.65f, 0f, stroke * 0.8f)
            shape(color, Offset(left - width * 0.02f, top + height * 0.38f), Offset(x, top), Offset(left + width * 1.02f, top + height * 0.38f))
            box(p.brown, x - width * 0.1f, b - height * 0.38f, width * 0.2f, height * 0.38f, u * 0.03f)
            box(p.glass, left + width * 0.2f, top + height * 0.5f, width * 0.2f, height * 0.18f, u * 0.02f)
        }

        else -> {
            box(wall, left, top, width, height, u * 0.05f)
            outlineBox(color.deeper(0.1f), left, top, width, height, u * 0.05f, stroke)
            if (part.kind == "station") {
                box(color, left - width * 0.05f, top, width * 1.1f, height * 0.16f, u * 0.04f)
            }
            // Windows, under the sign.
            val rows = if (part.kind == "building") 2 else 1
            for (row in 0 until rows) for (i in 0..2) {
                box(p.glass, left + width * (0.12f + i * 0.28f), top + height * (0.4f + row * 0.2f), width * 0.18f, height * 0.12f, u * 0.02f)
            }
            if (part.kind == "shop") {
                // A striped awning.
                for (i in 0..5) {
                    box(if (i % 2 == 0) color else p.white, left + i * width / 6f, top + height * 0.24f, width / 6f, height * 0.14f)
                }
            }
            // The entrance: a dark arch for the station, a door for the rest.
            if (part.kind == "station") {
                box(p.black.copy(alpha = 0.75f), x - width * 0.18f, b - height * 0.32f, width * 0.36f, height * 0.32f, u * 0.08f)
            } else {
                box(p.glass.deeper(0.2f), x - width * 0.1f, b - height * 0.26f, width * 0.2f, height * 0.26f, u * 0.02f)
            }
        }
    }
    // The sign over the door says what the place is.
    if (part.value.isNotBlank()) {
        val textHeight = u * 0.2f
        val style = TextStyle(fontSize = textHeight.toSp(), fontFamily = writer.family, fontWeight = FontWeight.Bold)
        val signWidth = min(width * 1.05f, writer.measurer.measure(part.value, style, maxLines = 1, softWrap = false).size.width + u * 0.24f)
        val signTop = if (part.kind == "house") top + height * 0.38f else top + height * 0.04f
        box(p.white, x - signWidth / 2f, signTop, signWidth, u * 0.3f, u * 0.05f)
        outlineBox(color, x - signWidth / 2f, signTop, signWidth, u * 0.3f, u * 0.05f, stroke * 1.2f)
        centredText(writer, part.value, Offset(x, signTop + u * 0.15f), textHeight, p.black)
    }
}

// endregion
