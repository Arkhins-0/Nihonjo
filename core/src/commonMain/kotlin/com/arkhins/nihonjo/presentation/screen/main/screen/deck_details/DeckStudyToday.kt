package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details

import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.FilterConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.deckItemStatus
import com.arkhins.nihonjo.core.srs.SrsItemStatus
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
import com.arkhins.nihonjo.core.course.CourseWordForms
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
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
 * - Review: the cards due, plus the first review of each one learned, when it is time for it:
 *   a kanji from the day after it was written (asking straight after the lesson tests nothing),
 *   a word once its flashcard has come due. The same as in the course. A course word waiting for a
 *   kanji is not counted: the quiz leaves it out until that kanji is learned.
 * The whole-deck counts are the same on both tabs: each card has one status ([deckItemStatus]),
 * the one its row in the list shows.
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
    val courseWordForms = koinInject<CourseWordForms>()
    val appPreferences = koinInject<PreferencesContract.AppPreferences>()
    val timeUtils = koinInject<TimeUtils>()

    val loaded = state.value as? ScreenState.Loaded ?: return null
    val deckConfiguration = loaded.configuration.value
    // Recalculated when the tab changes and when the deck data refreshes (after a practice).
    val refreshKey = loaded.visibleDataState.value

    val result by produceState<DeckStudyToday?>(null, deckConfiguration, refreshKey) {
        val locked = courseManager.lockedDecks()
        val today = currentStudyDate(appPreferences, timeUtils)

        /** The whole deck by the status each card shows on this page: new, to review, done. */
        fun <T> totals(
            learn: SrsDeckProgress<T>?,
            review: SrsDeckProgress<T>?,
            firstReviews: Set<T>
        ): Triple<Int, Int, Int> {
            val items = review?.itemsData ?: learn?.itemsData ?: return Triple(0, 0, 0)
            val counts = items.keys.groupingBy { item ->
                deckItemStatus(
                    learn = learn?.itemsData?.get(item)?.status ?: SrsItemStatus.New,
                    review = review?.itemsData?.get(item)?.status ?: SrsItemStatus.New,
                    firstReviewWaits = item in firstReviews
                )
            }.eachCount()
            return Triple(
                counts[SrsItemStatus.New] ?: 0,
                counts[SrsItemStatus.Review] ?: 0,
                counts[SrsItemStatus.Done] ?: 0
            )
        }

        /** New cards to learn: those not learned yet in either way. */
        fun <T> learn(
            progress: SrsDeckProgress<T>?,
            learnedElsewhere: Set<T>,
            totals: Triple<Int, Int, Int>,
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
            return DeckStudyToday(
                mode = DeckStudyMode.Learn,
                new = new.size,
                due = 0,
                practiceName = practiceName,
                destination = new.takeIf { it.isNotEmpty() }?.let(destination),
                totalNew = totals.first,
                totalDue = totals.second,
                totalDone = totals.third,
                moreNew = more.size,
                moreDestination = more.takeIf { it.isNotEmpty() }?.let(destination)
            )
        }

        /** Reviews: due cards, and the first review of the learned ones it is time for. */
        fun <T> review(
            progress: SrsDeckProgress<T>?,
            firstReviews: List<T>,
            totals: Triple<Int, Int, Int>,
            practiceName: String,
            held: Set<T> = emptySet(),
            destination: (List<T>) -> MainDestination
        ): DeckStudyToday {
            val due = (progress?.dailyDue.orEmpty().filterNot { it in held } + firstReviews).distinct()
            return DeckStudyToday(
                mode = DeckStudyMode.Review,
                new = 0,
                due = due.size,
                practiceName = practiceName,
                destination = due.takeIf { it.isNotEmpty() }?.let(destination),
                totalNew = totals.first,
                totalDue = totals.second,
                totalDone = totals.third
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
                // The first review card of a kanji written on an earlier day.
                val written = writing?.let { w ->
                    (w.done + w.due).filter { w.itemsData[it]?.firstReviewSrsDate != today }.toSet()
                }.orEmpty()
                val firstReviews = reading?.new.orEmpty().filter { it in written }
                val counts = totals(writing, reading, firstReviews.toSet())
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
                        totals = counts,
                        isLocked = deck.id in locked.letterDeckIds,
                        practiceName = "writing",
                        batchSize = if (limits.isLetterLimitCombined) limits.letterCombinedLimit.new
                        else limits.letterSeparatedLimit[LetterPracticeType.Writing]?.new ?: 4,
                        destination = practise(ScreenLetterPracticeType.Writing)
                    )

                    DeckStudyMode.Review -> review(
                        progress = reading,
                        firstReviews = firstReviews,
                        totals = counts,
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
                // The first review of a word whose flashcard has come due. Not for a course word
                // waiting for a kanji: the quiz leaves it out, so it isn't counted here either.
                val held = courseWordForms.heldWords()
                val flashcardDue = flashcard?.due.orEmpty().toSet()
                val firstReviews = picker?.new.orEmpty().filter { it in flashcardDue && it !in held }
                val counts = totals(flashcard, picker, firstReviews.toSet())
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
                        // Already answered in a review counts as learned.
                        learnedElsewhere = picker?.let { (it.done + it.due).toSet() }.orEmpty(),
                        totals = counts,
                        isLocked = deck.id in locked.vocabDeckIds,
                        practiceName = "flashcards",
                        batchSize = if (limits.isVocabLimitCombined) limits.vocabCombinedLimit.new
                        else limits.vocabSeparatedLimit[VocabPracticeType.Flashcard]?.new ?: 4,
                        destination = practise(ScreenVocabPracticeType.Flashcard)
                    )

                    DeckStudyMode.Review -> review(
                        progress = picker,
                        firstReviews = firstReviews,
                        totals = counts,
                        practiceName = "reading quiz",
                        held = held,
                        destination = practise(ScreenVocabPracticeType.ReadingPicker)
                    )
                }
            }
        }
    }
    return result
}

