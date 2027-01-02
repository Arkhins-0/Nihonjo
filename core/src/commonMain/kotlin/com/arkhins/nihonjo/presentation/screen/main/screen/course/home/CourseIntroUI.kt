package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.arkhins.nihonjo.core.course.PlacementCheck
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.course.CoursePace
import com.arkhins.nihonjo.core.course.CoursePlan
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseContentMaxWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.countOf
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.courseFormat
import com.arkhins.nihonjo.presentation.screen.main.screen.course.home.CourseScreenContract.ScreenState

private const val IntroPages = 6

/**
 * The first start: one question per screen, swiped up through (or moved on by answering).
 * The same choices as the plan page, which stays for changing them later.
 */
@Composable
fun CourseIntroUI(
    state: ScreenState.Setup,
    onTargetSelected: (JlptLevel) -> Unit,
    onStartLevelSelected: (JlptLevel) -> Unit,
    onExamDateSelected: (kotlinx.datetime.LocalDate) -> Unit,
    onOwnPaceSelected: (CoursePace) -> Unit,
    onKanjiWritingChanged: (Boolean) -> Unit,
    onKnowsKanaSelected: (Boolean) -> Unit,
    onSave: () -> Unit
) {
    val pager = rememberPagerState { IntroPages }
    val scope = rememberCoroutineScope()
    // Answering moves on by itself, a moment after the choice is seen.
    val next: () -> Unit = {
        scope.launch {
            delay(260)
            if (pager.currentPage < IntroPages - 1) pager.animateScrollToPage(pager.currentPage + 1)
        }
    }

    // Which kana answer was picked: "Some" and "Not yet" both start with kana, so it is kept here.
    var kanaPick by rememberSaveable { mutableStateOf(state.knowsKana?.let { if (it) 0 else 2 }) }

    var quickCheck by rememberSaveable(stateSaver = QuickCheckSaver) { mutableStateOf<QuickCheckState>(QuickCheckState.NotTaken) }

    // No swiping away while a quick check question is on screen.
    VerticalPager(
        state = pager,
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = quickCheck != QuickCheckState.Running
    ) { page ->
        when (page) {
            0 -> WelcomePage()

            1 -> QuestionPage(page, "Question 1 of 5", "Can you read hiragana and katakana?") {
                IntroChoice("あ", StudyTint.Sentences, "Yes, both", "Start with kanji and words", kanaPick == 0) {
                    kanaPick = 0; onKnowsKanaSelected(true); next()
                }
                IntroChoice("ア", StudyTint.Grammar, "Some of them", "Kana first, quickly: about a week", kanaPick == 1) {
                    kanaPick = 1; onKnowsKanaSelected(false); next()
                }
                IntroChoice("?", StudyTint.Kanji, "Not yet", "Learn kana first, each one taught", kanaPick == 2) {
                    kanaPick = 2; onKnowsKanaSelected(false); next()
                }
            }

            2 -> QuestionPage(page, "Question 2 of 5", "Which level are you aiming for?") {
                LevelGrid(state.target) {
                    // A new target makes an earlier check's start level meaningless.
                    if (it != state.target) quickCheck = QuickCheckState.NotTaken
                    onTargetSelected(it); next()
                }
            }

            3 -> QuickCheckPage(
                page = page,
                state = state,
                check = quickCheck,
                onCheck = { quickCheck = it },
                onStartLevelSelected = onStartLevelSelected,
                next = next
            )

            4 -> QuestionPage(page, "Question 4 of 5", "Do you have an exam date?") {
                state.examDates.take(3).forEach { date ->
                    IntroChoice(
                        "日", StudyTint.Words, date.courseFormat(), "The JLPT, ${state.target.label}",
                        state.pace == null && date == state.examDate
                    ) { onExamDateSelected(date); next() }
                }
                IntroChoice(
                    "歩", StudyTint.Skill, "My own pace", "No date: choose how much a day",
                    state.pace != null
                ) { onOwnPaceSelected(state.pace ?: CoursePace.Steady) }
                if (state.pace != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CoursePace.entries.forEach { pace ->
                            PaceChip(pace.label, pace == state.pace, Modifier.weight(1f)) { onOwnPaceSelected(pace); next() }
                        }
                    }
                }
            }

            else -> QuestionPage(page, "Question 5 of 5 · your plan", planTitle(state.target, state.plan), swipeHint = false) {
                Text(
                    text = planDetail(state),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IntroChoice(
                    "書", StudyTint.Kanji, "Learn kanji by writing", "Strokes first, then you write it",
                    state.kanjiWriting
                ) { onKanjiWritingChanged(!state.kanjiWriting) }
                Spacer(Modifier.weight(1f))
                EditorialStartButton(
                    title = if (state.isSaving) "Setting up decks" else "Start learning",
                    detail = when {
                        state.isSaving -> null
                        state.knowsKana == null -> "First answer the kana question"
                        state.knowsKana == false -> "Starts with kana"
                        else -> "Starts with ${state.startLevel.label}"
                    },
                    onClick = onSave,
                    enabled = !state.isSaving && state.knowsKana != null
                )
            }
        }
    }
}

