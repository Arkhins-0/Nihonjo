package com.arkhins.nihonjo.presentation.screen.main.screen.backup

import com.arkhins.nihonjo.presentation.common.editorial.tintCard
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.editorial.PartCard
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.ui.graphics.Color
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.ColorBlock
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.GrammarReviewManager
import com.arkhins.nihonjo.core.course.ReadingProgressManager
import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.srs.VocabSrsManager
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialProgressBar
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStatCard
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.screen.main.screen.backup.BackupScreenContract.ScreenState
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** Everything you have learned so far, counted for the top of the page. */
private data class ProgressSummary(
    val kanjiStarted: Int,
    val kanjiKnown: Int,
    val wordsStarted: Int,
    val wordsKnown: Int,
    val grammarStarted: Int,
    val passagesRead: Int,
    val decks: Int,
    /** The course: its name, how much of it is started (0..1), days to the exam. */
    val course: Triple<String, Float, Int>?
)

/**
 * "Your progress": what you have learned, then saving it to a file or loading
 * one, so it can move to another device.
 */
@Composable
fun BackupScreenUI(
    state: State<ScreenState>,
    onUpButtonClick: () -> Unit,
    createBackup: () -> Unit,
    readBackup: () -> Unit,
    restoreFromBackup: () -> Unit
) {

    val strings = resolveString { backup }
    val summary = rememberProgressSummary()

    val currentState = state.value
    val buttonsEnabled = when (currentState) {
        ScreenState.Loading, ScreenState.UninterruptibleLoading -> false
        else -> true
    }

    EditorialPage(
        title = "Backup",
        glyph = "歩",
        eyebrow = "A copy of your progress, in a file",
        onBack = onUpButtonClick
    ) {

        // The hero: what you have learned so far, as big numbers.
        if (summary == null) {
            CircularProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 24.dp).wrapContentSize())
        } else {
            val soft = Color.White.copy(alpha = 0.82f)
            HeroBlock(
                color = accentBlockColor(),
                art = "歩",
                modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
            ) {
                BlockEyebrow("What you've learned")
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Figure(summary.kanjiStarted.toString(), "kanji", Modifier.weight(1f), Color.White, soft, 30.sp)
                    Figure(summary.wordsStarted.toString(), "words", Modifier.weight(1f), Color.White, soft, 30.sp)
                    Figure(summary.grammarStarted.toString(), "grammar", Modifier.weight(1f), Color.White, soft, 30.sp)
                    Figure(summary.passagesRead.toString(), "reading", Modifier.weight(1f), Color.White, soft, 30.sp)
                }
            }
        }

        EditorialSection("Copy to a file", "保存")

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp).height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ColorBlock(
                glyph = "出",
                title = "Export",
                detail = "Save everything to a .nihonjo file",
                color = StudyTint.Sentences.block,
                modifier = Modifier.weight(1f).fillMaxHeight().alpha(if (buttonsEnabled) 1f else 0.5f),
                onClick = { if (buttonsEnabled) createBackup() }
            )
            ColorBlock(
                glyph = "入",
                title = "Import",
                detail = "Load a .nihonjo file from another device",
                color = StudyTint.Words.block,
                modifier = Modifier.weight(1f).fillMaxHeight().alpha(if (buttonsEnabled) 1f else 0.5f),
                onClick = { if (buttonsEnabled) readBackup() }
            )
        }

        when (currentState) {
            ScreenState.Idle -> {}

            ScreenState.Loading -> {
                CircularProgressIndicator(
                    Modifier.fillMaxWidth().padding(vertical = 20.dp).wrapContentSize()
                )
            }

            is ScreenState.UninterruptibleLoading -> {
                MultiplatformDialog(onDismissRequest = {}, dismissible = false) {
                    CircularProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(300.dp).wrapContentSize()
                    )
                }
            }

            is ScreenState.Error -> {
                StatusLine(currentState.message ?: strings.unknownError, isError = true)
            }

            is ScreenState.RestoreConfirmation -> {
                EditorialSection("Load this file?", "確認")
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp)
                        .plainCard().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        strings.restoreVersionMessage(currentState.backupDbVersion, currentState.currentDbVersion),
                        strings.restoreTimeMessage(currentState.backupCreateTimestamp),
                        strings.restoreNote
                    ).forEach {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                EditorialStartButton(
                    title = strings.restoreApplyButton,
                    detail = "Replaces the progress on this device",
                    onClick = restoreFromBackup
                )
            }

            is ScreenState.ActionCompleted -> {
                StatusLine(strings.completeMessage, isError = false)
            }
        }

        if (summary != null) {
            EditorialSection("How well you know it", "学習")
            ListGroup {
                KnownLine("Kanji you know well", summary.kanjiKnown, summary.kanjiStarted)
                KnownLine("Words you know well", summary.wordsKnown, summary.wordsStarted)
                summary.course?.let { (name, fraction, daysLeft) ->
                    // The course, its level on the tile and how far it has come.
                    val level = Regex("N[1-5]").find(name)?.value ?: "N5"
                    ListRow(
                        glyph = level,
                        title = name,
                        detail = if (daysLeft == 1) "1 day to the exam" else "$daysLeft days to the exam",
                        color = levelTint(level).block,
                        value = "${(fraction * 100).roundToInt()}%"
                    )
                }
            }
            EditorialNote("${summary.decks} decks in your library.")
        }

    }

}

