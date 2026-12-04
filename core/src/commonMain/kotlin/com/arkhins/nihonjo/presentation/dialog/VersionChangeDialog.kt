package com.arkhins.nihonjo.presentation.dialog

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.Dimens

@Composable
fun VersionChangeDialog(
    onDismissRequest: () -> Unit
) {

    MultiplatformDialog(onDismissRequest) {
        Column(
            modifier = Modifier
                .padding(
                    start = Dimens.ContentPadding,
                    top = Dimens.ContentPadding,
                    end = Dimens.ContentPadding,
                    bottom = Dimens.ContentPadding / 2
                )
                .heightIn(max = 500.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMid)
        ) {

            Text(
                resolveString { about.versionChangesTitle },
                style = MaterialTheme.typography.titleLarge
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                version("1.0.0.2", LocalDate(2026, 12, 4)) {
                    append(
                        """
                        A new look
                        - A short start: a few questions, one a screen, and a quick check that finds your level
                        - Colours for each part of the day, vibration on taps (turn it off in You)
                        - Swipe a card with its answer showing: left for Again, right for Good

                        Study
                        - Each day is a unit: new kanji first, then the words they open, a few sentences and a conversation
                        - New grammar comes when you can read its examples
                        - How well you remember each kanji and word, and "I know this already" on its page
                        - Trouble spots: practise the kanji and words you keep missing
                        - Study more shows what it adds
                        - Reviews come before new cards, with a catch-up day when they pile up, and the minutes a day on your pace
                        - Reading opens once you know nearly all of a passage's kanji
                        - Guess a new word from its kanji before it's shown, with a different example sentence each day
                        - One rest day a week keeps your streak, and listening, tests and reading count as study

                        Listening
                        - Your phone's Japanese voices: a woman's voice for the women and a man's for the men
                        - Read aloud lights up each paragraph of a passage as it is read
                        - Shadow it: say each line of a conversation after the speaker
                        - Listening drills: which word, meanings, numbers and times, long or short sounds, casual speech, dictation
                        - JLPT-style listening for every level, with worked examples and results by skill

                        Exam
                        - A listening part in mock exams, ★ ordering questions and the real pass rule
                        """.trimIndent()
                    )
                }
                version("1.0.0.1", LocalDate(2026, 12, 3)) {
                    append(
                        """
                        Course
                        - New kanji and kana are learned by writing them, then reviewed on flashcards (you can turn writing off at setup)
                        - Start from a later level, or study without an exam date at your own pace
                        - Readings over kanji you haven't learned yet, in every passage and grammar quiz
                        - The course no longer overwrites your Daily limits

                        Progress
                        - A new Progress page with your streak and a review forecast
                        - A new day starts at 4 AM

                        Exam
                        - See how many questions are answered, unanswered and flagged while you take a test
                        - Results show your answer and the right one for every question
                        - Save a test and continue it later
                        - When time runs out, you choose whether the result is saved
                        """.trimIndent()
                    )
                }
                version("1.0.0.0", LocalDate(2026, 12, 2)) {
                    append(
                        """
                        - First release of Nihonjo
                        """.trimIndent()
                    )
                }
            }

            TextButton(
                onClick = onDismissRequest,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(resolveString { about.versionChangesButton })
            }

        }
    }

}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.version(
    versionNumber: String,
    releaseDate: LocalDate,
    changes: AnnotatedString.Builder.() -> Unit
) {
    stickyHeader {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(
                    vertical = Dimens.SpacingMid
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val titleStyle = MaterialTheme.typography.labelLarge
            Text(
                text = "Version: $versionNumber",
                modifier = Modifier.weight(1f),
                style = titleStyle
            )
            Text(
                text = releaseDate.toString(),
                style = titleStyle
            )
        }
    }
    item {
        Text(
            text = AnnotatedString.Builder().apply(changes).toAnnotatedString(),
            modifier = Modifier.padding(vertical = Dimens.SpacingSmall),
            style = MaterialTheme.typography.bodySmall
        )
    }
}