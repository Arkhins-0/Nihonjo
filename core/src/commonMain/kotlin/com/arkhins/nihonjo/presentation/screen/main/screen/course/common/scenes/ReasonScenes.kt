package com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.WrongRed

// region Clauses of the example

private const val SentenceEnds = "。！？!?"
private const val ClauseBreaks = "。、！？!?"

/**
 * The last piece of the grammar: は after 場合 in 火事の場合は, and across a short gap inside it,
 * ば in さえあれば or ほど in すればするほど; -1 when the example doesn't show it.
 */
internal val SceneInput.markedEnd: Int
    get() {
        var i = markedIndex
        if (i < 0) return -1
        var bridging = true
        while (bridging) {
            while (i + 1 < pieces.size && pieces[i + 1].marked) i++
            val next = pieces.indices.firstOrNull { it > i && pieces[it].marked } ?: return i
            val gap = pieces.subList(i + 1, next).joinToString("") { it.text }
            if (gap.length > 2 || gap.any { it in ClauseBreaks }) bridging = false else i = next
        }
        return i
    }

/**
 * The clause that ends just before piece [index]: 今日は寒い in 今日は寒いから, without a closing
 * は, の, が, を or も (先生 in 先生のおかげで); a long one keeps its end, where the verb is (…勉強した).
 */
internal fun SceneInput.clauseBefore(index: Int): String? {
    if (index <= 0) return null
    val text = clean(pieces.take(index).joinToString("") { it.text })
    var clause = clean(text.substring(text.indexOfLast { it in ClauseBreaks } + 1))
    if (clause.length > 2 && clause.last() in "はのがをも") clause = clause.dropLast(1)
    val focused = focus(clause) ?: return null
    return if (focused.length > 6) "…" + focused.takeLast(5) else focused
}

/** The clause after piece [index], up to the next grammar piece or the end of its sentence. */
internal fun SceneInput.clauseAfter(index: Int): String? {
    if (index < 0) return null
    val text = StringBuilder()
    var i = index + 1
    while (i < pieces.size && !pieces[i].marked) text.append(pieces[i++].text)
    // A sentence that ends with the grammar (寒いわけだ。) has nothing after it.
    if (text.firstOrNull()?.let { it in SentenceEnds } == true) return null
    var after = clean(text.toString())
    // A joining word left over from the grammar (わけではないが、一方で、) isn't part of the clause.
    val comma = after.indexOf('、')
    if (comma in 1..4 && after.take(comma).all { it in 'ぁ'..'ゖ' }) after = clean(after.substring(comma + 1))
    val end = after.indexOfFirst { it in SentenceEnds }.takeIf { it >= 0 } ?: after.length
    return focus(after.substring(0, end))
}

/** The words between the grammar's two pieces: 雨が降っ in たとえ雨が降っても. */
private fun SceneInput.clauseInside(): String? {
    val first = markedIndex
    if (first < 0) return null
    var end = first
    while (end + 1 < pieces.size && pieces[end + 1].marked) end++
    val next = pieces.indices.firstOrNull { it > end && pieces[it].marked } ?: return null
    return focus(pieces.subList(end + 1, next).joinToString("") { it.text })
}

/** The sentence before the one the grammar ends: 窓が開いてる in 窓が開いてる。寒いわけだ。 */
internal fun SceneInput.sentenceBefore(index: Int): String? {
    if (index <= 0) return null
    val text = clean(pieces.take(index).joinToString("") { it.text })
    val end = text.indexOfLast { it in SentenceEnds }
    if (end <= 0) return null
    val before = text.substring(0, end)
    return focus(before.substring(before.indexOfLast { it in ClauseBreaks } + 1))
}

/**
 * What comes before the grammar: the point's own `a` label, else the example's clause; when the
 * grammar opens the sentence (たとえ〜ても), the words between its two pieces.
 */
internal fun SceneInput.sideA(): SceneWord? =
    label("a") ?: (clauseBefore(markedIndex) ?: clauseInside())?.let { SceneWord(it, null) }

