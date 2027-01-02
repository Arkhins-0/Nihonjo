package com.arkhins.nihonjo.presentation.screen.main.screen.course.confusion

import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.course.Confusion
import com.arkhins.nihonjo.core.course.ConfusionNotebook
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.block
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.AnswerWhy
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseCard
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePrimaryButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseTonalButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.WrongRed
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * The confusion notebook: the grammar choices picked where another belonged, the most repeated
 * first, each with why it doesn't fit and why the right one does, and a drill of those points.
 */
@Composable
fun ConfusionNotebookScreen(mainNavigationState: MainNavigationState) {
    val notebook = koinInject<ConfusionNotebook>()
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<Confusion>?>(null) }
    LaunchedEffect(Unit) { notebook.changesFlow.collect { entries = notebook.entries() } }

    EditorialPage(
        title = "Mix-ups",
        glyph = "迷",
        eyebrow = "Grammar you pick by mistake",
        onBack = { mainNavigationState.navigateBack() }
    ) {
        val list = entries ?: return@EditorialPage
        if (list.isEmpty()) {
            EditorialNote(
                "When you pick a wrong choice in a grammar question, here or in a test, the mix-up is kept " +
                        "here with the reasons, so the ones that keep coming back can be drilled."
            )
            return@EditorialPage
        }

        val drillIds = remember(list) { list.map { it.pointId }.distinct().take(DrillSize) }
        HeroBlock(
            color = StudyTint.Grammar.block,
            art = "迷",
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
        ) {
            BlockEyebrow("Your mix-ups")
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Figure("${list.size}", if (list.size == 1) "mix-up" else "mix-ups", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 38.sp)
                Figure("${drillIds.size}", if (drillIds.size == 1) "point to drill" else "points to drill", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 38.sp)
            }
            Text(
                text = if (list.size == 1) "A drill goes through its grammar with fresh questions."
                else "The most repeated first. A drill goes through the grammar of the top ${drillIds.size} with fresh questions.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.padding(top = 12.dp)
            )
            HeroPill(if (drillIds.size == 1) "Drill it" else "Drill these", Modifier.padding(top = 16.dp)) {
                mainNavigationState.navigate(MainDestination.GrammarStudy(pointIds = drillIds))
            }
        }

        EditorialSection("Most repeated", "混同")
        Column(
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            list.forEach { entry ->
                ConfusionCard(entry, onSorted = { scope.launch { notebook.remove(entry.key) } })
            }
        }
    }
}

@Composable
private fun ConfusionCard(entry: Confusion, onSorted: () -> Unit) {
    CourseCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${stripFuriganaMarkup(entry.picked)}  for  ${stripFuriganaMarkup(entry.answer)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    modifier = Modifier.weight(1f)
                )
                EditorialChip(
                    text = if (entry.count == 1) "once" else "${entry.count} times",
                    emphasis = entry.count > 1
                )
            }
            if (entry.sentence.isNotBlank()) {
                Text(
                    text = stripFuriganaMarkup(entry.sentence).replace("＿＿", "［${stripFuriganaMarkup(entry.answer)}］"),
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = MaterialTheme.japaneseFontFamily
                )
            }
            Text(
                text = JlptLevel.of(entry.levelNumber).label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AnswerWhy(
                choices = listOf(entry.answer, entry.picked),
                answer = 0,
                picked = 1,
                reasons = listOf(entry.why.orEmpty(), entry.reason.orEmpty()),
                why = entry.why,
                wrongColor = WrongRed
            )
            CourseTonalButton(text = "I've got this now", onClick = onSorted)
        }
    }
}

private const val DrillSize = 8
