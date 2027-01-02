package com.arkhins.nihonjo.presentation.screen.main.screen.course.lookalikes

import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.tintCard
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.layout.Arrangement
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.editorial.PartRow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.course.ConfusionNotebook
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.course.GrammarPoint
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.LookalikeDrill
import com.arkhins.nihonjo.core.course.LookalikeGroup
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.AnswerWhy
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.ChoiceState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseCard
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseChoice
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseJapaneseText
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePrimaryButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseTonalButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.GrammarSentence
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.NewWordsRow
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.WrongRed
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes.GrammarScenePlayer
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** Grammar look-alikes by level: the patterns learners and the exam mix up. */
@Composable
fun LookalikesScreen(mainNavigationState: MainNavigationState) {
    val content = koinInject<CourseContentRepository>()
    val groups by produceState<List<LookalikeGroup>?>(null) { value = content.lookalikes() }

    EditorialPage(
        title = "Look-alikes",
        glyph = "似",
        eyebrow = "Grammar that gets mixed up",
        onBack = { mainNavigationState.navigateBack() }
    ) {
        val list = groups ?: return@EditorialPage
        HeroBlock(
            color = StudyTint.Grammar.block,
            art = "似",
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
        ) {
            BlockEyebrow("Grammar that gets mixed up")
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Figure("${list.size}", "sets", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 38.sp)
                Figure("${list.sumOf { it.members.size }}", "patterns", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 38.sp)
                Figure("${list.sumOf { it.drill.size }}", "questions", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 38.sp)
            }
            Text(
                text = "Each set puts the patterns side by side with one rule each and their scenes, then asks which " +
                        "one fits, as the JLPT's grammar questions do.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.padding(top = 14.dp)
            )
        }
        JlptLevel.entries.forEach { level ->
            val ofLevel = list.filter { it.jlpt == level }
            if (ofLevel.isEmpty()) return@forEach
            EditorialSection(level.label, "似")
            ListGroup {
                ofLevel.forEach { group ->
                    ListRow(
                        // The title's first kanji, else its first kana: 何 for 何か or 何も, ば for ば, たら…
                        glyph = stripFuriganaMarkup(group.title).let { t ->
                            t.firstOrNull { it in '\u4E00'..'\u9FFF' } ?: t.firstOrNull { it in '\u3041'..'\u30FF' } ?: t.first()
                        }.toString(),
                        title = group.title,
                        detail = "${group.members.size} patterns · ${group.drill.size} questions",
                        color = levelTint(level.label).block,
                        onClick = { mainNavigationState.navigate(MainDestination.LookalikeGroup(group.id)) }
                    )
                }
            }
        }
    }
}

/** One look-alike set: each pattern with its rule, scene and example, then the which-one drill. */
@Composable
fun LookalikeGroupScreen(groupId: String, mainNavigationState: MainNavigationState) {
    val content = koinInject<CourseContentRepository>()
    val loaded by produceState<Pair<LookalikeGroup, List<GrammarPoint?>>?>(null, groupId) {
        val group = content.lookalikes().firstOrNull { it.id == groupId } ?: return@produceState
        value = group to group.members.map { content.findGrammar(it.point)?.second }
    }

    EditorialPage(
        title = loaded?.first?.title ?: "Look-alikes",
        glyph = "似",
        eyebrow = loaded?.first?.let { "${it.level} look-alikes" },
        onBack = { mainNavigationState.navigateBack() }
    ) {
        val (group, points) = loaded ?: return@EditorialPage
        HeroBlock(
            color = StudyTint.Grammar.block,
            art = "似",
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
        ) {
            BlockEyebrow("${group.jlpt.label} look-alikes")
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Figure("${group.members.size}", "patterns", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 38.sp)
                Figure("${group.drill.size}", "questions", color = Color.White, labelColor = Color.White.copy(alpha = 0.82f), size = 38.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier.padding(horizontal = EditorialMargin),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            group.members.forEachIndexed { index, member ->
                MemberCard(group, index, points.getOrNull(index), mainNavigationState)
            }
        }
        EditorialSection("Which one?", "どっち")
        LookalikeDrillCard(group, Modifier.padding(horizontal = EditorialMargin))
    }
}

@Composable
private fun MemberCard(group: LookalikeGroup, index: Int, point: GrammarPoint?, nav: MainNavigationState) {
    val member = group.members[index]
    val tint = memberTint(index)
    Column(
        modifier = Modifier.fillMaxWidth().plainCard(RoundedCornerShape(26.dp))
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(tint.block)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stripFuriganaMarkup(member.label),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        color = Color.White
                    )
                }
            }
            Text(member.rule, style = MaterialTheme.typography.bodyLarge)
            if (point != null) GrammarScenePlayer(point = point, showFurigana = true)
            group.pairs.filter { it.member == index }.forEach { pair ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        GrammarSentence(
                            markup = pair.ja,
                            showFurigana = true,
                            tint = tint,
                            highlights = listOf(stripFuriganaMarkup(member.label))
                        )
                        Text(
                            pair.en,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    PlayButton(remember(pair) { speakTextOfMarkup(pair.ja) }, tint = tint.color)
                }
                // White chips: the card is already in a soft colour.
                NewWordsRow(pair.words, chipColor = MaterialTheme.colorScheme.surface)
            }
            if (point != null) {
                CourseTonalButton(
                    text = "Open the lesson",
                    onClick = { nav.navigate(MainDestination.GrammarPointInfo(member.point)) }
                )
            }
        }
    }
}

