package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.rememberModalBottomSheetState
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.StudyTarget
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.StudyTargetItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.StudyTargetPracticeOptions
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.StudyTargetProgress
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.StudyTargetState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.SrsAnswerButton
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import kotlin.math.max
import kotlin.math.min
import kotlin.time.Duration.Companion.days


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorialDialog(
    onDismissRequest: () -> Unit
) {

    val strings = resolveString { tutorialDialog }

    // A pull-up sheet, like Arkhime's: one list to scroll through, drag down or tap outside to close.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    val close: () -> Unit = {
        coroutineScope.launch { sheetState.hide() }.invokeOnCompletion { onDismissRequest() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {

            EditorialHeader(
                title = "How studying works",
                glyph = "教",
                eyebrow = strings.title,
                topPadding = 0.dp
            )

            TutorialSection("How reviews are timed", "間") {
                TutorialPoints(strings.page1)
            }

            TutorialSection("Rate how well you remembered", "評") {
                TutorialPoints(strings.page2Top)
                Row(
                    modifier = Modifier.fillMaxWidth().wrapContentWidth()
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    SrsAnswerButton(
                        label = resolveString { commonPractice.hardButton },
                        interval = 1.days,
                        onClick = { },
                        color = MaterialTheme.extraColorScheme.due
                    )
                    SrsAnswerButton(
                        label = resolveString { commonPractice.goodButton },
                        interval = 3.days,
                        onClick = { },
                        color = MaterialTheme.extraColorScheme.success
                    )
                    SrsAnswerButton(
                        label = resolveString { commonPractice.easyButton },
                        interval = 12.days,
                        onClick = { },
                        color = MaterialTheme.extraColorScheme.new
                    )
                }
                TutorialPoints(strings.page2Bottom)
            }

            TutorialSection("Every day", "日") {
                TutorialPoints(strings.page3Top)
                StudyTargetItem(
                    studyTargetState = StudyTargetState(
                        studyTarget = StudyTarget.LetterWriting,
                        enabled = true,
                        progress = StudyTargetProgress.WithDecks(
                            options = StudyTargetPracticeOptions(
                                newCards = (0L..2L).map {
                                    LetterPracticeScreenConfiguration.Card(it.toString(), it)
                                },
                                dueCards = (0L..18L).map {
                                    LetterPracticeScreenConfiguration.Card(it.toString(), it)
                                },
                                combinedCards = (0L..20L).map {
                                    LetterPracticeScreenConfiguration.Card(it.toString(), it)
                                }
                            ),
                            totalProgress = 0.8f
                        )
                    ),
                    createDeck = {},
                    startPractice = {}
                )
                TutorialPoints(strings.page3Bottom)
            }

            TutorialSection("Decks", "札") {
                TutorialPoints(strings.page4Top)
                TutorialPoints(strings.page4Bottom)
            }

            TutorialSection("Keep going", "続") {
                TutorialPoints(strings.page5)
            }

            Spacer(Modifier.height(24.dp))

            EditorialStartButton(
                title = "Got it",
                detail = "Start studying",
                onClick = close
            )

        }
    }

}

/** One part of the tutorial: a section label, then its points and examples. */
@Composable
private fun TutorialSection(
    english: String,
    japanese: String,
    content: @Composable ColumnScope.() -> Unit
) {
    EditorialSection(english, japanese)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

/** The tutorial text is written as "• " lines; show each as its own point with a rose dot. */
@Composable
private fun TutorialPoints(text: String) {
    val points = text.lines().map { it.trim().removePrefix("•").trim() }.filter { it.isNotEmpty() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        points.forEach { point ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.padding(top = 9.dp).size(6.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                )
                Text(
                    text = point,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
