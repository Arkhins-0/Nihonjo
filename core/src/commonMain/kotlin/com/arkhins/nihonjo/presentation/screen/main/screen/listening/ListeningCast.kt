package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily

/**
 * The people of the listening conversations, one for each voice of a listening item:
 * a name, a kanji for a face and a colour. The phone says the women's lines (F, F2) in a
 * female voice and the men's (M, M2) in a male one, where it has both.
 */
enum class ListeningCharacter(
    val voice: String,
    val displayName: String,
    val initial: String,
    private val top: Color,
    private val bottom: Color
) {
    Hana("F", "Hana", "花", Color(0xFFFF7EB0), Color(0xFFE8306F)),
    Ren("M", "Ren", "蓮", Color(0xFF5DB8FF), Color(0xFF1A6FE0)),
    Yui("F2", "Yui", "結", Color(0xFFFFB45C), Color(0xFFF07A12)),
    Sota("M2", "Sota", "蒼", Color(0xFF4FD8C8), Color(0xFF0E9C8F)),
    Narrator("N", "Narrator", "語", Color(0xFF8E8E9E), Color(0xFF55556A));

    val gradient: Brush get() = Brush.linearGradient(listOf(top, bottom))

    /** The character's own colour, for their name and the edge of a bubble being played. */
    val accent: Color get() = bottom

    /** A soft wash of [accent], for the background of what they say. */
    val wash: Color get() = bottom.copy(alpha = 0.13f)

    val isNarrator: Boolean get() = this == Narrator

    companion object {
        /** The character for a voice code; anything unknown is the narrator. */
        fun of(voice: String?): ListeningCharacter = entries.firstOrNull { it.voice == voice } ?: Narrator
    }
}

/** A character's face: a gradient circle with their kanji. [ring] draws a white edge, for use on colour. */
@Composable
fun CharacterAvatar(character: ListeningCharacter, size: Dp = 38.dp, ring: Boolean = false) {
    Box(
        modifier = Modifier.size(size).clip(CircleShape)
            .background(character.gradient)
            .then(if (ring) Modifier.border(2.5.dp, Color.White.copy(alpha = 0.9f), CircleShape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = character.initial,
            color = Color.White,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp
        )
    }
}

/** How fast a level's listening is spoken, as the real test does it. */
fun levelSpeedLabel(level: JlptLevel): String = "${level.label} · " + when (level) {
    JlptLevel.N5 -> "slow"
    JlptLevel.N4 -> "a little slow"
    JlptLevel.N3 -> "near natural"
    JlptLevel.N2, JlptLevel.N1 -> "natural"
}

/** The speaker marks the script and translation lines start with (男：, Woman: ), taken off for a bubble. */
private val JapaneseLabel = Regex("^[男女]2?：")
private val EnglishLabel = Regex("^(Man|Woman)( 2)?: ")

fun String.withoutSpeakerLabel(): String = replace(JapaneseLabel, "")
fun String.withoutEnglishSpeakerLabel(): String = replace(EnglishLabel, "")
