package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details

import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.FilterConfiguration
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.currentStudyDate
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.VocabPracticeType
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.srs.SrsDeckProgress
import com.arkhins.nihonjo.core.srs.VocabSrsManager
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.DeckDetailsScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** The deck page's two tabs: learn new cards (as in the course), or review the ones learned. */
enum class DeckStudyMode(val title: String) { Learn("Learn"), Review("Review") }

/** Kanji are learned by writing them and reviewed on flashcards. */
val ScreenLetterPracticeType.deckStudyMode: DeckStudyMode
    get() = when (this) {
        ScreenLetterPracticeType.Writing -> DeckStudyMode.Learn
        ScreenLetterPracticeType.Reading -> DeckStudyMode.Review
    }

/** Words are learned on flashcards and reviewed in the reading quiz. */
val ScreenVocabPracticeType.deckStudyMode: DeckStudyMode
    get() = when (this) {
        ScreenVocabPracticeType.ReadingPicker -> DeckStudyMode.Review
        else -> DeckStudyMode.Learn
    }

/** One deck today, for the tab picked on the deck page. */
data class DeckStudyToday(
    val mode: DeckStudyMode,
    /** Today's share: new cards (Learn) or reviews (Review) still allowed by the daily limits. */
    val new: Int,
    val due: Int,
    val practiceName: String,
    val destination: MainDestination?,
    /** The whole deck: cards never seen, cards waiting for review, cards not due yet. */
    val totalNew: Int,
    val totalDue: Int,
    val totalDone: Int,
    /** Once today's cards are done: the next batch of new cards, to get ahead. */
    val moreNew: Int = 0,
    val moreDestination: MainDestination? = null
)

/**
 * Works out what one deck has for today and overall, the way the course studies:
 * - Learn: the day's new cards, kanji by writing them and words on flashcards, each taught first.
 *   Kanji already learned on flashcards aren't handed out again.
 * - Review: the cards due, kanji on flashcards and words in the reading quiz, plus the first
 *   review of each one learned on an earlier day (one learned today waits until tomorrow:
 *   asking straight after the lesson tests nothing).
 * Decks of course levels you haven't reached yet get no new cards, like everywhere else.
 */
