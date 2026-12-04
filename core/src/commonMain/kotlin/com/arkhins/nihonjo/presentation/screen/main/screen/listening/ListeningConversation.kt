package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.exam.ListeningAudio
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseJapaneseText

/** One line of a conversation as a bubble: who says it, what they say and what it means. */
data class ConversationLine(
    /** Its place in the recording, as [com.arkhins.nihonjo.core.speech.JapaneseSpeech.speakingLine] counts. */
    val index: Int,
    val character: ListeningCharacter,
    val japanese: String,
    val english: String?
)

/**
 * The script as a conversation, or null when it isn't one (a word, a sentence, a passage).
 * The script's lines match the speakers in [ListeningAudio.voices] one for one; spoken choices
 * come after them in the recording and aren't in the script.
 */
fun ListeningAudio.conversation(): List<ConversationLine>? {
    if (voices.isEmpty()) return null
    val japanese = script.split("\n")
    if (japanese.size > voices.size) return null
    val english = translation.orEmpty().split("\n").takeIf { it.size == japanese.size }
    return japanese.mapIndexedNotNull { index, line ->
        if (line.isBlank()) return@mapIndexedNotNull null
        ConversationLine(
            index = index,
            character = ListeningCharacter.of(voices[index]),
            japanese = line.withoutSpeakerLabel(),
            english = english?.getOrNull(index)?.withoutEnglishSpeakerLabel()?.takeIf { it.isNotBlank() }
        )
    }.takeIf { it.isNotEmpty() }
}

/**
 * A conversation as chat bubbles: the narrator grey on the left, the first speaker on the left
 * in violet, everyone else on the right in blue. [playingLine] lights up the line being said.
 */
@Composable
fun Conversation(
    lines: List<ConversationLine>,
    showFurigana: Boolean,
    playingLine: Int?,
    modifier: Modifier = Modifier,
    showTranslation: Boolean = true
) {
    val first = lines.firstOrNull { !it.character.isNarrator }?.character
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lines.forEach { line ->
            Bubble(
                line = line,
                right = !line.character.isNarrator && line.character != first,
                playing = line.index == playingLine,
                showFurigana = showFurigana,
                showTranslation = showTranslation
            )
        }
    }
}

@Composable
private fun Bubble(
    line: ConversationLine,
    right: Boolean,
    playing: Boolean,
    showFurigana: Boolean,
    showTranslation: Boolean
) {
    // Each speaker in their own colour, as their face is: Hana pink, Ren blue; the narrator grey.
    val speaker = line.character.takeUnless { it.isNarrator }
    val background = speaker?.wash ?: MaterialTheme.colorScheme.surfaceContainerHigh
    val nameColor = speaker?.accent ?: MaterialTheme.colorScheme.onSurfaceVariant
    // The corner by the face is the tail of the bubble.
    val shape = if (right) RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (right) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!right) {
            CharacterAvatar(line.character)
            Spacer(Modifier.width(10.dp))
        }
        Column(
            modifier = Modifier.weight(1f, fill = false).widthIn(max = 320.dp)
                .clip(shape)
                .background(background)
                .then(if (playing) Modifier.border(2.dp, speaker?.accent ?: StudyTint.Dialogue.color, shape) else Modifier)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = line.character.displayName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = nameColor
                )
                if (playing) {
                    Spacer(Modifier.width(6.dp))
                    Text("♪", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = nameColor)
                }
            }
            CourseJapaneseText(
                markup = line.japanese,
                showFurigana = showFurigana,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp)
            )
            if (showTranslation && line.english != null) {
                Text(
                    text = line.english,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (right) {
            Spacer(Modifier.width(10.dp))
            CharacterAvatar(line.character)
        }
    }
}

/** The level and how fast it is spoken, in violet: "N5 · slow". */
@Composable
fun SpeedChip(level: JlptLevel, modifier: Modifier = Modifier) {
    Text(
        text = levelSpeedLabel(level),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = StudyTint.Dialogue.color,
        modifier = modifier.clip(CircleShape)
            .background(StudyTint.Dialogue.soft)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

/** What each segment of the progress shows: still to come, the one on screen, or answered. */
enum class SegmentState { Ahead, Current, Right, Wrong }

/** Progress through a session as one short bar per question. */
@Composable
fun SegmentedProgress(
    segments: List<SegmentState>,
    modifier: Modifier = Modifier,
    right: Color,
    wrong: Color,
    current: Color = StudyTint.Dialogue.color
) {
    val ahead = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        segments.forEach { state ->
            Box(
                Modifier.weight(1f).height(6.dp).clip(CircleShape).background(
                    when (state) {
                        SegmentState.Ahead -> ahead
                        SegmentState.Current -> current
                        SegmentState.Right -> right
                        SegmentState.Wrong -> wrong
                    }
                )
            )
        }
    }
}
