package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.ui

import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.PartRow
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.ProgressRing
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.LevelNode
import com.arkhins.nihonjo.presentation.common.editorial.LevelNodeState
import com.arkhins.nihonjo.presentation.common.editorial.LevelPath
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.SrsAnswerButton
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/**
 * How Nihonjo's course works, in one pull-up sheet to scroll through. Shown once on first
 * launch, and any time from the You tab. The text lives in TutorialDialogStrings:
 * page1 the course, page2Top new cards, page2Bottom the answer buttons, page3Top a study
 * day, page3Bottom more or less, page4Top grammar and reading, page4Bottom the Exam,
 * page5 keeping going.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorialDialog(
    onDismissRequest: () -> Unit
) {

    val strings = resolveString { tutorialDialog }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    val close: () -> Unit = {
        coroutineScope.launch { sheetState.hide() }.invokeOnCompletion { onDismissRequest() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary, width = 32.dp, height = 4.dp)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {

            EditorialHeader(
                title = "How Nihonjo works",
                glyph = "教",
                eyebrow = strings.title,
                topPadding = 0.dp
            )

            TutorialSection("The course", "道") {
                TutorialPoints(strings.page1)
            }

            TutorialSection("Learning something new", "新") {
                TutorialPoints(strings.page2Top)
            }

            TutorialSection("Say how well you remembered", "評") {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))) {
                    SrsAnswerButton(
                        label = resolveString { commonPractice.againButton },
                        interval = 10.minutes,
                        onClick = { },
                        color = MaterialTheme.colorScheme.error
                    )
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

            TutorialSection("A study day", "日") {
                TutorialPoints(strings.page3Top)
            }
            StudyTabSample()

            TutorialSection("More or less", "量") {
                TutorialPoints(strings.page3Bottom)
            }

            TutorialSection("Grammar and reading", "文") {
                TutorialPoints(strings.page4Top)
            }

            TutorialSection("Test yourself", "試") {
                TutorialPoints(strings.page4Bottom)
            }

            TutorialSection("Keep going", "続") {
                TutorialPoints(strings.page5)
            }

            // Every feature, a row each; a row opens to a small preview of the screen.
            EditorialSection("Everything in Nihonjo", "全")
            FeatureGuideRows(onOpen = null)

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
    // Each part on one plain card, so the page reads as a set of short topics.
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp)
            .plainCard(RoundedCornerShape(26.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

/**
 * What the Study tab looks like, built from its own parts: the level path with the current
 * level's progress, the Start button, and today's parts with their new cards and reviews.
 */
@Composable
private fun StudyTabSample() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Today in one solid block: what comes next, a ring for the day, and Start.
        HeroBlock(
            color = accentBlockColor(),
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    BlockEyebrow("Today")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Write kanji",
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        color = Color.White
                    )
                    Text(
                        text = "3 new · 4 parts left",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                ProgressRing(fraction = 2f / 6f, color = Color.White, track = Color.White.copy(alpha = 0.24f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("2/6", fontSize = 18.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("parts", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.82f))
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            HeroPill("Start")
        }
        // The goal: the level, the days left, and the path of levels.
        Column(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = EditorialMargin - 8.dp)
                .plainCard(RoundedCornerShape(28.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BlockEyebrow("Goal", MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("JLPT N4", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Figure("120", "days to the exam", color = levelTint("N4").color)
            }
            Spacer(Modifier.height(16.dp))
            LevelPath(
                listOf(
                    LevelNode("N5", LevelNodeState.Done, 1f),
                    LevelNode("N4", LevelNodeState.Current, 0.4f),
                    LevelNode("N3", LevelNodeState.Locked, 0f),
                    LevelNode("N2", LevelNodeState.Locked, 0f),
                    LevelNode("N1", LevelNodeState.Locked, 0f)
                ),
                margins = false
            )
        }
        // The parts in their colours, as one grouped list, as on the Study tab.
        ListGroup {
            ListRow(glyph = "書", title = "Write kanji", detail = "3 new", color = StudyTint.Kanji.block, onClick = { })
            ListRow(glyph = "字", title = "Kanji flashcards", detail = "19 cards · kanji you have written", color = StudyTint.Kanji.block, onClick = { })
            ListRow(glyph = "語", title = "Words", detail = "8 new · 25 to review", color = StudyTint.Words.block, onClick = { })
            ListRow(glyph = "文", title = "Grammar", detail = "Done for today", color = StudyTint.Grammar.block, state = TileState.Done)
        }
    }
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