@Composable
fun rememberDeckStudyToday(
    configuration: DeckDetailsScreenConfiguration,
    state: State<ScreenState>
): DeckStudyToday? {
    val letterSrsManager = koinInject<LetterSrsManager>()
    val vocabSrsManager = koinInject<VocabSrsManager>()
    val courseManager = koinInject<CourseManager>()
    val appPreferences = koinInject<PreferencesContract.AppPreferences>()
    val timeUtils = koinInject<TimeUtils>()

    val loaded = state.value as? ScreenState.Loaded ?: return null
    val deckConfiguration = loaded.configuration.value
    // Recalculated when the tab changes and when the deck data refreshes (after a practice).
    val refreshKey = loaded.visibleDataState.value

    val result by produceState<DeckStudyToday?>(null, deckConfiguration, refreshKey) {
        val locked = courseManager.lockedDecks()
        val today = currentStudyDate(appPreferences, timeUtils)

        /** New cards to learn: those not learned yet in either way. */
        fun <T> learn(
            progress: SrsDeckProgress<T>?,
            learnedElsewhere: Set<T>,
            isLocked: Boolean,
            practiceName: String,
            batchSize: Int,
            destination: (List<T>) -> MainDestination
        ): DeckStudyToday {
            val notLearned = progress?.new.orEmpty().filterNot { it in learnedElsewhere }
            val new = if (isLocked) emptyList() else progress?.dailyNew.orEmpty().filterNot { it in learnedElsewhere }
            // Past today's limit: the next batch of cards never seen, in deck order.
            val more = if (isLocked) emptyList()
            else notLearned.filterNot { it in new }.take(batchSize.coerceAtLeast(1))
            val total = progress?.itemsData?.size ?: 0
            return DeckStudyToday(
                mode = DeckStudyMode.Learn,
                new = new.size,
                due = 0,
                practiceName = practiceName,
                destination = new.takeIf { it.isNotEmpty() }?.let(destination),
                totalNew = notLearned.size,
                totalDue = 0,
                totalDone = (total - notLearned.size).coerceAtLeast(0),
                moreNew = more.size,
                moreDestination = more.takeIf { it.isNotEmpty() }?.let(destination)
            )
        }

        /** Reviews: due cards, and the first review of those learned on an earlier day. */
        fun <T> review(
            progress: SrsDeckProgress<T>?,
            learned: SrsDeckProgress<T>?,
            practiceName: String,
            destination: (List<T>) -> MainDestination
        ): DeckStudyToday {
            val met = learned?.let { l ->
                (l.done + l.due).filter { l.itemsData[it]?.firstReviewSrsDate != today }.toSet()
            }.orEmpty()
            val firstReviews = progress?.new.orEmpty().filter { it in met }
            val due = (progress?.dailyDue.orEmpty() + firstReviews).distinct()
            return DeckStudyToday(
                mode = DeckStudyMode.Review,
                new = 0,
                due = due.size,
                practiceName = practiceName,
                destination = due.takeIf { it.isNotEmpty() }?.let(destination),
                totalNew = progress?.new.orEmpty().size - firstReviews.size,
                totalDue = (progress?.due.orEmpty() + firstReviews).distinct().size,
                totalDone = progress?.done?.size ?: 0
            )
        }

        value = when (configuration) {
            is DeckDetailsScreenConfiguration.LetterDeck -> {
                val practiceType = (loaded as? ScreenState.Loaded.Letters)?.configuration?.value?.practiceType
                    ?: return@produceState
                val data = letterSrsManager.getDecks()
                val deck = data.decks.firstOrNull { it.id == configuration.deckId }
                    ?: return@produceState
                val limits = data.dailyLimitConfiguration
                val writing = deck.progressMap[LetterPracticeType.Writing]
                val reading = deck.progressMap[LetterPracticeType.Reading]
                fun practise(type: ScreenLetterPracticeType) = { letters: List<String> ->
                    MainDestination.LetterPractice(
                        LetterPracticeScreenConfiguration(
                            cards = letters.map { LetterPracticeScreenConfiguration.Card(it, deck.id) },
                            practiceType = type
                        )
                    )
                }
                when (practiceType.deckStudyMode) {
                    DeckStudyMode.Learn -> learn(
                        progress = writing,
                        // Learned on flashcards (before writing came in) counts as learned.
                        learnedElsewhere = reading?.let { (it.done + it.due).toSet() }.orEmpty(),
                        isLocked = deck.id in locked.letterDeckIds,
                        practiceName = "writing",
                        batchSize = if (limits.isLetterLimitCombined) limits.letterCombinedLimit.new
                        else limits.letterSeparatedLimit[LetterPracticeType.Writing]?.new ?: 4,
                        destination = practise(ScreenLetterPracticeType.Writing)
                    )

                    DeckStudyMode.Review -> review(
                        progress = reading,
                        learned = writing,
                        practiceName = "flashcards",
                        destination = practise(ScreenLetterPracticeType.Reading)
                    )
                }
            }

            is DeckDetailsScreenConfiguration.VocabDeck -> {
                val practiceType = (loaded as? ScreenState.Loaded.Vocab)?.configuration?.value?.practiceType
                    ?: return@produceState
                val data = vocabSrsManager.getDecks()
                val deck = data.decks.firstOrNull { it.id == configuration.deckId }
                    ?: return@produceState
                val limits = data.dailyLimitConfiguration
                val flashcard = deck.progressMap[VocabPracticeType.Flashcard]
                val picker = deck.progressMap[VocabPracticeType.ReadingPicker]
                fun practise(type: ScreenVocabPracticeType) = { cardIds: List<Long> ->
                    MainDestination.VocabPractice(
                        VocabPracticeScreenConfiguration(
                            cards = cardIds.map { VocabPracticeScreenConfiguration.Card(it, deck.id) },
                            practiceType = type
                        )
                    )
                }
                when (practiceType.deckStudyMode) {
                    DeckStudyMode.Learn -> learn(
                        progress = flashcard,
                        learnedElsewhere = emptySet(),
                        isLocked = deck.id in locked.vocabDeckIds,
                        practiceName = "flashcards",
                        batchSize = if (limits.isVocabLimitCombined) limits.vocabCombinedLimit.new
                        else limits.vocabSeparatedLimit[VocabPracticeType.Flashcard]?.new ?: 4,
                        destination = practise(ScreenVocabPracticeType.Flashcard)
                    )

                    DeckStudyMode.Review -> review(
                        progress = picker,
                        learned = flashcard,
                        practiceName = "reading quiz",
                        destination = practise(ScreenVocabPracticeType.ReadingPicker)
                    )
                }
            }
        }
    }
    return result
}

