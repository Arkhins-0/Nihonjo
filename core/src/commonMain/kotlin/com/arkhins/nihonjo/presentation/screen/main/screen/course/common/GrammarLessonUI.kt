package com.arkhins.nihonjo.presentation.screen.main.screen.course.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.course.GrammarPoint
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import com.arkhins.nihonjo.presentation.common.PlayButton

/** Everything a grammar point teaches: meaning, how to form it, explanation, examples. */
@Composable
fun GrammarLessonContent(
    level: JlptLevel,
    point: GrammarPoint,
    showFurigana: Boolean,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {

        Column(Modifier.padding(horizontal = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CourseLevelBadge(level)
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            CourseJapaneseText(
                markup = point.pattern,
                showFurigana = showFurigana,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(point.meaning, style = MaterialTheme.typography.titleMedium)
        }

        CourseCard(Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = "Formation",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                point.formation.forEach {
                    CourseJapaneseText(it, showFurigana, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        Column(Modifier.padding(horizontal = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CourseJapaneseText(
                markup = point.explanation,
                showFurigana = showFurigana,
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = null
            )
            point.notes?.takeIf { it.isNotBlank() }?.let {
                CourseJapaneseText(
                    markup = it,
                    showFurigana = showFurigana,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = null
                )
            }
        }

        CourseCard(Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = "Examples",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                point.examples.forEach { example ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            CourseJapaneseText(example.ja, showFurigana)
                            Text(
                                text = example.en,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        PlayButton(remember(example) { speakTextOfMarkup(example.ja) })
                    }
                }
            }
        }

    }
}