/** What comes after the grammar: the point's own `b` label, else the example's clause. */
internal fun SceneInput.sideB(): SceneWord? {
    label("b")?.let { return it }
    val end = if (clauseBefore(markedIndex) == null && clauseInside() != null) {
        // たとえ…ても: the result follows the grammar's last piece.
        pieces.indices.lastOrNull { pieces[it].marked } ?: -1
    } else markedEnd
    return clauseAfter(end)?.let { SceneWord(it, null) }
}

/**
 * The noun just before the first [particle] of the example that isn't [skip]: 社長 in 社長はもう…,
 * 先生 in 先生にほめられた, 田中さん with its さん.
 */
internal fun SceneInput.nounBefore(particle: Char, skip: String? = null): String? {
    val plain = pieces.joinToString("") { it.text }
    var at = plain.indexOf(particle)
    while (at > 0) {
        val head = plain.substring(0, at)
        var start = head.length - (NameEndings.firstOrNull { head.endsWith(it) }?.length ?: 0)
        while (start > 0 && head[start - 1].isNounLetter()) start--
        val noun = head.substring(start)
        if (noun.isNotEmpty() && noun.first().isNounLetter() && noun != skip) return noun
        at = plain.indexOf(particle, at + 1)
    }
    return null
}

private val NameEndings = listOf("さん", "さま", "くん", "ちゃん")

private fun Char.isNounLetter(): Boolean =
    this in '一'..'鿿' || this in 'ァ'..'ヺ' || this == 'ー' || this == '々'

/** A long clause cut to what follows its topic: 医者だ in 田中さんのお父さんは医者だ. */
private fun focus(text: String): String? {
    val clause = clean(text)
    if (clause.isEmpty()) return null
    if (clause.length <= 6) return clause
    val topic = clause.lastIndexOf('は')
    return if (topic in 1 until clause.length - 2) clean(clause.substring(topic + 1)) else clause
}

// endregion

// region Parts these scenes share

/**
 * A clause of the example on a card outlined in [color]: dashed for something only thought of,
 * struck through in red as [struck] goes from 0 to 1.
 */
@Composable
internal fun ClauseCard(
    word: SceneWord?,
    color: Color,
    modifier: Modifier = Modifier,
    dashed: Boolean = false,
    struck: Float = 0f,
    fontSize: Int = 15,
    max: Int = 6
) {
    Column(
        modifier = modifier
            .drawWithContent {
                val stroke = 2.dp.toPx()
                val corner = CornerRadius(14.dp.toPx())
                drawRoundRect(color.copy(alpha = 0.1f), cornerRadius = corner)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = corner,
                    style = Stroke(stroke, pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(9f, 6f)) else null)
                )
                drawContent()
                if (struck > 0f) {
                    val from = Offset(5.dp.toPx(), size.height - 5.dp.toPx())
                    val to = Offset(size.width - 5.dp.toPx(), 5.dp.toPx())
                    drawLine(WrongRed, from, from + (to - from) * struck.coerceAtMost(1f), 3.dp.toPx(), StrokeCap.Round)
                }
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = short(word?.ja ?: "…", max),
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = MaterialTheme.japaneseFontFamily,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        val en = word?.en
        if (!en.isNullOrBlank()) {
            Text(
                text = en,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/** A card or figure with a short line of English under it: "why", "result", "me". */
@Composable
internal fun SideColumn(caption: String?, shown: Float, content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        content()
        SceneCaption(caption ?: " ", Modifier.graphicsLayer { alpha = shown })
    }
}

/** Arrows sit this far up from a [SideColumn]'s bottom, level with the middle of its card. */
internal val ArrowLift: Dp = 30.dp

/**
 * An arrow drawn as [progress] goes from 0 to 1, solid or [dashed], with [label] (the grammar's
 * tile) riding above it; [reversed] points it right to left.
 */
@Composable
internal fun LinkArrow(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    width: Dp = 64.dp,
    dashed: Boolean = false,
    reversed: Boolean = false,
    label: (@Composable () -> Unit)? = null
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(36.dp), contentAlignment = Alignment.BottomCenter) {
            if (label != null) Box(Modifier.pop(((progress - 0.4f) / 0.6f).coerceIn(0f, 1f))) { label() }
        }
        Canvas(Modifier.width(width).height(18.dp)) {
            val y = size.height / 2
            val stroke = 3.dp.toPx()
            val start = if (reversed) size.width - stroke else stroke
            val end = if (reversed) stroke else size.width - stroke
            drawPartOf(Path().apply { moveTo(start, y); lineTo(end, y) }, progress, color, stroke, dashed)
            if (progress >= 1f) arrowHead(Offset(end, y), if (reversed) PI.toFloat() else 0f, color, stroke)
        }
    }
}

