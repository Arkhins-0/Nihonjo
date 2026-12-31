package com.arkhins.nihonjo.presentation.screen.main.screen.course.common

import com.arkhins.nihonjo.presentation.common.ui.SayItButton
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.course.GrammarPoint
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.LessonPage
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes.GrammarScenePlayer
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes.SceneSentence
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes.SceneTile
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes.scenePieces

/** How long one part of a lesson page takes to come in. */
private const val PartMillis = 420

/**
 * A grammar point taught in pages, one idea at a time: a moment to say something in, the idea
 * with its scene, how it's made, examples taken apart, look-alikes and mistakes, a quick check
 * and what to keep. Each page's parts come in one after another; swipe or Next to move on, and
 * the last page's button ([doneLabel]) calls [onDone].
 */
@Composable
fun GrammarLessonPager(
    level: JlptLevel,
    point: GrammarPoint,
    showFurigana: Boolean,
    doneLabel: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    // A new point starts its lesson from the first page.
    // Readings as You › Look › Readings over kanji says (by default only over kanji not met yet).
    key(point.id) { ProvideKnownKanji { LessonPages(level, point, showFurigana, doneLabel, onDone, modifier) } }
}

@Composable
private fun LessonPages(
    level: JlptLevel,
    point: GrammarPoint,
    showFurigana: Boolean,
    doneLabel: String,
    onDone: () -> Unit,
    modifier: Modifier
) {
    val pages = point.lesson
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    val keys = remember(point) { grammarKeys(point.pattern) }
    val amber = StudyTint.Grammar
    // Each new page, swiped or by Next, is felt as a page turn.
    LaunchedEffect(pager, haptic) {
        snapshotFlow { pager.currentPage }.drop(1).collect { haptic(Haptic.Step) }
    }

    Column(modifier.fillMaxSize()) {
        // One segment per page, filled up to the one showing.
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            pages.indices.forEach { index ->
                val filled by animateFloatAsState(if (index <= pager.currentPage) 1f else 0f, tween(300))
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(amber.soft)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(filled).background(amber.color))
                }
            }
        }
        Row(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CourseLevelBadge(level, tinted = true)
            CourseJapaneseText(
                markup = point.pattern,
                showFurigana = false,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = amber.color
            )
        }

        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) { index ->
            LessonPageView(
                page = pages[index],
                point = point,
                keys = keys,
                showFurigana = showFurigana,
                active = pager.currentPage == index
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (pager.currentPage > 0) {
                CourseTonalButton(
                    text = "Back",
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                )
            }
            val last = pager.currentPage >= pages.lastIndex
            CoursePrimaryButton(
                text = if (last) doneLabel else "Next",
                onClick = {
                    // Next is felt as the page turns; only the last one ticks here.
                    if (last) { haptic(Haptic.Tick); onDone() }
                    else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                },
                modifier = Modifier.weight(if (pager.currentPage > 0) 2f else 1f),
                color = amber.light
            )
        }
    }
}

/** A part of a page coming in when the page's clock reaches [at]. */
private fun Modifier.enter(clock: Animatable<Float, AnimationVector1D>, at: Float): Modifier = graphicsLayer {
    val shown = FastOutSlowInEasing.transform((clock.value - at).coerceIn(0f, 1f))
    alpha = shown
    translationY = (1f - shown) * 16.dp.toPx()
}

