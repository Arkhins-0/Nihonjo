package com.arkhins.nihonjo.presentation.common.ui

import com.arkhins.nihonjo.core.speech.toSpeakText
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.PlayButton
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.course.parseFuriganaMarkup
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.ListenResult
import com.arkhins.nihonjo.core.speech.PitchRecorder
import com.arkhins.nihonjo.core.speech.SpeakingScore
import com.arkhins.nihonjo.core.speech.SpeechListener
import com.arkhins.nihonjo.core.speech.pitchContour
import com.arkhins.nihonjo.core.speech.speakingScore
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.SoftNote
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.softCard
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * A small microphone that opens [SayItSheet] for a sentence in course markup. Nothing where
 * the phone has no microphone to use.
 */
@Composable
fun SayItButton(markup: String, tint: StudyTint, modifier: Modifier = Modifier) {
    val sentence = remember(markup) { parseFuriganaMarkup(markup) }
    SayItButton(sentence, tint, modifier)
}

/** The same, for a sentence with its readings. */
@Composable
fun SayItButton(sentence: FuriganaString, tint: StudyTint, modifier: Modifier = Modifier) {
    val permission = rememberMicPermission() ?: return
    var open by remember { mutableStateOf(false) }
    Box(
        modifier = modifier.size(34.dp).clip(CircleShape).background(tint.soft).clickable { open = true },
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.Mic, contentDescription = "Say it", tint = tint.color, modifier = Modifier.size(20.dp))
    }
    if (open) SayItSheet(sentence, permission, onDismiss = { open = false })
}

private sealed interface Listening {
    data object Idle : Listening
    data object On : Listening
    data class Done(val score: SpeakingScore) : Listening
    data class Problem(val message: String) : Listening
}

private sealed interface Shadowing {
    data object Idle : Shadowing
    data object Recording : Shadowing
    data object Working : Shadowing
    data class Done(val voice: List<Float?>, val you: List<Float?>) : Shadowing
    data class Problem(val message: String) : Shadowing
}