// endregion

// region Cause: this, so that

/**
 * A reason and what follows from it: a cause card sends an arrow to a result card. The arrow is
 * green for a good result (おかげで), red for a bad one (せいで), dashed for a maybe (せいか); with
 * the grammar at the end of the sentence (わけだ, んです) the clue is the sentence before.
 *
 * Beats: 0 the cause, 1 the arrow with the grammar, 2 the result lands, 3–4.5 the sentence.
 */
internal val CauseScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 130.dp,
    caption = { input -> causeCaption(input.param("tone") ?: "neutral") }
) { time, input ->
    val tone = input.param("tone") ?: "neutral"
    val color = when (tone) {
        "good" -> StudyTint.Sentences.color
        "bad" -> WrongRed
        else -> SceneTint.color
    }
    val before = input.sideA()
    val after = input.sideB()
    // わけだ, んです: what the grammar ends is the result, the sentence before it the reason.
    val earlier = if (after == null && input.label("a") == null) input.sentenceBefore(input.markedIndex) else null
    val cause = if (earlier != null) SceneWord(earlier, null) else before
    val result = if (earlier != null) before else after
    val basis = tone == "basis"
    Row(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SideColumn(if (basis) "clue" else "why", time.eased(0)) {
            ClauseCard(cause, MaterialTheme.colorScheme.outline, Modifier.pop(time.eased(0)))
        }
        LinkArrow(
            progress = time.eased(1),
            color = color,
            dashed = tone == "maybe",
            modifier = Modifier.padding(bottom = ArrowLift)
        ) { SceneTile(short(input.grammarLabel, 7), SceneTint, filled = true, fontSize = 15) }
        SideColumn(if (basis) "so" else "result", time.eased(2)) {
            ClauseCard(
                word = result,
                color = color,
                modifier = Modifier.pop(time.eased(2)).pulsing(time.beat(2)),
                dashed = result == null
            )
        }
    }
}

private fun causeCaption(tone: String): String = when (tone) {
    "good" -> "thanks to this"
    "bad" -> "because of this, sadly"
    "basis" -> "a clue, so it makes sense"
    "excuse" -> "explaining the reason"
    "maybe" -> "perhaps because of this"
    "response" -> "in answer to this"
    else -> "this, so that"
}

// endregion

// region Condition: a gate

/**
 * A gate between a condition and its result. The condition opens it and the result walks through
 * (ば, たら, と, なら); ても leaves it shut and the result comes over anyway; ないかぎり keeps it
 * shut in red; ばよかった leaves both dashed, only wished; たら最後 slams it behind the result;
 * と (whenever) shows a loop: every time.
 *
 * Beats: 0 the condition and the gate, 1 the grammar opens it, 2 the result through (the landing),
 * 3–4.5 the sentence.
 */
