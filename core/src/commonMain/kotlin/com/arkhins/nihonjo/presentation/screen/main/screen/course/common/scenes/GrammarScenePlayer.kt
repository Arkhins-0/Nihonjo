package com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes

import com.arkhins.nihonjo.presentation.common.ui.rememberReducedMotion
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.course.GrammarExample
import com.arkhins.nihonjo.core.course.GrammarPoint
import com.arkhins.nihonjo.core.course.GrammarScene
import com.arkhins.nihonjo.core.course.parseFuriganaMarkup
import com.arkhins.nihonjo.core.course.hasUnmetKanji
import com.arkhins.nihonjo.core.course.unmetKanjiParts
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.FuriganaCell
import com.arkhins.nihonjo.presentation.common.ui.FuriganaPart
import com.arkhins.nihonjo.presentation.common.ui.furiganaLayout
import androidx.compose.ui.text.rememberTextMeasurer
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.LocalKnownKanji
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.LocalMetKanji
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.grammarKeys

/** How long one beat of a scene lasts: one thing moving. */
private const val BeatMillis = 900

/**
 * Where a scene is in its play, in beats: 0 at the start, [SceneSpec.beats] at the end. A scene
 * reads it while drawing, so only what moves is redrawn.
 */
@Stable
class SceneTime internal constructor(private val progress: () -> Float) {

    val now: Float get() = progress()

    /** How far beat [index] has gone, 0 to 1. */
    fun beat(index: Int): Float = (progress() - index).coerceIn(0f, 1f)

    /** The same, eased so things settle instead of stopping dead. */
    fun eased(index: Int): Float = FastOutSlowInEasing.transform(beat(index))

    /** How far the stretch from beat [from] to beat [to] has gone, 0 to 1. */
    fun span(from: Float, to: Float): Float = ((progress() - from) / (to - from)).coerceIn(0f, 1f)
}

/** What a scene acts out: the point, its settings, the example it uses, cut into pieces to show. */
class SceneInput internal constructor(
    val point: GrammarPoint,
    val scene: GrammarScene?,
    val example: GrammarExample,
    val keys: List<String>,
    val pieces: List<ScenePiece>
) {
    fun param(name: String): String? = scene?.param(name)?.takeIf { it.isNotBlank() }
    val variant: String? get() = scene?.variant

    /** A word of the example the scene shows ([name] a, b, giver…), with its English. */
    fun label(name: String): SceneWord? = param(name)?.let { SceneWord(it, param("${name}_en")) }
}

/**
 * A scene: how many beats it plays, the beat on which the grammar lands (a haptic tick, and the
 * voice on a replay), when the example sentence builds under it, and the stage it draws.
 */
class SceneSpec(
    val beats: Float,
    val landing: Float,
    val sentenceFrom: Float,
    val sentenceTo: Float,
    val stageHeight: Dp = 130.dp,
    /** The plain line under the stage when the point has no caption of its own. */
    val caption: (SceneInput) -> String? = { null },
    val stage: @Composable BoxScope.(time: SceneTime, input: SceneInput) -> Unit
)

/** A piece of the example as a scene labels it: 手を洗う, "wash hands". */
class SceneWord(val ja: String, val en: String?)

/** The scene for a point's animation; `build`, and any scene not known, builds the sentence. */
internal fun sceneSpec(scene: GrammarScene?): SceneSpec = when (scene?.scene) {
    "morph" -> morphScene(scene)
    "particle" -> ParticleScene
    "distance" -> DistanceScene
    "timeline" -> TimelineScene
    "compare" -> CompareScene
    "rule" -> RuleScene
    "certainty" -> CertaintyScene
    "question" -> QuestionScene
    "giving" -> GivingScene
    "goal" -> GoalScene
    "change" -> ChangeScene
    "cause" -> CauseScene
    "condition" -> ConditionScene
    "contrast" -> ContrastScene
    "feeling" -> FeelingScene
    "stack" -> StackScene
    "pick" -> PickScene
    "evidence" -> EvidenceScene
    "lens" -> LensScene
    "voice" -> VoiceScene
    "meter" -> MeterScene
    "register" -> RegisterScene
    "topic" -> TopicScene
    else -> BuildScene
}