@Composable
private fun QuickCheckPage(
    page: Int,
    state: ScreenState.Setup,
    check: QuickCheckState,
    onCheck: (QuickCheckState) -> Unit,
    onStartLevelSelected: (JlptLevel) -> Unit,
    next: () -> Unit
) {
    when {
        // Starting with kana: N5 comes after it, so there is nothing to check.
        state.knowsKana == false -> QuestionPage(page, "Question 3 of 5 · quick check", "Kana first, then N5.") {
            Text(
                text = "No check needed: the course teaches kana, then begins at N5.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        check == QuickCheckState.Running -> QuestionPage(page, "Quick check", "Do you know these?", swipeHint = false) {
            QuickCheck(state.target) { done ->
                onCheck(done)
                onStartLevelSelected(done.start)
            }
        }

        check is QuickCheckState.Done -> QuestionPage(
            page, "Question 3 of 5 · quick check",
            "You start at ${check.start.label}."
        ) {
            Text(
                text = "${check.right} of ${check.asked} right. " + if (check.start == JlptLevel.N5) {
                    "N5 is the place to begin."
                } else {
                    "The levels before ${check.start.label} are skipped and their kanji count as known."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IntroChoice("再", StudyTint.Neutral, "Take it again", "New questions", false) {
                onCheck(QuickCheckState.Running)
            }
            IntroChoice("五", StudyTint.Sentences, "Start from N5 anyway", "Go through every level", false) {
                onCheck(QuickCheckState.NotTaken); onStartLevelSelected(JlptLevel.N5); next()
            }
        }

        else -> QuestionPage(page, "Question 3 of 5 · quick check", "Skip what you already know?") {
            Text(
                text = "${PlacementCheck.PerLevel} quick questions a level, from N5 up to ${state.target.label}. " +
                        "It stops at the first level you don't know yet.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IntroChoice("試", StudyTint.Kanji, "Take the quick check", "About 2 minutes", false) {
                onCheck(QuickCheckState.Running)
            }
            IntroChoice("五", StudyTint.Sentences, "Start from N5", "I'm new to kanji", state.startLevel == JlptLevel.N5) {
                onStartLevelSelected(JlptLevel.N5); next()
            }
        }
    }
}

private fun planTitle(target: JlptLevel, plan: CoursePlan?): String {
    if (plan == null) return "Working out your plan"
    val months = (plan.studyDaysLeft + 15) / 30
    return when {
        months <= 1 -> "You reach ${target.label} in about ${countOf(plan.studyDaysLeft.coerceAtLeast(1), "day")}."
        else -> "You reach ${target.label} in about $months months."
    }
}

private fun planDetail(state: ScreenState.Setup): String {
    val plan = state.plan ?: return "Counting what there is to learn."
    val pace = state.pace?.let { "${it.label} pace, ${it.time}. " }
        ?: "Exam on ${state.examDate.courseFormat()}. "
    return pace + "About ${plan.kanjiPerDay} kanji and ${countOf(plan.vocabPerDay, "word")} a day to begin with. " +
            "You can change all of this any time in Study."
}

@Composable
private fun WelcomePage() {
    Box(
        modifier = Modifier.fillMaxSize().background(accentBlockColor())
    ) {
        // Kanji floating in the back.
        FloatingGlyph("語", 84, Alignment.TopEnd, 24, 90)
        FloatingGlyph("話", 56, Alignment.CenterEnd, 90, -40)
        FloatingGlyph("学", 66, Alignment.CenterEnd, 28, 90)
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Bottom
        ) {
            Text(
                text = "日本",
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 150.sp,
                lineHeight = 160.sp,
                color = Color.White
            )
            Text(
                text = "Pass the JLPT, one small lesson a day.",
                fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-1).sp,
                fontWeight = FontWeight.Bold, color = Color.White
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Kanji, words, sentences, grammar and real conversations, in one path from N5 to N1.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.85f)
            )
            Spacer(Modifier.height(48.dp))
            SwipeUp("Swipe up to begin", Color.White.copy(alpha = 0.85f))
        }
    }
}

