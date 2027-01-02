package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.ui

import com.arkhins.nihonjo.presentation.common.editorial.tintCard
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.InvertedButton
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.PartRow
import com.arkhins.nihonjo.presentation.common.editorial.PartTile
import com.arkhins.nihonjo.presentation.common.editorial.block
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.ChoiceState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseChoice
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseJapaneseText
import com.arkhins.nihonjo.presentation.screen.main.screen.home.HomeScreenTab

/** Where a feature lives: a tab of the home screen, or a page of its own. */
sealed interface FeatureLink {
    data class Tab(val tab: HomeScreenTab, val name: String) : FeatureLink
    data class Screen(val destination: MainDestination) : FeatureLink
}

/** One thing Nihonjo does: its row, a few lines about it, where it lives, and a small preview. */
private class Feature(
    val glyph: String,
    val title: String,
    val line: String,
    val tint: StudyTint,
    val points: List<String>,
    val link: FeatureLink?,
    val preview: @Composable () -> Unit
)

/**
 * Everything in Nihonjo, a row each in its colour. A row opens in place to a small preview of
 * the real screen, built from its own parts, with what it does; [onOpen] (when given) adds a
 * button that goes there.
 */
@Composable
fun FeatureGuideRows(onOpen: ((FeatureLink) -> Unit)?, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf<String?>(null) }
    // One grouped list: each feature a row in its colour, the open one unfolding under its row.
    ListGroup(modifier = modifier) {
        Features.forEach { feature ->
            val expanded = open == feature.title
            ListRow(
                glyph = feature.glyph,
                title = feature.title,
                detail = feature.line,
                color = feature.tint.block,
                onClick = { open = if (expanded) null else feature.title },
                trailing = {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.outline
                    )
                }
            )
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                FeatureDetail(feature, onOpen)
            }
        }
    }
}

@Composable
private fun FeatureDetail(feature: Feature, onOpen: ((FeatureLink) -> Unit)?) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // The preview: a small copy of the screen, on the page's own colour.
        Column(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.background)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) { feature.preview() }
        feature.points.forEach { point ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.padding(top = 8.dp).size(6.dp).background(feature.tint.color, CircleShape)
                )
                Text(point, style = MaterialTheme.typography.bodyMedium)
            }
        }
        val link = feature.link
        if (onOpen != null && link != null) {
            InvertedButton(onClick = { onOpen(link) }, modifier = Modifier.fillMaxWidth()) {
                Text(if (link is FeatureLink.Tab) "Go to ${link.name}" else "Open it")
            }
        } else if (link is FeatureLink.Tab) {
            Text(
                "On the ${link.name} tab.",
                style = MaterialTheme.typography.labelLarge,
                color = feature.tint.color,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Everything in Nihonjo on its own sheet, from the You tab: each row can take you there. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureGuideSheet(onOpen: (FeatureLink) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary, width = 32.dp, height = 4.dp)
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            EditorialHeader(
                title = "Everything in Nihonjo",
                glyph = "全",
                eyebrow = "Tap a row to see it",
                topPadding = 0.dp
            )
            FeatureGuideRows(onOpen = onOpen)
        }
    }
}

// region Preview parts