/**
 * Saying a sentence back. "Say it" listens with the phone's speech recognition and marks each
 * word heard (green) or missed (red), with a score; "Pitch line" records the learner and draws
 * their pitch under the voice's, both on the same scale, to shadow the melody of the sentence.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SayItSheet(sentence: FuriganaString, permission: MicPermission, onDismiss: () -> Unit) {
    val speech = koinInject<JapaneseSpeech>()
    val listener = koinInject<SpeechListener>()
    val recorder = koinInject<PitchRecorder>()
    val scope = rememberCoroutineScope()
    val speakText = remember(sentence) { sentence.toSpeakText() }

    var listening by remember { mutableStateOf<Listening>(Listening.Idle) }
    var shadowing by remember { mutableStateOf<Shadowing>(Shadowing.Idle) }
    var level by remember { mutableFloatStateOf(0f) }
    var job by remember { mutableStateOf<Job?>(null) }
    var voiceLine by remember { mutableStateOf<List<Float?>?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            job?.cancel()
            listener.cancel()
            recorder.stop()
        }
    }

    fun withMic(action: () -> Unit) {
        if (permission.granted) action() else permission.request { given ->
            if (given) action() else listening = Listening.Problem("Nihonjo needs the microphone to hear you. Allow it and try again.")
        }
    }

    fun sayIt() = withMic {
        speech.stop()
        job?.cancel()
        listening = Listening.On
        job = scope.launch {
            listening = when (val result = listener.listen { level = it }) {
                is ListenResult.Heard -> speakingScore(sentence, result.texts)?.let { Listening.Done(it) }
                    ?: Listening.Problem("Nothing to compare. Try again.")
                ListenResult.NothingHeard -> Listening.Problem("Nothing heard. Hold the phone closer and say it again.")
                ListenResult.NoPermission -> Listening.Problem("Nihonjo needs the microphone to hear you.")
                is ListenResult.Failed -> Listening.Problem(result.reason)
            }
            level = 0f
        }
    }

    fun recordPitch() = withMic {
        if (shadowing == Shadowing.Recording) {
            recorder.stop()
            return@withMic
        }
        speech.stop()
        job?.cancel()
        shadowing = Shadowing.Recording
        job = scope.launch {
            val you = recorder.record(maxMillis = 8_000) { level = it }
            level = 0f
            shadowing = Shadowing.Working
            val voice = voiceLine ?: recorder.voicePitch(speakText.kana, rate = 0.9f)?.let(::pitchContour)?.also { voiceLine = it }
            val yours = you?.let(::pitchContour).orEmpty()
            shadowing = when {
                you == null -> Shadowing.Problem("The microphone couldn't record. Try again.")
                yours.isEmpty() -> Shadowing.Problem("No voice in the recording. Say the sentence a little louder.")
                // Where the voice can't be recorded, the learner's own line is still shown.
                voice.isNullOrEmpty() -> Shadowing.Done(emptyList(), yours)
                else -> Shadowing.Done(voice, yours)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = { BottomSheetDefaults.DragHandle(color = StudyTint.Dialogue.color, width = 32.dp, height = 4.dp) }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = EditorialMargin).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "SAY IT  話す",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = StudyTint.Dialogue.color
            )

            // The sentence; after a try, each part green when heard and red when missed.
            val heardParts = (listening as? Listening.Done)?.score?.heardParts
            ScoredSentence(sentence, heardParts)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                PlayButton(speakText, tint = StudyTint.Dialogue.color)
                Text(
                    text = "Listen first, then say it the same way.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (listener.isAvailable) {
                BigMicButton(
                    title = if (listening == Listening.On) "Listening…" else "Say it",
                    detail = if (listening == Listening.On) "Say the sentence now" else "The phone hears you and checks each word",
                    active = listening == Listening.On,
                    level = level,
                    tint = StudyTint.Dialogue,
                    onClick = { if (listening != Listening.On) sayIt() else listener.cancel() }
                )
            }

            when (val state = listening) {
                is Listening.Done -> {
                    val tint = when {
                        state.score.percent >= 90 -> StudyTint.Sentences
                        state.score.percent >= 70 -> StudyTint.Grammar
                        else -> StudyTint.Kanji
                    }
                    SoftNote("${state.score.percent}%  ·  ${state.score.verdict}\nHeard: ${state.score.heard}", tint)
                }
                is Listening.Problem -> SoftNote(state.message, StudyTint.Kanji)
                else -> Unit
            }

            if (recorder.isAvailable) {
                BigMicButton(
                    title = when (shadowing) {
                        Shadowing.Recording -> "Recording… tap to stop"
                        Shadowing.Working -> "Drawing the lines…"
                        else -> "Pitch line"
                    },
                    detail = "Record yourself and see your pitch beside the voice's",
                    active = shadowing == Shadowing.Recording,
                    level = level,
                    tint = StudyTint.Skill,
                    icon = Icons.Rounded.GraphicEq,
                    onClick = { if (shadowing != Shadowing.Working) recordPitch() }
                )
            }

            when (val state = shadowing) {
                is Shadowing.Done -> PitchLines(state.voice, state.you)
                is Shadowing.Problem -> SoftNote(state.message, StudyTint.Kanji)
                else -> Unit
            }
        }
    }
}

/** The sentence with its readings, each part coloured by whether it was heard; plain before a try. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScoredSentence(sentence: FuriganaString, heardParts: List<Boolean>?) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().softCard(StudyTint.Dialogue).padding(horizontal = 16.dp, vertical = 14.dp),
        // Kana with no reading above sit on the same line as the kanji, not up with the readings.
        itemVerticalAlignment = Alignment.Bottom
    ) {
        sentence.compounds.forEachIndexed { index, part ->
            val color = when (heardParts?.getOrNull(index)) {
                true -> StudyTint.Sentences.color
                false -> StudyTint.Kanji.color
                null -> MaterialTheme.colorScheme.onSurface
            }
            FuriganaText(
                furiganaString = FuriganaString(listOf(part)),
                color = color,
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = MaterialTheme.japaneseFontFamily
                )
            )
        }
    }
}

/** A wide soft card with a round microphone tile that grows with the voice while it listens. */
@Composable
private fun BigMicButton(
    title: String,
    detail: String,
    active: Boolean,
    level: Float,
    tint: StudyTint,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Rounded.Mic
) {
    val pulse by animateFloatAsState(if (active) 1f + level * 0.35f else 1f, label = "mic level")
    Row(
        modifier = Modifier.fillMaxWidth().softCard(tint, RoundedCornerShape(22.dp)).clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(52.dp * pulse).clip(CircleShape).background(tint.color.copy(alpha = if (active) 0.3f else 0f)))
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(15.dp)).background(tint.color),
                contentAlignment = Alignment.Center
            ) {
                Icon(if (active) Icons.Rounded.Stop else icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * The voice's pitch line (violet) over the learner's (teal), each stretched to the same width
 * and in semitones from its own middle, so the shape of the melody is what is compared.
 */
@Composable
private fun PitchLines(voice: List<Float?>, you: List<Float?>) {
    val voiceColor = StudyTint.Dialogue.color
    val youColor = StudyTint.Skill.color
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier.fillMaxWidth().softCard(StudyTint.Skill).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            // Six semitones up and down fill the height.
            val range = 6f
            drawLine(grid, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
            fun line(points: List<Float?>, color: Color, dy: Float) {
                if (points.size < 2) return
                val step = size.width / (points.size - 1)
                for (i in 1 until points.size) {
                    val a = points[i - 1] ?: continue
                    val b = points[i] ?: continue
                    fun y(v: Float) = (size.height / 2 - v.coerceIn(-range, range) / range * (size.height / 2 - 8.dp.toPx())) + dy
                    drawLine(color, Offset((i - 1) * step, y(a)), Offset(i * step, y(b)), 4.dp.toPx(), StrokeCap.Round)
                }
            }
            line(voice, voiceColor, 0f)
            line(you, youColor, 0f)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (voice.isNotEmpty()) Legend("The voice", voiceColor)
            Legend("You", youColor)
        }
        Text(
            text = if (voice.isEmpty()) "The app's voice couldn't be recorded on this phone: this is your line alone."
            else "Follow the shape: where the voice goes up or down, yours should too.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun Legend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(width = 16.dp, height = 4.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}