/**
 * A grammar point acted out: a short scene on a card with its example sentence building under it.
 * It plays once on opening; a tap plays it again, with the voice reading the sentence.
 */
@Composable
fun GrammarScenePlayer(
    point: GrammarPoint,
    showFurigana: Boolean,
    modifier: Modifier = Modifier
) {
    val example = point.examples.getOrNull(point.scene?.example ?: 0) ?: point.examples.firstOrNull() ?: return
    val known = LocalKnownKanji.current
    val met = LocalMetKanji.current
    val input = remember(point, example, known, met) {
        val keys = grammarKeys(point.pattern)
        SceneInput(point, point.scene, example, keys, scenePieces(example.ja, keys, known, met))
    }
    val spec = remember(point.scene) { sceneSpec(point.scene) }

    val progress = remember(point.id) { Animatable(0f) }
    var plays by remember(point.id) { mutableIntStateOf(0) }
    val haptic = rememberHaptic()
    val speech = koinInject<JapaneseSpeech>()
    val speakText = remember(example) { speakTextOfMarkup(example.ja) }

    val reducedMotion = rememberReducedMotion()
    LaunchedEffect(point.id, plays) {
        if (reducedMotion) {
            // Animations off on the phone: the finished picture at once, still read aloud.
            progress.snapTo(spec.beats)
            if (plays > 0) speech.speak(speakText)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        delay(if (plays == 0) 450L else 150L)
        progress.animateTo(spec.landing, tween((spec.landing * BeatMillis).toInt(), easing = LinearEasing))
        haptic(Haptic.Tick)
        // The sentence is read aloud as the grammar lands, the first time and on every replay.
        speech.speak(speakText)
        progress.animateTo(spec.beats, tween(((spec.beats - spec.landing) * BeatMillis).toInt(), easing = LinearEasing))
    }
    DisposableEffect(speakText) {
        onDispose { if (speech.speaking.value == speakText) speech.stop() }
    }

    val time = remember(progress) { SceneTime { progress.value } }
    val tint = StudyTint.Grammar
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier.fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.5.dp, tint.color.copy(alpha = 0.35f), shape)
            .clickable { plays++ }
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Scenes are laid out for at least StageMinWidth; on a narrower card the stage is
            // shrunk to fit, so the right-hand card is never cut off.
            val full = maxWidth
            val scale = (full / StageMinWidth).coerceAtMost(1f)
            Box(Modifier.fillMaxWidth().height(spec.stageHeight * scale)) {
                Box(
                    Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                        .requiredWidth(if (scale < 1f) StageMinWidth else full)
                        .requiredHeight(spec.stageHeight)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                ) {
                    spec.stage(this, time, input)
                }
            }
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = "Play again",
                tint = tint.color.copy(alpha = 0.8f),
                modifier = Modifier.align(Alignment.TopEnd).size(20.dp)
            )
        }
        // What the scene says, in one plain line for this point.
        (input.param("caption") ?: spec.caption(input))?.let { caption ->
            Text(
                text = caption,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = tint.color,
                modifier = Modifier.padding(top = 2.dp)
                    .graphicsLayer { alpha = time.span(spec.landing - 0.5f, spec.landing + 0.3f) }
            )
        }
        SceneSentence(input.pieces, showFurigana, time.span(spec.sentenceFrom, spec.sentenceTo), tint)
        Text(
            text = example.en,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
                .graphicsLayer { alpha = time.span(spec.sentenceTo, spec.sentenceTo + 0.6f) }
        )
    }
}

/** The narrowest stage the scenes are laid out for; narrower cards scale it down. */
private val StageMinWidth = 300.dp

/** A piece of the example as the scene shows it: a word with its reading, or a run of kana. */
class ScenePiece(
    val text: String,
    val reading: String?,
    val showReading: Boolean,
    val marked: Boolean
)

/**
 * The example cut into pieces to build one by one: each word with a reading on its own, kana runs
 * split where the grammar starts and ends; punctuation is never marked. A word with a kanji not in
 * [met] is written in its reading (see LocalMetKanji).
 */