/** A label in a feature's colour, white on the solid colour. */
@Composable
private fun GuideChip(text: String, tint: StudyTint, solid: Boolean = true) {
    Text(
        text = text,
        fontFamily = MaterialTheme.japaneseFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        color = if (solid) Color.White else tint.color,
        modifier = Modifier.clip(RoundedCornerShape(10.dp))
            .background(if (solid) tint.block else tint.soft)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun Small(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = color)
}

@Composable
private fun Choice(text: String, state: ChoiceState, tint: StudyTint) {
    CourseChoice(state = state, onClick = {}, tint = tint) {
        CourseJapaneseText(markup = text, showFurigana = false, modifier = Modifier.weight(1f))
    }
}

/** A row of bars, the last in colour: a week's or a part's progress. */
@Composable
private fun Bars(values: List<Float>, tint: StudyTint, gold: Int? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().height(48.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        values.forEachIndexed { i, v ->
            val color = when (i) {
                values.lastIndex -> tint.color
                gold -> StudyTint.Grammar.color
                else -> tint.color.copy(alpha = 0.25f)
            }
            Box(Modifier.weight(1f).height((48 * v.coerceIn(0.06f, 1f)).dp).clip(RoundedCornerShape(4.dp)).background(color))
        }
    }
}

// endregion

@OptIn(ExperimentalLayoutApi::class)
private val Features: List<Feature> = listOf(
    Feature(
        glyph = "学", title = "A study day", line = "Today's kanji, words, grammar, reading and dialogue",
        tint = StudyTint.Kanji,
        points = listOf(
            "Each day the course sets new cards and reviews from the level you're on.",
            "Start goes through the parts in order; each tile opens one part on its own.",
            "A tick means a part is done for today; a lock opens once enough kanji are learned."
        ),
        link = FeatureLink.Tab(HomeScreenTab.Study, "Study"),
        preview = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PartTile("書", "Kanji", "3 new", StudyTint.Kanji, Modifier.weight(1f))
                PartTile("語", "Words", "Done", StudyTint.Words, Modifier.weight(1f), state = TileState.Done)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PartTile("文", "Grammar", "4 new", StudyTint.Grammar, Modifier.weight(1f))
                PartTile("読", "Reading", "Opens later", StudyTint.Sentences, Modifier.weight(1f), state = TileState.Locked)
            }
        }
    ),
    Feature(
        glyph = "字", title = "Kanji", line = "What it means, its readings, its parts, then writing it",
        tint = StudyTint.Kanji,
        points = listOf(
            "A new kanji shows its meaning, readings, the parts it's made of and a word that uses it.",
            "Then you trace it and write it stroke by stroke; it comes back on a flashcard later."
        ),
        link = FeatureLink.Tab(HomeScreenTab.Study, "Study"),
        preview = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)).background(StudyTint.Kanji.block),
                    contentAlignment = Alignment.Center
                ) {
                    Text("四", fontFamily = MaterialTheme.japaneseFontFamily, fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("four", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Small("シ · よん · よっ.つ")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GuideChip("囗 3", StudyTint.Kanji, solid = false)
                        GuideChip("儿 2", StudyTint.Kanji, solid = false)
                    }
                }
            }
        }
    ),
    Feature(
        glyph = "語", title = "Words", line = "New words with sound and examples, then spaced reviews",
        tint = StudyTint.Words,
        points = listOf(
            "Each word comes with its reading, meaning, the phone's voice and an example sentence.",
            "After a review, say how well you remembered: the next one is set from that."
        ),
        link = FeatureLink.Tab(HomeScreenTab.Study, "Study"),
        preview = {
            Small("ごぜんちゅう", StudyTint.Words.color)
            Text("午前中", fontFamily = MaterialTheme.japaneseFontFamily, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Small("during the morning")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "Again" to MaterialTheme.colorScheme.error, "Hard" to StudyTint.Grammar.color,
                    "Good" to StudyTint.Sentences.color, "Easy" to StudyTint.Words.color
                ).forEach { (label, color) ->
                    Text(
                        label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(color).padding(vertical = 8.dp)
                    )
                }
            }
        }
    ),
    Feature(
        glyph = "文", title = "Grammar with scenes", line = "Each pattern taught in pages, with a picture of what it does",
        tint = StudyTint.Grammar,
        points = listOf(
            "A grammar point is taught a page at a time: what it means, how it's built, examples.",
            "A small scene shows the pattern working, with the example's own words and its sound.",
            "A check at the end asks you to use it, with why each answer is right or wrong."
        ),
        link = FeatureLink.Tab(HomeScreenTab.Study, "Study"),
        preview = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GuideChip("私", StudyTint.Grammar, solid = false)
                GuideChip("は", StudyTint.Grammar)
                GuideChip("猫", StudyTint.Grammar, solid = false)
                GuideChip("が", StudyTint.Grammar)
                GuideChip("大好きです", StudyTint.Grammar)
            }
            Small("Cats are what I love.", StudyTint.Grammar.color)
            CourseJapaneseText("私[わたし]は猫[ねこ]が大好[だいす]きです。", showFurigana = true)
        }
    ),
    Feature(
        glyph = "似", title = "Grammar look-alikes", line = "Patterns that get mixed up, side by side",
        tint = StudyTint.Dialogue,
        points = listOf(
            "Sets like は or が, ために or ように: one rule each, their scenes and an example.",
            "Then a drill asks which one fits, as the JLPT's grammar questions do."
        ),
        link = FeatureLink.Screen(MainDestination.Lookalikes),
        preview = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GuideChip("を", StudyTint.Grammar)
                GuideChip("が", StudyTint.Words)
            }
            CourseJapaneseText("兄[あに]は料理[りょうり]＿＿上手[じょうず]です。", showFurigana = true)
            Choice("を", ChoiceState.Wrong, StudyTint.Grammar)
            Choice("が", ChoiceState.Right, StudyTint.Words)
        }
    ),
    Feature(
        glyph = "迷", title = "Mix-ups", line = "The grammar you pick by mistake, kept with reasons",
        tint = StudyTint.Dialogue,
        points = listOf(
            "A wrong pick in a grammar question, here or in a test, is kept with why it doesn't fit.",
            "The ones that keep coming back rise to the top and can be drilled."
        ),
        link = FeatureLink.Screen(MainDestination.ConfusionNotebook),
        preview = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("を  for  が", fontFamily = MaterialTheme.japaneseFontFamily, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                GuideChip("3 times", StudyTint.Dialogue, solid = false)
            }
            Small("Why not を", MaterialTheme.colorScheme.error)
            Small("を marks the object of an action; 上手です is not an action.")
            Small("Why が", StudyTint.Sentences.color)
            Small("The thing you're good at takes が.")
        }
    ),
    Feature(
        glyph = "読", title = "Reading", line = "Passages at your level, fewest new words first",
        tint = StudyTint.Sentences,
        points = listOf(
            "Short and long passages, notices and emails, as on the JLPT, read aloud if you like.",
            "The list puts the ones with the fewest new words on top; each question explains every choice."
        ),
        link = FeatureLink.Tab(HomeScreenTab.Library, "Library"),
        preview = {
            CourseJapaneseText(
                "きのうの日曜日[にちようび]", showFurigana = true,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Small("Short passage · 4 new words", StudyTint.Sentences.color)
            CourseJapaneseText("午前中[ごぜんちゅう]は、へやのそうじをしました。", showFurigana = true)
        }
    ),
    Feature(
        glyph = "聴", title = "Listening", line = "The JLPT's listening questions, spoken by the phone",
        tint = StudyTint.Dialogue,
        points = listOf(
            "Tasks, key points, quick replies and conversations, with the level's speed.",
            "Picks a skill to train, then explains each choice after you answer."
        ),
        link = FeatureLink.Screen(MainDestination.Listening),
        preview = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(StudyTint.Dialogue.block), contentAlignment = Alignment.Center) {
                    Text("▶", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Small("What will the man do first?")
            }
            Choice("きっぷを買う", ChoiceState.Idle, StudyTint.Dialogue)
            Choice("電話をかける", ChoiceState.Idle, StudyTint.Dialogue)
        }
    ),
    Feature(
        glyph = "貼", title = "Read anything", line = "Paste Japanese: furigana and the meaning of any word",
        tint = StudyTint.Sentences,
        points = listOf(
            "Paste text from anywhere; it gets furigana over kanji you haven't met yet.",
            "Tap a word for its meaning and reading."
        ),
        link = FeatureLink.Screen(MainDestination.Reader),
        preview = {
            CourseJapaneseText("駅[えき]の近[ちか]くに新[あたら]しい店[みせ]ができた。", showFurigana = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GuideChip("店", StudyTint.Sentences)
                Small("みせ · shop, store")
            }
        }
    ),
    Feature(
        glyph = "試", title = "Mock exam", line = "A shorter JLPT-style test with a score and pass or fail",
        tint = StudyTint.Kanji,
        points = listOf(
            "Vocabulary, grammar, reading and listening, timed, at any level.",
            "After it: the score in each part, every answer explained, and the mistakes sent to review."
        ),
        link = FeatureLink.Screen(MainDestination.Exam),
        preview = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Small("VOCABULARY · QUESTION 4 OF 36", StudyTint.Kanji.color)
                Spacer(Modifier.weight(1f))
                GuideChip("24:10", StudyTint.Kanji, solid = false)
            }
            CourseJapaneseText("How is 「先週」 read?", showFurigana = false, fontFamily = null)
            Choice("せんしゅう", ChoiceState.Selected, StudyTint.Kanji)
            Choice("せんしゅ", ChoiceState.Idle, StudyTint.Kanji)
        }
    ),
    Feature(
        glyph = "本", title = "Exam day", line = "The whole paper with the real timings and breaks",
        tint = StudyTint.Kanji,
        points = listOf(
            "The real test's parts, each on its own clock, with a break between them.",
            "A finished part closes for good, Listening goes one way, and answers go on a mark sheet."
        ),
        link = FeatureLink.Screen(MainDestination.Exam),
        preview = {
            listOf("Part 1: Vocabulary · 30 min", "Break · 10 min", "Part 2: Grammar and Reading · 70 min", "Part 3: Listening · 40 min")
                .forEachIndexed { i, line -> Small(line, if (i == 1) MaterialTheme.colorScheme.onSurfaceVariant else StudyTint.Kanji.color) }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("12", fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
                (1..4).forEach { n ->
                    Box(
                        Modifier.size(26.dp).clip(CircleShape)
                            .background(if (n == 3) MaterialTheme.colorScheme.onSurface else Color.Transparent)
                            .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$n", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            color = if (n == 3) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    ),
    Feature(
        glyph = "合", title = "Pass predictor", line = "Where each level stands on the JLPT's 180 points",
        tint = StudyTint.Grammar,
        points = listOf(
            "From your last mock exams at a level, the newest counting most.",
            "Each scored part against its minimum, the total against the pass mark, and how close you are."
        ),
        link = FeatureLink.Screen(MainDestination.Exam),
        preview = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GuideChip("N5", levelTint("N5"))
                Spacer(Modifier.width(10.dp))
                Text("112 / 180", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                GuideChip("Likely", StudyTint.Sentences, solid = false)
            }
            Small("Language 74 / 120 · Listening 38 / 60 · pass mark 80")
        }
    ),
    Feature(
        glyph = "歩", title = "Progress and your weeks", line = "The streak, each level, and your best week",
        tint = StudyTint.Skill,
        points = listOf(
            "How far each level has come in kanji, words, grammar and reading.",
            "This week's reviews against your best week, with a personal best when you beat it."
        ),
        link = FeatureLink.Tab(HomeScreenTab.Progress, "Progress"),
        preview = {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("312", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = StudyTint.Skill.color)
                Small("reviews this week")
                Spacer(Modifier.weight(1f))
                GuideChip("Personal best", StudyTint.Skill, solid = false)
            }
            Bars(listOf(0.2f, 0.4f, 0.35f, 0.6f, 0.5f, 0.8f, 0.7f, 1f), StudyTint.Skill, gold = 5)
        }
    ),
    Feature(
        glyph = "印", title = "Stamps", line = "Collected for streaks, kanji, words and levels",
        tint = StudyTint.Skill,
        points = listOf("Earned along the way: a first day, 100 kanji, a 30-day streak, a level learned."),
        link = FeatureLink.Tab(HomeScreenTab.Progress, "Progress"),
        preview = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("初" to StudyTint.Dialogue, "字" to StudyTint.Kanji, "語" to StudyTint.Words, "法" to StudyTint.Grammar)
                    .forEach { (glyph, tint) ->
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).background(tint.soft).border(2.dp, tint.color, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(glyph, fontFamily = MaterialTheme.japaneseFontFamily, fontWeight = FontWeight.Bold, color = tint.color, fontSize = 20.sp)
                        }
                    }
            }
        }
    ),
    Feature(
        glyph = "辞", title = "Dictionary", line = "Search in English, romaji or Japanese",
        tint = StudyTint.Words,
        points = listOf(
            "Every word with its readings, meanings, kanji and example sentences to hear.",
            "Search by a kanji's parts, browse the JLPT word lists, and save words to a deck."
        ),
        link = FeatureLink.Tab(HomeScreenTab.Library, "Library"),
        preview = {
            Text(
                "yon", style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(levelTint("N5").soft).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Small("よん", levelTint("N5").color)
                    Text("四", fontFamily = MaterialTheme.japaneseFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Small("four, 4")
                }
                GuideChip("N5", levelTint("N5"))
            }
        }
    ),
    Feature(
        glyph = "帳", title = "Your own decks", line = "Make decks of your own kanji and words",
        tint = StudyTint.Neutral,
        points = listOf(
            "Add words from the dictionary or anywhere in the app; they're reviewed like the course's.",
            "Their daily limits are your own and don't change the course's pace."
        ),
        link = FeatureLink.Tab(HomeScreenTab.Library, "Library"),
        preview = {
            PartRow("帳", "Kitchen words", "24 words · 6 to review", StudyTint.Words)
            PartRow("字", "Kanji from signs", "12 kanji · done", StudyTint.Kanji, state = TileState.Done)
        }
    )
)
