package com.arkhins.nihonjo.presentation.screen.main.screen.course.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.course.KnownWords
import com.arkhins.nihonjo.core.course.SentenceWord
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily

/**
 * The words of a sentence the learner hasn't studied yet, each with its reading and meaning, so
 * a question never hangs on a word that wasn't taught. Nothing when all are known.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewWordsRow(
    words: List<SentenceWord>,
    modifier: Modifier = Modifier,
    tint: StudyTint = StudyTint.Words,
    /** The chips' background; the tint's soft colour when null. */
    chipColor: Color? = null
) {
    val knownWords = koinInject<KnownWords>()
    val new by produceState(emptyList<SentenceWord>(), words) { value = knownWords.newOf(words) }
    if (new.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = if (new.size == 1) "NEW WORD" else "NEW WORDS",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = tint.color
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            new.forEach { word ->
                Row(
                    modifier = Modifier.background(chipColor ?: tint.soft, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = word.w,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (word.r != word.w) {
                        Text(
                            text = word.r,
                            fontSize = 12.sp,
                            fontFamily = MaterialTheme.japaneseFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = word.en,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = tint.color
                    )
                }
            }
        }
    }
}

/**
 * Why an answer is right, and when the pick was wrong, why that one doesn't fit: a line in red
 * for the pick, then a line in green for the answer. Japanese quoted in them carries its readings
 * as the rest of the page does ([showFurigana]): they used to be dropped, leaving bare kanji.
 */
@Composable
fun AnswerWhy(
    choices: List<String>,
    answer: Int,
    picked: Int?,
    reasons: List<String>,
    why: String?,
    wrongColor: Color,
    modifier: Modifier = Modifier,
    showFurigana: Boolean = true
) {
    val right = (why ?: reasons.getOrNull(answer))?.takeIf { it.isNotBlank() }
    val wrong = picked?.takeIf { it != answer }?.let { reasons.getOrNull(it) }?.takeIf { it.isNotBlank() }
    if (right == null && wrong == null) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // A short choice is named (Why not どの); a long one, a sentence, isn't repeated.
        fun named(index: Int, fallback: String): String =
            plain(choices.getOrNull(index)).takeIf { it.isNotEmpty() && it.length <= 10 } ?: fallback
        if (wrong != null && picked != null) {
            WhyLine("Why not ${named(picked, "your answer")}", wrong, wrongColor, showFurigana)
        }
        if (right != null) {
            val label = if (choices.isEmpty()) "Why" else "Why ${named(answer, "this answer")}"
            WhyLine(label, right, StudyTint.Sentences.color, showFurigana)
        }
    }
}

@Composable
private fun WhyLine(label: String, text: String, color: Color, showFurigana: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = color
        )
        // English that quotes Japanese: the page's own font, with the readings over the kanji quoted.
        CourseJapaneseText(
            markup = text,
            showFurigana = showFurigana,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontFamily = null
        )
    }
}

private fun plain(text: String?): String = text?.let { stripFuriganaMarkup(it) }.orEmpty()
