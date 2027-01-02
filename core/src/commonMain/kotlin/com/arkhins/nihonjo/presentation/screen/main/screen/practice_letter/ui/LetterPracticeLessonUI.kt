package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.ui

import com.arkhins.nihonjo.presentation.common.editorial.solid
import androidx.compose.foundation.pager.PagerDefaults
import com.arkhins.nihonjo.core.app_data.data.kanjiParts
import com.arkhins.nihonjo.core.kanji.KanjiPicture
import com.arkhins.nihonjo.core.kanji.KanjiPictures
import com.arkhins.nihonjo.core.kanji.AncientKanjiForms
import com.arkhins.nihonjo.core.kanji.BookPicture
import com.arkhins.nihonjo.core.kanji.KanjiBookPictures
import androidx.compose.runtime.produceState
import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.app_data.data.VocabReading
import com.arkhins.nihonjo.core.japanese.KanaReading
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.speakTextOfReadings
import com.arkhins.nihonjo.presentation.common.PaginateableState
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import androidx.compose.ui.graphics.Color
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.speakText
import com.arkhins.nihonjo.presentation.common.textDp
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.kanji.AnimatedKanji
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.FlashcardLessonButtonRow
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.LessonPrompt
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.LessonStepBar
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_common.TintedPlayButton
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeExampleWord
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeReviewState

/** How many example words the last step lists. */
private const val LessonWordsShown = 12

/**
 * A new kanji or kana, taught in steps the learner swipes up through. A kanji: meet it with what it
 * is made of and its readings under its card (said aloud as the page comes up), then the words it
 * opens. A kana: meet it, how it sounds, then words with it.
 *
 * A swipe first scrolls the page it is on and stops at that page's end; the next swipe turns the page.
 * At the end of the last page the button goes on, and so does pulling up: a circle fills with the
 * pull, a vibration says it will go on when let go, and pulling back lets it off again.
 * Kanji are in the kanji red, kana in the skills teal.
 */