@Composable
private fun rememberProgressSummary(): ProgressSummary? {
    val letterSrs = koinInject<LetterSrsManager>()
    val vocabSrs = koinInject<VocabSrsManager>()
    val courseManager = koinInject<CourseManager>()
    val grammar = koinInject<GrammarReviewManager>()
    val reading = koinInject<ReadingProgressManager>()

    val summary by produceState<ProgressSummary?>(null) {
        val letterDecks = letterSrs.getDecks().decks
        val vocabDecks = vocabSrs.getDecks().decks
        // Started: seen in any kind of practice. Known: not due again today in any practice type.
        val kanjiStarted = letterDecks.flatMap { d -> d.progressMap.values.flatMap { it.done + it.due } }.toSet()
        val kanjiDue = letterDecks.flatMap { d -> d.progressMap.values.flatMap { it.due } }.toSet()
        val wordsStarted = vocabDecks.flatMap { d -> d.progressMap.values.flatMap { it.done + it.due } }.toSet()
        val wordsDue = vocabDecks.flatMap { d -> d.progressMap.values.flatMap { it.due } }.toSet()
        val dashboard = courseManager.dashboard()
        value = ProgressSummary(
            kanjiStarted = kanjiStarted.size,
            kanjiKnown = (kanjiStarted - kanjiDue).size,
            wordsStarted = wordsStarted.size,
            wordsKnown = (wordsStarted - wordsDue).size,
            grammarStarted = grammar.learnedIds().size,
            passagesRead = reading.scores().size,
            decks = letterDecks.size + vocabDecks.size,
            course = dashboard?.let { d ->
                val total = d.levels.sumOf { it.kanjiTotal + it.vocabTotal + it.grammarTotal }
                val started = d.levels.sumOf { it.kanjiStarted + it.vocabStarted + it.grammarLearned }
                Triple(
                    "JLPT ${d.target.label} course",
                    if (total == 0) 0f else started.toFloat() / total,
                    d.plan.daysLeft
                )
            }
        )
    }
    return summary
}

/** "Kanji you know well · 4 of 6" with a thin bar. */
@Composable
private fun KnownLine(label: String, known: Int, started: Int) {
    Column(
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$known of $started",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        EditorialProgressBar(if (started == 0) 0f else known.toFloat() / started)
    }
}

@Composable
private fun RowScope.BackupTile(
    onClick: () -> Unit,
    enabled: Boolean,
    icon: ImageVector,
    tint: StudyTint,
    title: String,
    detail: String
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier.weight(1f).fillMaxHeight()
            .tintCard(tint.color, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(tint.color),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, Modifier.size(24.dp), Color.White)
        }
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatusLine(text: String, isError: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.extraColorScheme.success,
        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp, vertical = 12.dp)
            .plainCard().padding(18.dp)
    )
}