internal val ConditionScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 130.dp,
    caption = { input -> conditionCaption(input.param("kind") ?: "if") }
) { time, input ->
    val kind = input.param("kind") ?: "if"
    val amber = SceneTint.color
    val post = MaterialTheme.colorScheme.outline
    val shut = kind in setOf("even-if", "unless", "regret")
    val open = when {
        shut -> 0f
        kind == "once-inevitably" -> time.eased(1) * (1f - time.eased(2))
        else -> time.eased(1)
    }
    val bar = when {
        kind == "unless" -> WrongRed
        shut -> post
        kind == "once-inevitably" && time.now >= 2f -> WrongRed
        else -> amber
    }
    val (ifWord, thenWord) = conditionWords(kind)
    Row(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SideColumn(ifWord, time.eased(0)) {
            ClauseCard(input.sideA(), amber, Modifier.pop(time.eased(0)), dashed = kind == "regret")
        }
        SideColumn(null, 0f) {
            SceneTile(short(input.grammarLabel, 7), SceneTint, filled = true, fontSize = 15, modifier = Modifier.pop(time.eased(1)))
            Canvas(Modifier.size(width = 56.dp, height = 40.dp).graphicsLayer { alpha = time.eased(0) }) {
                val stroke = 4.dp.toPx()
                val left = stroke
                val right = size.width - stroke
                drawLine(post, Offset(left, 2.dp.toPx()), Offset(left, size.height), stroke, StrokeCap.Round)
                drawLine(post, Offset(right, 2.dp.toPx()), Offset(right, size.height), stroke, StrokeCap.Round)
                // The bar swings up from the left post as the gate opens.
                val pivot = Offset(left, size.height * 0.4f)
                val angle = -(PI.toFloat() / 2.3f) * open
                val length = right - left
                drawLine(bar, pivot, Offset(pivot.x + length * cos(angle), pivot.y + length * sin(angle)), stroke * 1.2f, StrokeCap.Round)
                if (kind == "whenever" && time.now >= 2f) {
                    // Every time: a small loop under the open gate.
                    val r = 7.dp.toPx()
                    val c = Offset(size.width / 2, size.height * 0.72f)
                    val sweep = 290f * time.eased(2)
                    drawArc(amber, -60f, sweep, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
        val through = time.span(1.3f, 2f)
        val enter = when {
            // ても: over the shut gate, from above.
            kind == "even-if" -> Modifier.appear(time.eased(2), rise = -30f)
            shut -> Modifier.appear(time.eased(2)).graphicsLayer { alpha *= 0.5f }
            else -> Modifier.appear(through).graphicsLayer { translationX = (1f - through) * -30.dp.toPx() }
        }
        SideColumn(thenWord, time.eased(2)) {
            ClauseCard(
                word = input.sideB(),
                color = if (kind == "unless") post else amber,
                modifier = enter.pulsing(time.beat(2)),
                dashed = shut && kind != "even-if"
            )
        }
    }
}

/** The small words under the condition and the result. */
private fun conditionWords(kind: String): Pair<String, String> = when (kind) {
    "even-if" -> "even if" to "still"
    "unless" -> "unless" to "no"
    "regret" -> "if only" to "would have"
    "whenever" -> "whenever" to "then"
    "once-inevitably" -> "once" to "no way back"
    "given-that" -> "if so" to "then"
    "if-then-found" -> "when I did" to "I found"
    "hypothetical" -> "in case" to "then"
    else -> "if" to "then"
}

private fun conditionCaption(kind: String): String = when (kind) {
    "whenever" -> "every time this, that"
    "if-then-found" -> "did this, and found that"
    "given-that" -> "if that's the case"
    "unless" -> "not unless this"
    "once-inevitably" -> "once this, no going back"
    "even-if" -> "even so, it still happens"
    "hypothetical" -> "in case this happens"
    "regret" -> "if only I had"
    else -> "if this, then that"
}

// endregion

// region Contrast: but, although, instead

/**
 * Two things that pull against each other. が, けど, ものの: a seesaw, the first side sinks, then
 * the second lands and tips it, the point that counts. のに: what was expected is crossed out and
 * what happened takes its place. わけではない, ないで, ずに: the first is struck through and the
 * other slides in.
 *
 * Beats: 0 the first side, 1 the grammar, 2 the second side lands, 3–4.5 the sentence.
 */
internal val ContrastScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 140.dp,
    caption = { input -> contrastCaption(input.param("kind") ?: "but") }
) { time, input ->
    when (val kind = input.param("kind") ?: "but") {
        "despite-expected" -> ExpectedShape(time, input)
        "rather-than", "instead", "without" -> SwapShape(time, input, kind)
        else -> SeesawShape(time, input)
    }
}

/** How high the seesaw's plank sits above the stage's floor. */
private val PlankLift: Dp = 20.dp

@Composable
private fun BoxScope.SeesawShape(time: SceneTime, input: SceneInput) {
    val amber = SceneTint.color
    val ink = MaterialTheme.colorScheme.outline
    // The plank's slope: the first side sinks, then the second lands and tips it the other way.
    val slope = -0.1f * time.eased(0) + 0.2f * time.eased(2)
    Column(
        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 22.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(Modifier.centerAt(0.5f)) {
            SceneTile(
                text = short(input.grammarLabel, 7),
                tint = SceneTint,
                filled = true,
                fontSize = 15,
                modifier = Modifier.pop(time.eased(1)).pulsing(time.beat(2))
            )
        }
        Box(Modifier.fillMaxWidth().height(84.dp)) {
            Canvas(Modifier.matchParentSize()) {
                val cx = size.width / 2
                val plank = size.height - PlankLift.toPx()
                val half = size.width * 0.44f
                val pivot = Path().apply {
                    moveTo(cx, plank)
                    lineTo(cx - 12.dp.toPx(), size.height)
                    lineTo(cx + 12.dp.toPx(), size.height)
                    close()
                }
                drawPath(pivot, amber)
                drawLine(ink, Offset(cx - half, plank - slope * half), Offset(cx + half, plank + slope * half), 5.dp.toPx(), StrokeCap.Round)
            }
            SeesawCard(input.sideA(), 0.22f, slope, ink, Modifier.appear(time.eased(0), rise = -24f))
            SeesawCard(input.sideB(), 0.78f, slope, amber, Modifier.appear(time.eased(2), rise = -24f))
        }
    }
}

/** A card standing on the plank at [at] of its width, riding up and down as it tips. */
@Composable
private fun BoxScope.SeesawCard(word: SceneWord?, at: Float, slope: Float, color: Color, modifier: Modifier) {
    Box(
        Modifier.align(Alignment.BottomStart)
            .graphicsLayer { translationY = -PlankLift.toPx() - 3.dp.toPx() + slope * (at - 0.5f) * size.width }
            .centerAt(at)
    ) { ClauseCard(word, color, modifier) }
}

@Composable
private fun BoxScope.ExpectedShape(time: SceneTime, input: SceneInput) {
    val amber = SceneTint.color
    val ink = MaterialTheme.colorScheme.outline
    Row(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SideColumn("did this", time.eased(0)) {
            ClauseCard(input.sideA(), ink, Modifier.pop(time.eased(0)))
        }
        LinkArrow(progress = time.eased(1), color = amber, width = 52.dp) {
            SceneTile(short(input.grammarLabel, 7), SceneTint, filled = true, fontSize = 15)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // What was expected, crossed out; under it what happened.
            ClauseCard(SceneWord("✓", "expected"), ink, Modifier.pop(time.eased(1)), dashed = true, struck = time.eased(2))
            ClauseCard(input.sideB(), amber, Modifier.appear(time.eased(2)).pulsing(time.beat(2)))
        }
    }
}

@Composable
private fun BoxScope.SwapShape(time: SceneTime, input: SceneInput, kind: String) {
    val amber = SceneTint.color
    val (notWord, butWord) = when (kind) {
        "rather-than" -> "not that" to "but this"
        "without" -> "without" to "did this"
        else -> "not this" to "this instead"
    }
    Row(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SideColumn(notWord, time.eased(0)) {
            ClauseCard(
                word = input.sideA(),
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.pop(time.eased(0)),
                dashed = kind == "rather-than",
                struck = time.eased(1)
            )
        }
        SceneTile(
            text = short(input.grammarLabel, 7),
            tint = SceneTint,
            filled = true,
            fontSize = 15,
            modifier = Modifier.padding(bottom = 26.dp).pop(time.eased(1))
        )
        SideColumn(butWord, time.eased(2)) {
            ClauseCard(
                word = input.sideB(),
                color = amber,
                modifier = Modifier.appear(time.eased(2))
                    .graphicsLayer { translationX = (1f - time.eased(2)) * 24.dp.toPx() }
                    .pulsing(time.beat(2))
            )
        }
    }
}

private fun contrastCaption(kind: String): String = when (kind) {
    "although" -> "even though this, that"
    "despite-expected" -> "expected one thing, got another"
    "concession" -> "true, but still"
    "rather-than" -> "not that, but this"
    "instead" -> "not this, this instead"
    "without" -> "without doing this"
    else -> "this, but that"
}

// endregion