@Composable
private fun LessonPageView(
    page: LessonPage,
    point: GrammarPoint,
    keys: List<String>,
    showFurigana: Boolean,
    active: Boolean
) {
    // The page's parts come in on the beats of its clock, from the start each time it's shown.
    val clock = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            clock.snapTo(0f)
            clock.animateTo(10f, tween(10 * PartMillis, easing = LinearEasing))
        }
    }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageLabel(kindLabel(page.kind), Modifier.padding(horizontal = 8.dp).enter(clock, 0f))
        page.title?.takeIf { it.isNotBlank() && page.kind != "check" }?.let {
            CourseJapaneseText(
                markup = it,
                showFurigana = showFurigana,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                fontFamily = null,
                modifier = Modifier.padding(horizontal = 8.dp).enter(clock, 0.3f)
            )
        }
        when (page.kind) {
            "idea" -> {
                PageText(page.text, showFurigana, Modifier.enter(clock, 0.8f))
                Box(Modifier.enter(clock, 1.6f)) { GrammarScenePlayer(point, showFurigana) }
            }
            "build" -> {
                PageText(page.text, showFurigana, Modifier.enter(clock, 0.8f))
                page.steps.forEachIndexed { index, step ->
                    val at = 1.6f + index * 1.1f
                    if (index > 0) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = StudyTint.Grammar.color,
                            modifier = Modifier.align(Alignment.CenterHorizontally).enter(clock, at - 0.3f)
                        )
                    }
                    BuildStep(step.ja, step.note, last = index == page.steps.lastIndex, showFurigana, Modifier.enter(clock, at))
                }
                // A word the steps bring in is taught here, not pages later.
                NewWordsRow(page.words, Modifier.padding(horizontal = 8.dp).enter(clock, 1.6f + page.steps.size * 1.1f))
            }
            "contrast" -> {
                PageText(page.text, showFurigana, Modifier.enter(clock, 0.8f))
                page.pairs.forEachIndexed { index, pair ->
                    SentenceCard(
                        ja = pair.ja,
                        en = pair.en,
                        keys = listOf(pair.label),
                        showFurigana = showFurigana,
                        clock = clock,
                        at = 1.6f + index * 1.8f,
                        label = pair.label
                    )
                    NewWordsRow(pair.words, Modifier.padding(horizontal = 8.dp).enter(clock, 2.6f + index * 1.8f))
                }
            }
            "mistake" -> {
                PageText(page.text, showFurigana, Modifier.enter(clock, 0.8f))
                page.wrong?.let { MarkedLine(it, right = false, showFurigana, Modifier.enter(clock, 1.6f)) }
                page.right?.let { MarkedLine(it, right = true, showFurigana, Modifier.enter(clock, 2.6f)) }
                page.en?.let { PageText(it, false, Modifier.enter(clock, 3.2f), quiet = true) }
                NewWordsRow(page.words, Modifier.padding(horizontal = 8.dp).enter(clock, 3.6f))
            }
            "check" -> CheckPage(page, showFurigana, clock)
            "recap" -> page.points.forEachIndexed { index, line ->
                RecapLine(line, showFurigana, Modifier.enter(clock, 0.6f + index * 0.8f))
            }
            else -> {
                // hook, example, usage: the words and a sentence that builds word by word.
                val sentenceFirst = page.kind == "example"
                if (!sentenceFirst) PageText(page.text, showFurigana, Modifier.enter(clock, 0.6f))
                page.ja?.let { ja ->
                    SentenceCard(ja, page.en, keys, showFurigana, clock, at = if (sentenceFirst) 0.6f else 1.4f)
                }
                if (sentenceFirst) PageText(page.text, showFurigana, Modifier.enter(clock, 3.4f))
                NewWordsRow(page.words, Modifier.padding(horizontal = 8.dp).enter(clock, 4f))
            }
        }
    }
}

private fun kindLabel(kind: String): String = when (kind) {
    "hook" -> "A moment"
    "idea" -> "The idea"
    "build" -> "How to make it"
    "example" -> "Example"
    "contrast" -> "Side by side"
    "mistake" -> "Watch out"
    "usage" -> "When to use it"
    "check" -> "Quick check"
    "recap" -> "To keep"
    else -> ""
}

@Composable
private fun PageLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        color = StudyTint.Grammar.color,
        modifier = modifier
    )
}

@Composable
private fun PageText(text: String?, showFurigana: Boolean, modifier: Modifier = Modifier, quiet: Boolean = false) {
    if (text.isNullOrBlank()) return
    CourseJapaneseText(
        markup = text,
        showFurigana = showFurigana,
        style = if (quiet) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp),
        color = if (quiet) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        fontFamily = null,
        modifier = modifier.padding(horizontal = 8.dp)
    )
}

/**
 * A sentence on its card building word by word from [at] on the page's clock, the grammar in
 * amber, its English after it and a play button for the voice. [label] tags a contrast side.
 */
@Composable
private fun SentenceCard(
    ja: String,
    en: String?,
    keys: List<String>,
    showFurigana: Boolean,
    clock: Animatable<Float, AnimationVector1D>,
    at: Float,
    label: String? = null
) {
    val known = LocalKnownKanji.current
    val met = LocalMetKanji.current
    val pieces = remember(ja, keys, known, met) { scenePieces(ja, keys, known, met) }
    val speech = koinInject<JapaneseSpeech>()
    val speakText = remember(ja) { speakTextOfMarkup(ja) }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier.fillMaxWidth().enter(clock, at)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.5.dp, StudyTint.Grammar.color.copy(alpha = 0.3f), shape)
            .clickable { speech.speak(speakText) }
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (label != null) SceneTile(label, StudyTint.Grammar, filled = true, fontSize = 15)
            Box(Modifier.weight(1f))
            // Say the example back: the phone checks it and draws its pitch beside the voice's.
            SayItButton(ja, StudyTint.Grammar)
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play",
                tint = StudyTint.Grammar.color,
                modifier = Modifier.size(22.dp)
            )
        }
        // Reading the clock here rebuilds only this card while its words come in.
        SceneSentence(pieces, showFurigana, ((clock.value - at - 0.3f) / 1.6f).coerceIn(0f, 1f), StudyTint.Grammar)
        if (!en.isNullOrBlank()) {
            Text(
                text = en,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { alpha = ((clock.value - at - 1.9f) / 0.6f).coerceIn(0f, 1f) }
            )
        }
    }
}