@Composable
fun LetterPracticeLessonUI(
    data: LetterPracticeItemData,
    kanaAutoPlay: MutableState<Boolean>,
    examples: PaginateableState<LetterPracticeExampleWord>,
    speakKana: (KanaReading) -> Unit,
    onWordClick: (JapaneseWord) -> Unit,
    addWordToDeck: (JapaneseWord) -> Unit,
    onLessonDoneClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** The last step's button: "Got it", or "Now write it" where writing the character comes next. */
    doneLabel: String = "Got it"
) {
    // A new card starts again at its first step.
    key(data) {

        val isKana = data is LetterPracticeItemData.KanaData
        // The lesson follows the accent the user chose, for kana and kanji alike.
        val tint = StudyTint.Accent
        // A kanji is two pages: the kanji with its readings under it, then the words it opens. A kana
        // keeps its own page for how it sounds.
        val steps = if (isKana) listOf("Meet it", "How it sounds", "Words with it")
        else listOf("Meet it and its readings", "Words it opens")
        val hints = if (isKana) listOf("its sound", "words with it")
        else listOf("the words it opens")
        val readingsPage = if (isKana) 1 else 0

        val pager = rememberPagerState { steps.size }
        val scope = rememberCoroutineScope()
        val haptic by rememberUpdatedState(rememberHaptic())

        // Pulling up past the end of the last page goes on, as the button under it does.
        val pullLine = with(LocalDensity.current) { PullToGoOn.toPx() }
        val pull = remember(pullLine) { LessonPull(pullLine) }
        var goneOn by remember { mutableStateOf(false) }
        val goOn = {
            if (!goneOn) {
                goneOn = true
                haptic(Haptic.Confirm)
                onLessonDoneClick()
            }
        }

        // Each new step is felt as a page turn.
        LaunchedEffect(pager) {
            snapshotFlow { pager.currentPage }.drop(1).collect { haptic(Haptic.Step) }
        }

        // A kanji's readings are said aloud the first time their page comes up (the first page), when
        // practice plays words aloud. A kana is already said by the practice itself as it's shown.
        val speech = koinInject<JapaneseSpeech>()
        var readingsSaid by remember(data) { mutableStateOf(false) }
        LaunchedEffect(pager.settledPage, data) {
            if (pager.settledPage != readingsPage || readingsSaid) return@LaunchedEffect
            if (data is LetterPracticeItemData.KanjiData) {
                readingsSaid = true
                speech.autoPlay(speakTextOfReadings(data.on, data.kun))
            }
        }

        Column(modifier.fillMaxSize()) {

            LessonStepBar(
                steps = steps.size,
                current = pager.currentPage,
                tint = tint,
                modifier = Modifier.padding(horizontal = EditorialMargin).padding(top = 4.dp)
            )

            LessonPrompt(
                what = if (isKana) "kana" else "kanji",
                tint = tint,
                detail = "${pager.currentPage + 1} of ${steps.size} · ${steps[pager.currentPage]}",
                modifier = Modifier.padding(horizontal = EditorialMargin).padding(top = 14.dp)
            )

            VerticalPager(
                state = pager,
                // A short swipe turns the page; the default needed a pull past halfway.
                flingBehavior = PagerDefaults.flingBehavior(state = pager, snapPositionalThreshold = 0.2f),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                // Only the last page can be pulled on from.
                val pagePull = pull.takeIf { page == steps.lastIndex }
                Box(Modifier.fillMaxSize()) {
                if (page == 0 && data is LetterPracticeItemData.KanjiData) {
                    // The kanji's card stays in place; what it is made of and its readings scroll under it.
                    // A swipe on the card scrolls what is under it too, so it also stops at the page's end.
                    val scroll = rememberScrollState()
                    Column(Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .lessonPageHold(scroll, pagePull, goOn)
                                .scrollable(scroll, Orientation.Vertical, reverseDirection = true)
                                .padding(horizontal = EditorialMargin).padding(top = 12.dp, bottom = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MeetCard(data, tint, compact = true)
                        }
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth()
                                .lessonPageScroll(pagePull, goOn, scroll)
                                .padding(horizontal = EditorialMargin, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // What it is made of comes first, then how it is read, then how it is written.
                            MadeOf(data)
                            KanjiReadStep(data, examples.list, tint, showCharacter = false)
                            MeetDetails(data, withParts = false)
                        }
                    }
                } else Column(
                    modifier = Modifier.fillMaxSize()
                        .lessonPageScroll(pagePull, goOn)
                        .padding(horizontal = EditorialMargin, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when {
                        page == 0 -> {
                            MeetCard(data, tint)
                            MeetDetails(data)
                        }
                        page == 1 && data is LetterPracticeItemData.KanaData -> KanaSoundStep(
                            data = data,
                            tint = tint,
                            autoPlay = kanaAutoPlay,
                            toggleAutoPlay = { kanaAutoPlay.value = !kanaAutoPlay.value },
                            speakKana = speakKana
                        )

                        else -> WordsStep(examples, tint, onWordClick, addWordToDeck)
                    }
                }
                if (pagePull != null) PullToGoOnMark(
                    pull = pagePull,
                    action = if (doneLabel.startsWith("Now ")) doneLabel.removePrefix("Now ") else "go on",
                    tint = tint,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
                }
            }

            if (pager.currentPage < steps.lastIndex) {
                // Tapping the hint goes on too, for those who don't swipe.
                Text(
                    text = "↑  Swipe up for ${hints[pager.currentPage]}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = tint.color,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                        .clickable { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }
                        .padding(vertical = 22.dp)
                )
            } else {
                FlashcardLessonButtonRow(onGotItClick = onLessonDoneClick, color = tint.solid, text = doneLabel)
            }
        }
    }
}

/** How far the last page is pulled up before letting go goes on. */
private val PullToGoOn = 76.dp

/** The finger moves twice as far as the pull, as in a pull to refresh. */
private const val PullDrag = 0.5f

/** How far the last page of a lesson is pulled up past its end, against the [line] that goes on. */
private class LessonPull(val line: Float) {
    var distance by mutableFloatStateOf(0f)
    val fraction: Float get() = (distance / line).coerceIn(0f, 1f)
    val armed: Boolean get() = distance >= line
}

/**
 * A lesson page's own scroll, inside the pager.
 *
 * A swipe that began with the page not yet at its end stops at that end: what is left of it is not
 * passed on to the pager, so it takes a second swipe to turn the page (the same going back up).
 *
 * With [pull] (the last page), a swipe that began at the end pulls the page on instead: the pull
 * grows with the finger, a vibration marks the line where letting go calls [onPulled], pulling back
 * under the line is felt too and lets it off.
 */
@Composable
private fun Modifier.lessonPageScroll(
    pull: LessonPull?,
    onPulled: () -> Unit,
    scroll: ScrollState = rememberScrollState()
): Modifier = lessonPageHold(scroll, pull, onPulled).verticalScroll(scroll)

/** The rules of [lessonPageScroll], for whatever scrolls [scroll] under it. */
@Composable
private fun Modifier.lessonPageHold(scroll: ScrollState, pull: LessonPull?, onPulled: () -> Unit): Modifier {
    val scope = rememberCoroutineScope()
    val haptic by rememberUpdatedState(rememberHaptic())
    val pulled by rememberUpdatedState(onPulled)
    // Whether the page stood at its start and at its end when the finger came down.
    val atEdge = remember { booleanArrayOf(true, true) }
    val connection = remember(scroll, pull) {
        object : NestedScrollConnection {

            private fun pullTo(distance: Float) {
                pull ?: return
                val was = pull.armed
                pull.distance = distance.coerceIn(0f, pull.line * 1.4f)
                if (pull.armed != was) haptic(if (pull.armed) Haptic.Step else Haptic.Tick)
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Pulling back down lets the pull off before the page scrolls.
                if (pull == null || pull.distance <= 0f || available.y <= 0f) return Offset.Zero
                val back = minOf(available.y * PullDrag, pull.distance)
                pullTo(pull.distance - back)
                return Offset(0f, back / PullDrag)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = when {
                available.y < 0f && !atEdge[1] -> Offset(0f, available.y)
                available.y > 0f && !atEdge[0] -> Offset(0f, available.y)
                available.y < 0f && pull != null && source == NestedScrollSource.UserInput -> {
                    pullTo(pull.distance - available.y * PullDrag)
                    Offset(0f, available.y)
                }

                else -> Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pull == null || pull.distance <= 0f) return Velocity.Zero
                val go = pull.armed
                scope.launch { animate(pull.distance, 0f) { value, _ -> pull.distance = value } }
                if (go) pulled()
                return available
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = when {
                available.y < 0f && !atEdge[1] -> available
                available.y > 0f && !atEdge[0] -> available
                else -> Velocity.Zero
            }
        }
    }
    return this
        .pointerInput(scroll) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                atEdge[0] = !scroll.canScrollBackward
                atEdge[1] = !scroll.canScrollForward
            }
        }
        .nestedScroll(connection)
}

/**
 * The mark of a pull at the foot of the last page: a circle that fills with the pull, then turns
 * solid with an arrow once letting go will go on.
 */
@Composable
private fun PullToGoOnMark(pull: LessonPull, action: String, tint: StudyTint, modifier: Modifier = Modifier) {
    if (pull.distance <= 0f) return
    val armed = pull.armed
    val color = tint.color
    Column(
        modifier = modifier.padding(bottom = 10.dp)
            .graphicsLayer {
                alpha = (pull.fraction * 2.5f).coerceAtMost(1f)
                translationY = (1f - pull.fraction) * 20.dp.toPx()
            }
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier.size(52.dp).clip(CircleShape)
                .background(if (armed) tint.solid else MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            if (armed) Icon(Icons.Rounded.KeyboardArrowUp, null, Modifier.size(32.dp), Color.White)
            else Canvas(Modifier.size(30.dp)) {
                val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                drawArc(color.copy(alpha = 0.2f), 0f, 360f, useCenter = false, style = stroke)
                drawArc(color, -90f, 360f * pull.fraction, useCenter = false, style = stroke)
            }
        }
        Text(
            text = if (armed) "Let go to $action" else "Pull up to $action",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (armed) color else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The strokes of a kanji or kana, for its picture and its stroke order. */
private fun LetterPracticeItemData.lessonStrokes(): List<Path> = when (this) {
    is LetterPracticeItemData.WritingData -> strokes
    is LetterPracticeItemData.ReadingData -> strokes
    else -> emptyList()
}

/**
 * The top of the first page: the character big on its soft panel (a kanji with its book picture
 * beside it and the book's words under them, or the app's drawn picture) and its meaning. [compact]
 * keeps the meaning to two lines, for the card that stays in place over the readings.
 */
@Composable
private fun ColumnScope.MeetCard(data: LetterPracticeItemData, tint: StudyTint, compact: Boolean = false) {

    val strokes = data.lessonStrokes()
    val parts = remember(data) {
        (data as? LetterPracticeItemData.KanjiData)?.radicals?.kanjiParts(data.character).orEmpty()
    }
    val picture by produceState<KanjiPicture?>(null, data.character) {
        value = KanjiPictures.picture(data.character)
    }
    // The alpha's own picture pack; empty in every other build.
    val bookPictures by produceState(emptyList<BookPicture>(), data.character) {
        value = KanjiBookPictures.of(data.character)
    }
    // One picture: the book's (Look and Learn, else Pict-O-Graphix) beside the kanji with the book's
    // description under them, otherwise the app's own drawn picture with its hint.
    // A kanji with neither has its oldest written form, which for many is still a drawing of the thing.
    val ancient by produceState<BookPicture?>(null, data.character) {
        value = if (KanjiPictures.picture(data.character)?.scene.isNullOrEmpty()) AncientKanjiForms.of(data.character) else null
    }
    val ownPicture = bookPictures.firstOrNull()
    val bookPicture = ownPicture ?: ancient

    if (data is LetterPracticeItemData.KanjiData && strokes.isNotEmpty() && bookPicture != null) {
        SideBySidePictureCard(data.character, bookPicture, strokes, parts, tint)
    } else if (data is LetterPracticeItemData.KanjiData && strokes.isNotEmpty()) {
        KanjiPictureCard(
            strokes = strokes, parts = parts, picture = picture, tint = tint,
            // Over the readings the drawn picture is kept smaller, so the readings have room.
            modifier = if (compact) Modifier.widthIn(max = 220.dp) else Modifier
        )
    } else HeroBlock(color = tint.solid) {
        // The thing being learned: the one solid block of the page, the character in white.
        Text(
            text = data.character,
            fontSize = 136.textDp,
            lineHeight = 156.textDp,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (data is LetterPracticeItemData.KanjiData) {
        // The book's hint is on its picture card; the drawn picture's goes under it.
        if (ownPicture == null) picture?.hint?.takeIf { it.isNotBlank() }?.let { KanjiPictureHint(it, parts) }

        val meanings = remember(data) { data.meanings.withoutDictionaryNotes() }
        if (meanings.isNotEmpty()) {
            Text(
                text = meanings.joinToString(", "),
                fontSize = if (compact) 22.sp else 26.sp,
                lineHeight = if (compact) 27.sp else 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (compact) 2 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** The parts a kanji is made of, as small cards, each in its colour in the picture. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.MadeOf(data: LetterPracticeItemData) {
    val parts = remember(data) {
        (data as? LetterPracticeItemData.KanjiData)?.radicals?.kanjiParts(data.character).orEmpty()
    }
    val partNames by produceState(emptyMap<String, String>()) { value = KanjiPictures.partNames() }
    if (parts.isNotEmpty()) {
        val colors = partColors()
        SmallLabel("Made of")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            parts.forEachIndexed { index, part ->
                Column(
                    modifier = Modifier.plainCard(RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = part.radical,
                        fontSize = 24.sp,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = colors[index % colors.size]
                    )
                    val strokesText = if (part.strokes == 1) "1 stroke" else "${part.strokes} strokes"
                    Text(
                        text = partNames[part.radical]?.let { "$it · $strokesText" } ?: strokesText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * The rest of the first page: the parts a kanji is made of (unless [withParts] is off, where they
 * are shown above its readings), or a kana's kind, then variants and the stroke order.
 */
@Composable
private fun ColumnScope.MeetDetails(data: LetterPracticeItemData, withParts: Boolean = true) {

    val strokes = data.lessonStrokes()

    when (data) {
        is LetterPracticeItemData.KanjiData -> {
            if (withParts) MadeOf(data)
            data.variants?.let { KanjiVariantsRow(variants = it) }
        }

        is LetterPracticeItemData.KanaData -> {
            LetterPracticeKanaInfo(kanaSystem = data.kanaSystem, reading = data.reading)
        }
    }

    // How it is written: plays once, and again on a tap.
    if (strokes.isNotEmpty()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier.size(112.dp)
                    .plainCard(RoundedCornerShape(26.dp))
            ) {
                AnimatedKanji(
                    strokes = strokes,
                    modifier = Modifier.fillMaxSize(),
                    autoPlay = true
                )
            }
            Text(
                text = "Stroke order · tap to replay",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * A kanji's readings: each on its own card, with a play button and words that use it. Under the
 * kanji's card on the first page, so [showCharacter] is off there.
 */
@Composable
private fun ColumnScope.KanjiReadStep(
    data: LetterPracticeItemData.KanjiData,
    examples: List<LetterPracticeExampleWord>,
    tint: StudyTint,
    showCharacter: Boolean = true
) {
    if (showCharacter) {
        Text(
            text = data.character,
            fontSize = 84.textDp,
            lineHeight = 100.textDp,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            color = tint.color
        )
    } else SmallLabel("How it's read")

    // The reading of the most basic words first: 日 is ニチ in 毎日 before ジツ in 同日.
    val on = remember(data, examples) { data.on.sortedBy { firstUse(data.character, it, examples) } }
    val kun = remember(data, examples) { data.kun.sortedBy { firstUse(data.character, it, examples) } }
    // Every reading on one plain card, each row with its small label, the reading big and a play button.
    Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp)
            .plainCard(RoundedCornerShape(26.dp)).padding(vertical = 6.dp)
    ) {
        if (on.isEmpty()) NoReadingCard("On reading")
        on.forEach { reading ->
            ReadingCard("On reading", reading, wordsWithReading(data.character, reading, examples), tint)
        }
        if (kun.isEmpty()) NoReadingCard("Kun reading")
        kun.forEach { reading ->
            ReadingCard("Kun reading", reading, wordsWithReading(data.character, reading, examples), tint)
        }
    }
}

@Composable
private fun ReadingCard(label: String, reading: String, words: String?, tint: StudyTint) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SmallLabel(label, tint.color)
            // Okurigana (after the dot) is shown quieter than the reading itself.
            Text(
                text = buildAnnotatedString {
                    val clean = reading.replace("-", "").replace("－", "")
                    val dot = clean.indexOfFirst { it == '.' || it == '．' }
                    if (dot < 0) append(clean) else {
                        append(clean.substring(0, dot))
                        withStyle(SpanStyle(color = muted)) { append(clean.substring(dot + 1)) }
                    }
                },
                fontSize = 24.sp,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (words != null) {
                Text(
                    text = words,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        TintedPlayButton(
            text = remember(reading) { speakTextOfReadings(listOf(reading), emptyList()) },
            color = tint.solid
        )
    }
}

/** A faint card where a kanji has no reading of one kind. */
@Composable
private fun NoReadingCard(label: String) {
    Column(
        modifier = Modifier.fillMaxWidth().alpha(0.6f)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        SmallLabel(label)
        Text("—", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Text(
            text = "This kanji has none",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Step 2 for a kana: how it sounds, with the voice button. */
@Composable
private fun ColumnScope.KanaSoundStep(
    data: LetterPracticeItemData.KanaData,
    tint: StudyTint,
    autoPlay: State<Boolean>,
    toggleAutoPlay: () -> Unit,
    speakKana: (KanaReading) -> Unit
) {
    Text(
        text = data.character,
        fontSize = 84.textDp,
        lineHeight = 100.textDp,
        fontFamily = MaterialTheme.japaneseFontFamily,
        fontWeight = FontWeight.Bold,
        color = tint.color
    )
    Text(
        text = data.reading.nihonShiki,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
    )
    data.reading.alternative?.takeIf { it.isNotEmpty() }?.let {
        Text(
            text = "Also written " + it.joinToString(", "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    KanaVoiceMenu(
        autoPlayEnabled = autoPlay,
        clickable = true,
        onAutoPlayToggleClick = toggleAutoPlay,
        onSpeakClick = { speakKana(data.reading) }
    )
}

/** The last page: the words it opens, with readings and meanings; a tap opens the word. */
@Composable
private fun ColumnScope.WordsStep(
    examples: PaginateableState<LetterPracticeExampleWord>,
    tint: StudyTint,
    onWordClick: (JapaneseWord) -> Unit,
    addWordToDeck: (JapaneseWord) -> Unit
) {
    val words = examples.list.take(LessonWordsShown)
    if (words.isEmpty()) {
        Text(
            text = if (examples.canLoadMore) "Finding words…" else "No words with it yet.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 24.dp)
        )
        return
    }
    val haptic = rememberHaptic()
    // The words on one plain card, a row each: the word, its reading and meaning, play and add.
    Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)
            .plainCard(RoundedCornerShape(26.dp)).padding(vertical = 6.dp)
    ) {
        words.forEach { example ->
            val word = example.word
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable { haptic(Haptic.Tick); onWordClick(word) }
                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = word.reading.kanjiReading ?: word.reading.kanaReading,
                        fontSize = 20.sp,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = listOfNotNull(
                            word.reading.kanaReading.takeIf { word.reading.kanjiReading != null },
                            example.romaji,
                            word.combinedGlossary().takeIf { it.isNotBlank() }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TintedPlayButton(text = remember(word) { word.speakText() }, color = StudyTint.Words.block, size = 36.dp)
                IconButton(onClick = { addWordToDeck(word) }) {
                    Icon(Icons.Rounded.Add, "Add to a deck", tint = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

@Composable
private fun SmallLabel(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        color = color
    )
}

/** Up to two loaded example words that use [reading] of [character]: "駅 えき · 駅員 えきいん". */
/** The example words (in their order) that seem to use [reading] of [character]. */
private fun examplesWithReading(
    character: String,
    reading: String,
    examples: List<LetterPracticeExampleWord>
): Sequence<IndexedValue<VocabReading>> {
    // The reading as it sounds in a word: kana only, katakana as hiragana, before the okurigana dot.
    val core = reading.substringBefore('.').substringBefore('．')
        .filter { it != '-' && it != '－' }
        .map { if (it in 'ァ'..'ヶ') it - 0x60 else it }
        .joinToString("")
    if (core.isBlank()) return emptySequence()
    return examples.asSequence()
        .map { it.word.reading }
        .withIndex()
        .filter { (_, it) -> it.kanjiReading?.contains(character) == true && it.kanaReading.contains(core) }
}

/** Where the first example word with [reading] comes; readings no example uses go last. */
private fun firstUse(character: String, reading: String, examples: List<LetterPracticeExampleWord>): Int =
    examplesWithReading(character, reading, examples).firstOrNull()?.index ?: Int.MAX_VALUE

private fun wordsWithReading(
    character: String,
    reading: String,
    examples: List<LetterPracticeExampleWord>
): String? {
    return examplesWithReading(character, reading, examples)
        .map { it.value }
        .take(2)
        .map { "${it.kanjiReading} ${it.kanaReading}" }
        .toList()
        .takeIf { it.isNotEmpty() }
        ?.joinToString(" · ")
}

/** A kanji's meanings without dictionary notes such as "one radical (no.1)": those aren't meanings to learn. */
internal fun List<String>.withoutDictionaryNotes(): List<String> = filterNot { "radical (no" in it }