/** The deck page's main action: learn today's new cards, or do today's reviews, in this deck. */
@Composable
fun DeckStudyTodayButton(today: DeckStudyToday, onStart: (MainDestination) -> Unit) {
    val destination = today.destination
    val more = today.moreDestination
    when {
        destination != null -> EditorialStartButton(
            title = if (today.mode == DeckStudyMode.Learn) "Learn today" else "Review today",
            detail = if (today.mode == DeckStudyMode.Learn) "${today.new} new · ${today.practiceName}"
            else "${today.due} to review · ${today.practiceName}",
            onClick = { onStart(destination) },
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // Today's cards are done; get ahead with the next new ones. They come back as reviews.
        more != null -> EditorialStartButton(
            title = "Learn more",
            detail = "+${today.moreNew} new · about ${today.moreNew * 2} more reviews this week",
            onClick = { onStart(more) },
            modifier = Modifier.padding(bottom = 12.dp)
        )

        today.mode == DeckStudyMode.Review -> EditorialStartButton(
            title = "No reviews waiting",
            detail = if (today.totalDue + today.totalDone == 0) "What you learn comes back here to review"
            else "Come back tomorrow for more ${today.practiceName}",
            onClick = {},
            enabled = false,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        else -> EditorialStartButton(
            title = "All learned",
            detail = "Every card in this deck is learned · reviews are on the Review tab",
            onClick = {},
            enabled = false,
            modifier = Modifier.padding(bottom = 12.dp)
        )
    }
}

/**
 * On the Learn tab, once something is learned: pick cards to learn again, as a refresher.
 * Outlined in the deck's colour, under the main action.
 */
@Composable
fun DeckLearnAgainButton(today: DeckStudyToday, isVocab: Boolean, onClick: () -> Unit) {
    if (today.mode != DeckStudyMode.Learn || today.totalDone == 0) return
    val haptic = rememberHaptic()
    val tint = if (isVocab) StudyTint.Words else StudyTint.Kanji
    OutlinedButton(
        onClick = { haptic(Haptic.Tick); onClick() },
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp)
            .padding(bottom = 12.dp)
            .heightIn(min = 48.dp),
        shape = CircleShape,
        border = BorderStroke(1.dp, tint.color.copy(alpha = 0.45f))
    ) {
        Text(
            text = if (isVocab) "Learn words again" else "Learn kanji again",
            fontWeight = FontWeight.Bold,
            color = tint.color
        )
    }
}

/**
 * Where the whole deck stands: a ring split into done, to review and new with the
 * share started in the middle, and the counts beside it as soft coloured tiles
 * (blue new, red to review, green done), as on the deck cards. A tile tapped shows
 * only those cards in the list; Total shows them all again.
 */
@Composable
fun DeckProgressSummary(
    today: DeckStudyToday,
    filter: FilterConfiguration? = null,
    onFilter: (FilterConfiguration) -> Unit = {}
) {
    val total = today.totalNew + today.totalDue + today.totalDone
    if (total == 0) return
    val started = today.totalDone + today.totalDue

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp).padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            ProgressRing(
                parts = listOf(
                    StudyTint.Sentences.color to today.totalDone,
                    StudyTint.Kanji.color to today.totalDue,
                    StudyTint.Words.color to today.totalNew
                ),
                track = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxSize()
            )
            Text(
                text = "${(started * 100f / total).roundToInt()}%",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val all = FilterConfiguration(showNew = true, showDue = true, showDone = true)
            val onlyNew = FilterConfiguration(showNew = true, showDue = false, showDone = false)
            val onlyDue = FilterConfiguration(showNew = false, showDue = true, showDone = false)
            val onlyDone = FilterConfiguration(showNew = false, showDue = false, showDone = true)
            // A filter left from the old chips that matches no tile counts as everything shown.
            val current = filter?.takeIf { it in listOf(onlyNew, onlyDue, onlyDone) } ?: all
            Count(StudyTint.Words, "New", today.totalNew, current == onlyNew, { onFilter(onlyNew) }, Modifier.weight(1f))
            Count(StudyTint.Kanji, "To review", today.totalDue, current == onlyDue, { onFilter(onlyDue) }, Modifier.weight(1f))
            Count(StudyTint.Sentences, "Done", today.totalDone, current == onlyDone, { onFilter(onlyDone) }, Modifier.weight(1f))
            Count(StudyTint.Neutral, "Total", total, filter != null && current == all, { onFilter(all) }, Modifier.weight(1f))
        }
    }
}

/** One count on a soft tile in its colour: the number big, its name small under it. Outlined when picked. */
@Composable
private fun Count(
    tint: StudyTint,
    label: String,
    value: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHaptic()
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier.clip(shape)
            .background(tint.soft)
            .border(2.dp, if (selected) tint.color else Color.Transparent, shape)
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = value.toString(),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = tint.color,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProgressRing(parts: List<Pair<Color, Int>>, track: Color, modifier: Modifier = Modifier) {
    val total = parts.sumOf { it.second }.coerceAtLeast(1)
    // Each share animates, so the ring moves when you come back from a practice.
    val shares = parts.map { (color, value) -> color to animateFloatAsState(value.toFloat() / total).value }
    Canvas(modifier) {
        val strokeWidth = 7.dp.toPx()
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(strokeWidth / 2, strokeWidth / 2)
        // A quiet track under the parts, so a fresh deck still shows a ring.
        drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(width = strokeWidth))
        var start = 270f
        shares.forEach { (color, share) ->
            if (share > 0f) {
                drawArc(
                    color = color,
                    startAngle = start,
                    sweepAngle = share * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )
            }
            start += share * 360f
        }
    }
}