/** One form on the way to the grammar; the last is the finished form, in amber. */
@Composable
private fun BuildStep(ja: String, note: String, last: Boolean, showFurigana: Boolean, modifier: Modifier) {
    val amber = StudyTint.Grammar
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier.fillMaxWidth().clip(shape)
            .background(if (last) amber.soft else MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.5.dp, if (last) amber.color.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CourseJapaneseText(
            markup = ja,
            showFurigana = showFurigana,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = if (last) amber.color else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (note.isNotBlank()) {
            Text(
                text = note,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = amber.color,
                modifier = Modifier.background(amber.soft, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

/** A sentence marked wrong (red, with a cross) or right (green, with a tick). */
@Composable
private fun MarkedLine(ja: String, right: Boolean, showFurigana: Boolean, modifier: Modifier) {
    val color = if (right) StudyTint.Sentences.color else WrongRed
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier.fillMaxWidth().clip(shape)
            .background(color.copy(alpha = 0.1f))
            .border(1.5.dp, color.copy(alpha = 0.45f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (right) Icons.Rounded.Check else Icons.Rounded.Close,
            contentDescription = if (right) "Right" else "Wrong",
            tint = color,
            modifier = Modifier.size(24.dp)
        )
        CourseJapaneseText(
            markup = ja,
            showFurigana = showFurigana,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.weight(1f)
        )
    }
}

/** One question to try the idea out, not counted anywhere; the why shows once answered. */
@Composable
private fun CheckPage(page: LessonPage, showFurigana: Boolean, clock: Animatable<Float, AnimationVector1D>) {
    var picked by remember(page) { mutableStateOf<Int?>(null) }
    val haptic = rememberHaptic()
    PageText(page.question, showFurigana, Modifier.enter(clock, 0.4f))
    page.ja?.let { ja ->
        val answered = picked != null
        GrammarSentence(
            markup = ja,
            showFurigana = showFurigana,
            tint = StudyTint.Grammar,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            blankFill = if (answered) page.choices.getOrNull(page.answer) else null,
            blankColor = if (answered) StudyTint.Sentences.color else null,
            modifier = Modifier.padding(horizontal = 8.dp).enter(clock, 1f)
        )
    }
    // The sentence's words come before the choices: a new word shouldn't stand in the way of the grammar.
    NewWordsRow(page.words, Modifier.padding(horizontal = 8.dp).enter(clock, 1.3f))
    page.choices.forEachIndexed { index, choice ->
        CourseChoice(
            state = when {
                picked == null -> ChoiceState.Idle
                index == page.answer -> ChoiceState.Right
                picked == index -> ChoiceState.Wrong
                else -> ChoiceState.Dimmed
            },
            onClick = {
                if (picked == null) {
                    picked = index
                    if (index == page.answer) haptic(Haptic.Confirm)
                }
            },
            tint = StudyTint.Grammar,
            modifier = Modifier.enter(clock, 1.6f + index * 0.25f)
        ) {
            CourseJapaneseText(
                markup = choice,
                showFurigana = showFurigana,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
        }
    }
    if (picked != null) {
        AnswerWhy(
            choices = page.choices,
            answer = page.answer,
            picked = picked,
            reasons = page.reasons,
            why = page.why,
            wrongColor = WrongRed,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        page.en?.let { PageText(it, false, quiet = true) }
    }
}

@Composable
private fun RecapLine(text: String, showFurigana: Boolean, modifier: Modifier) {
    Row(
        modifier = modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(StudyTint.Grammar.soft)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.padding(top = 8.dp).size(8.dp)
                .background(StudyTint.Grammar.color, CircleShape)
        )
        CourseJapaneseText(
            markup = text,
            showFurigana = showFurigana,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            fontFamily = null,
            modifier = Modifier.weight(1f)
        )
    }
}