/**
 * The deck page's main action, as a hero block: what is waiting today in this deck as a big
 * number, and the pill that starts it. With nothing to do it turns quiet and says why.
 */
@Composable
fun DeckStudyTodayButton(today: DeckStudyToday, onStart: (MainDestination) -> Unit) {
    val destination = today.destination
    val more = today.moreDestination
    // Today's cards first; once they are done, the next batch to get ahead (it comes back as reviews).
    val action = destination ?: more
    val learn = today.mode == DeckStudyMode.Learn
    val active = action != null

    val eyebrow = when {
        destination != null -> if (learn) "Learn today" else "Review today"
        more != null -> "Learn more"
        learn -> "Learn today"
        else -> "Review today"
    }
    val figure = when {
        destination != null -> if (learn) "${today.new} new" else "${today.due} to review"
        more != null -> "+${today.moreNew} new"
        learn -> "All learned"
        else -> "No reviews waiting"
    }
    val line = when {
        destination != null -> today.practiceName.replaceFirstChar { it.uppercase() }
        more != null -> "About ${today.moreNew * 2} more reviews this week"
        learn -> "Every card in this deck is learned · reviews are on the Review tab"
        today.totalDue + today.totalDone == 0 -> "What you learn comes back here to review"
        else -> "Come back tomorrow for more ${today.practiceName}"
    }

    val ink = if (active) Color.White else MaterialTheme.colorScheme.onSurface
    HeroBlock(
        color = if (active) accentBlockColor() else plainCardColor(),
        modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp).padding(bottom = 12.dp),
        onClick = action?.let { target -> { onStart(target) } }
    ) {
        BlockEyebrow(eyebrow, if (active) Color.White.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = figure,
            fontSize = 34.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp,
            color = ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            text = line,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (active) Color.White.copy(alpha = 0.88f) else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
        )
        if (active) {
            Spacer(Modifier.height(18.dp))
            HeroPill(if (destination != null) eyebrow else "Learn more")
        }
    }
}

/**
 * On the Learn tab, once something is learned: pick cards to learn again, as a refresher.
 * A quiet pill in the deck's colour, under the main action.
 */
@Composable
fun DeckLearnAgainButton(today: DeckStudyToday, isVocab: Boolean, onClick: () -> Unit) {
    if (today.mode != DeckStudyMode.Learn || today.totalDue + today.totalDone == 0) return
    val haptic = rememberHaptic()
    val tint = if (isVocab) StudyTint.Words else StudyTint.Kanji
    Box(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp)
            .padding(bottom = 12.dp)
            .clip(CircleShape)
            .background(plainCardColor())
            .clickable { haptic(Haptic.Tick); onClick() }
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (isVocab) "Learn words again" else "Learn kanji again",
            fontWeight = FontWeight.Bold,
            color = tint.color
        )
    }
}

/**
 * Where the whole deck stands, on one plain card: a ring split into done, to review and new with
 * the share started in the middle, and the counts beside it as big numbers (blue new, red to
 * review, green done). A count tapped shows only those cards in the list, and takes the colour
 * of its kind while it does; Total shows them all again.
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
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp)
            .padding(bottom = 12.dp)
            .plainCard(RoundedCornerShape(28.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            ProgressRing(
                parts = listOf(
                    StudyTint.Sentences.color to today.totalDone,
                    StudyTint.Kanji.color to today.totalDue,
                    StudyTint.Words.color to today.totalNew
                ),
                track = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxSize()
            )
            Text(
                text = "${(started * 100f / total).roundToInt()}%",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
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

/** One count: the number big in its colour, its name small under it. Picked, it fills solid in its colour. */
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
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier.clip(shape)
            .then(if (selected) Modifier.background(tint.block) else Modifier)
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = value.toString(),
            fontSize = 22.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            color = if (selected) Color.White else tint.color,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White.copy(alpha = 0.88f) else MaterialTheme.colorScheme.onSurfaceVariant,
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