internal fun scenePieces(markup: String, keys: List<String>, known: Set<Char>?, met: Set<Char>? = null): List<ScenePiece> {
    val furigana = parseFuriganaMarkup(markup)
    val plain = furigana.compounds.joinToString("") { it.text }
    val marked = BooleanArray(plain.length)
    keys.forEach { key ->
        var at = plain.indexOf(key)
        while (at >= 0 && (at until at + key.length).any { marked[it] }) at = plain.indexOf(key, at + 1)
        if (at >= 0) for (i in at until at + key.length) marked[i] = true
    }
    val unmet = known?.let { furigana.unmetKanjiParts(it) }
    val pieces = mutableListOf<ScenePiece>()
    var offset = 0
    furigana.compounds.forEachIndexed { part, compound ->
        val text = compound.text
        if (compound.annotation != null && met != null && text.hasUnmetKanji(met)) {
            pieces += ScenePiece(
                text = compound.annotation,
                reading = null,
                showReading = false,
                marked = (offset until offset + text.length).any { marked[it] }
            )
        } else if (compound.annotation != null) {
            pieces += ScenePiece(
                text = text,
                reading = compound.annotation,
                showReading = unmet?.contains(part) ?: true,
                marked = (offset until offset + text.length).any { marked[it] }
            )
        } else {
            var run = StringBuilder()
            var runMarked = false
            text.forEachIndexed { i, c ->
                // Punctuation is never part of the grammar, so it isn't marked with it.
                val m = marked[offset + i] && c !in Punctuation
                if (run.isNotEmpty() && m != runMarked) {
                    pieces += ScenePiece(run.toString(), null, false, runMarked)
                    run = StringBuilder()
                }
                if (run.isEmpty()) runMarked = m
                run.append(c)
            }
            if (run.isNotEmpty()) pieces += ScenePiece(run.toString(), null, false, runMarked)
        }
        offset += text.length
    }
    return pieces
}

private val Punctuation = setOf('、', '。', '！', '？', '!', '?', '」', '』', '）', ')', '…', '，', '．')

/** The example building piece by piece as [reveal] goes from 0 to 1, the grammar in the [tint]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SceneSentence(
    pieces: List<ScenePiece>,
    showFurigana: Boolean,
    reveal: Float,
    tint: StudyTint
) {
    val textStyle = MaterialTheme.typography.titleLarge.copy(
        fontFamily = MaterialTheme.japaneseFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp
    )
    val annotationStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MaterialTheme.japaneseFontFamily)
    val color = MaterialTheme.colorScheme.onSurface
    val accent = tint.color
    val soft = tint.soft
    val count = pieces.size.coerceAtLeast(1)
    // Where each piece goes: a reading hangs over the kana beside it as far as it needs (the
    // shared furigana layout), so no gap opens around a word with a reading.
    val measurer = rememberTextMeasurer()
    val places = remember(pieces, showFurigana, textStyle, annotationStyle) {
        val letter = measurer.measure("あ", textStyle).size.width.toFloat()
        furiganaLayout(
            parts = pieces.map { piece ->
                FuriganaPart(
                    textWidth = measurer.measure(piece.text, textStyle).size.width.toFloat(),
                    readingWidth = piece.reading?.takeIf { showFurigana }
                        ?.let { measurer.measure(it, annotationStyle, maxLines = 1).size.width.toFloat() }
                )
            },
            edgeRoom = letter * 0.75f,
            spacing = letter * 0.12f
        )
    }
    FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        pieces.forEachIndexed { index, piece ->
            val shown = (reveal * count - index).coerceIn(0f, 1f)
            val place = places[index]
            FuriganaCell(
                width = place.width,
                shift = place.shift,
                modifier = Modifier.graphicsLayer {
                    alpha = shown
                    translationY = (1f - shown) * 14.dp.toPx()
                }
            ) {
                if (showFurigana) {
                    Text(
                        text = piece.reading.orEmpty(),
                        style = annotationStyle,
                        color = if (piece.showReading) color else androidx.compose.ui.graphics.Color.Transparent,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Text(
                    text = piece.text,
                    style = textStyle,
                    color = if (piece.marked) accent else color,
                    modifier = if (piece.marked) Modifier.background(soft, RoundedCornerShape(4.dp)) else Modifier
                )
            }
        }
    }
}
