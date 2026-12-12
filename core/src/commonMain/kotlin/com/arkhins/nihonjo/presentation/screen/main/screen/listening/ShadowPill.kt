package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** Time to say a line back: about its own length, never under 1.5 s or over 6 s. */
internal fun shadowPauseMillis(kanaLength: Int, levelRate: Float): Long =
    (kanaLength * 160L / levelRate.coerceAtLeast(0.5f)).toLong().coerceIn(1_500L, 6_000L)

/**
 * Shadowing: each line is said alone in its speaker's voice, then a pause as long as the line
 * for the learner to say it back. [onLine] gives the line being shadowed, so its bubble lights up.
 */
@Composable
fun ShadowPill(
    lines: List<ConversationLine>,
    voices: List<String>,
    levelRate: Float,
    onLine: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val speech = koinInject<JapaneseSpeech>()
    val availability by speech.availability.collectAsState()
    if (availability != SpeechAvailability.Ready || lines.isEmpty()) return

    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    val running = job?.isActive == true

    fun stop() {
        job?.cancel()
        job = null
        speech.stop()
        onLine(null)
    }

    DisposableEffect(lines) {
        onDispose { job?.cancel() }
    }

    Row(
        modifier = modifier.clip(CircleShape)
            .background(StudyTint.Dialogue.color.copy(alpha = 0.14f))
            .clickable {
                if (running) {
                    stop()
                } else {
                    job = scope.launch {
                        try {
                            for (line in lines) {
                                onLine(line.index)
                                val text = speakTextOfMarkup(line.japanese).copy(
                                    voices = listOfNotNull(voices.getOrNull(line.index)),
                                    levelRate = levelRate
                                )
                                speech.speakAndWait(text)
                                delay(shadowPauseMillis(text.reading.length, levelRate))
                            }
                        } finally {
                            onLine(null)
                            job = null
                        }
                    }
                }
            }
            .padding(start = 12.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (running) Icons.Default.Stop else Icons.Default.Mic,
            contentDescription = null,
            tint = StudyTint.Dialogue.color,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = if (running) "Stop" else "Shadow it: say each line after me",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