/** Each pattern of a set in its own colour, so they stand apart at a glance. */
private fun memberTint(index: Int): StudyTint =
    listOf(StudyTint.Grammar, StudyTint.Words, StudyTint.Dialogue, StudyTint.Kanji)[index % 4]

/**
 * The which-one questions, one at a time, with why each choice is right or wrong. A wrong pick
 * goes into the confusion notebook under the pattern that belonged there.
 */
@Composable
private fun LookalikeDrillCard(group: LookalikeGroup, modifier: Modifier = Modifier) {
    val notebook = koinInject<ConfusionNotebook>()
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    var index by remember(group) { mutableIntStateOf(0) }
    var right by remember(group) { mutableIntStateOf(0) }
    var picked by remember(group, index) { mutableStateOf<Int?>(null) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val item: LookalikeDrill? = group.drill.getOrNull(index)
        if (item == null) {
            CourseCard {
                Text(
                    text = "$right of ${group.drill.size} right",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (right == group.drill.size) "Every one. These won't catch you out."
                    else "The ones you missed are in Mix-ups on the Practice page, with their reasons.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            CourseTonalButton(text = "Try them again", onClick = { index = 0; right = 0 })
            return@Column
        }

        Text(
            text = "QUESTION ${index + 1} OF ${group.drill.size}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = StudyTint.Grammar.color
        )
        val answered = picked != null
        Box(
            Modifier.fillMaxWidth().plainCard(RoundedCornerShape(26.dp))
                .padding(horizontal = 18.dp, vertical = 22.dp)
        ) {
            GrammarSentence(
                markup = item.ja,
                showFurigana = true,
                tint = StudyTint.Grammar,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                blankFill = if (answered) item.choices.getOrNull(item.answer) else null,
                blankColor = if (answered) StudyTint.Sentences.color else null
            )
        }
        item.choices.forEachIndexed { choiceIndex, choice ->
            CourseChoice(
                state = when {
                    picked == null -> ChoiceState.Idle
                    choiceIndex == item.answer -> ChoiceState.Right
                    picked == choiceIndex -> ChoiceState.Wrong
                    else -> ChoiceState.Dimmed
                },
                onClick = {
                    if (picked != null) return@CourseChoice
                    picked = choiceIndex
                    if (choiceIndex == item.answer) {
                        right++
                        haptic(Haptic.Confirm)
                    } else {
                        scope.launch {
                            notebook.record(
                                pointId = group.members.getOrNull(item.answer)?.point ?: return@launch,
                                level = group.jlpt,
                                picked = choice,
                                answer = item.choices[item.answer],
                                sentence = item.ja,
                                reason = item.reasons.getOrNull(choiceIndex),
                                why = item.why
                            )
                        }
                    }
                },
                tint = memberTint(choiceIndex),
                colourful = true
            ) {
                CourseJapaneseText(
                    markup = choice,
                    showFurigana = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (answered) {
            AnswerWhy(
                choices = item.choices,
                answer = item.answer,
                picked = picked,
                reasons = item.reasons,
                why = item.why,
                wrongColor = WrongRed
            )
            if (item.en.isNotBlank()) {
                Text(item.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            NewWordsRow(item.words)
            CoursePrimaryButton(
                text = if (index == group.drill.lastIndex) "See how it went" else "Next",
                onClick = { index++ },
                modifier = Modifier.fillMaxWidth(),
                color = StudyTint.Grammar.block
            )
        }
    }
    LaunchedEffect(group) { index = 0; right = 0 }
}