@Composable
private fun BoxScope.FloatingGlyph(glyph: String, size: Int, alignment: Alignment, x: Int, y: Int) {
    Text(
        text = glyph,
        fontFamily = MaterialTheme.japaneseFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = size.sp,
        color = Color.White.copy(alpha = 0.14f),
        modifier = Modifier.align(alignment).padding(end = x.dp, top = if (y > 0) y.dp else 0.dp, bottom = if (y < 0) (-y).dp else 0.dp)
    )
}

@Composable
private fun QuestionPage(
    page: Int,
    eyebrow: String,
    title: String,
    swipeHint: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.fillMaxSize().widthIn(max = CourseContentMaxWidth)
                .padding(horizontal = EditorialMargin, vertical = 20.dp)
        ) {
            PageDots(page - 1, IntroPages - 1)
            Spacer(Modifier.height(28.dp))
            Text(
                text = eyebrow.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                fontSize = 30.sp, lineHeight = 35.sp, letterSpacing = (-0.8).sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
            if (swipeHint) SwipeUp("Swipe up for the next question", MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun PageDots(current: Int, count: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        repeat(count) { index ->
            Box(
                Modifier.padding(horizontal = 3.dp).height(7.dp).width(if (index == current) 22.dp else 7.dp)
                    .clip(CircleShape)
                    .background(if (index == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
            )
        }
    }
}

@Composable
private fun SwipeUp(text: String, color: Color) {
    val bounce by rememberInfiniteTransition().animateFloat(
        initialValue = 0f, targetValue = -6f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse)
    )
    Column(
        modifier = Modifier.fillMaxWidth().graphicsLayer { translationY = bounce * density },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("⌃", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = color)
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/** A big choice card: tinted kanji tile, title and line, and a round mark when chosen. */
@Composable
private fun IntroChoice(
    glyph: String,
    tint: StudyTint,
    title: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val haptic = rememberHaptic()
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) accentBlockColor() else plainCardColor())
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                .background(if (selected) Color.White.copy(alpha = 0.22f) else tint.block),
            contentAlignment = Alignment.Center
        ) {
            Text(glyph, fontFamily = MaterialTheme.japaneseFontFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text(
                title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
            )
            Text(
                detail, style = MaterialTheme.typography.bodyMedium,
                color = if (selected) Color.White.copy(alpha = 0.86f) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Box(Modifier.size(24.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, "Chosen", Modifier.size(16.dp), accentBlockColor())
            }
        }
    }
}

@Composable
private fun PaceChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Box(
        modifier = modifier.clip(CircleShape)
            .background(if (selected) accentBlockColor() else plainCardColor())
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontWeight = FontWeight.Bold, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
    }
}

private val LevelLines = mapOf(
    JlptLevel.N5 to "Basic · about 100 kanji",
    JlptLevel.N4 to "Daily life · about 300",
    JlptLevel.N3 to "In between · about 650",
    JlptLevel.N2 to "Work, news · about 1,000",
    JlptLevel.N1 to "Advanced · about 2,000 kanji"
)
private val LevelGlyphs = mapOf(
    JlptLevel.N5 to "五", JlptLevel.N4 to "四", JlptLevel.N3 to "三", JlptLevel.N2 to "二", JlptLevel.N1 to "一"
)

/** The levels as colour blocks, two a row, N1 across the bottom; the picked one carries a tick. */
@Composable
private fun LevelGrid(selected: JlptLevel, onSelect: (JlptLevel) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        JlptLevel.entries.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { level -> LevelTile(level, level == selected, Modifier.weight(1f)) { onSelect(level) } }
            }
        }
    }
}

@Composable
private fun LevelTile(level: JlptLevel, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Box(
        modifier = modifier.height(100.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(levelTint(level.label).block)
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(14.dp)
    ) {
        Text(
            text = LevelGlyphs.getValue(level),
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 64.sp,
            color = Color.White.copy(alpha = 0.18f),
            modifier = Modifier.align(Alignment.BottomEnd)
        )
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(level.label, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                // Picked: a white tick.
                if (selected) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, "Chosen", Modifier.size(16.dp), levelTint(level.label).block)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Text(LevelLines.getValue(level), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.92f))
        }
    }
}
