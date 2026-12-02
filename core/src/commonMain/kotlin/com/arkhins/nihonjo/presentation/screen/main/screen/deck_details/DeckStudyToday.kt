package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details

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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.srs.SrsDeckProgress
import com.arkhins.nihonjo.core.srs.VocabSrsManager
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.DeckDetailsScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** One deck today, for the practice type picked on the deck page. */
data class DeckStudyToday(
    /** Today's share: new cards and reviews still allowed by the daily limits. */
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
 * Works out what one deck has for today and overall. The deck's own daily
 * lists already stop at the day's limit for the practice type, so nothing
 * else is capped here. Decks of course levels you haven't reached yet get no
 * new cards, like everywhere else.
 */
@Composable
fun rememberDeckStudyToday(
    configuration: DeckDetailsScreenConfiguration,
    state: State<ScreenState>
): DeckStudyToday? {
    val letterSrsManager = koinInject<LetterSrsManager>()
    val vocabSrsManager = koinInject<VocabSrsManager>()
    val courseManager = koinInject<CourseManager>()

    val loaded = state.value as? ScreenState.Loaded ?: return null
    val deckConfiguration = loaded.configuration.value
    // Recalculated when the practice type changes and when the deck data refreshes (after a practice).
    val refreshKey = loaded.visibleDataState.value

    val result by produceState<DeckStudyToday?>(null, deckConfiguration, refreshKey) {
        val locked = courseManager.lockedDecks()

        fun <T> today(
            progress: SrsDeckProgress<T>?,
            isLocked: Boolean,
            practiceName: String,
            batchSize: Int,
            destination: (List<T>) -> MainDestination
        ): DeckStudyToday {
            val new = if (isLocked) emptyList() else progress?.dailyNew.orEmpty()
            val due = progress?.dailyDue.orEmpty()
            val cards = (new + due).distinct()
            // Past today's limit: the next batch of cards never seen, in deck order.
            val more = if (isLocked) emptyList()
            else progress?.new.orEmpty().filterNot { it in new }.take(batchSize.coerceAtLeast(1))
            return DeckStudyToday(
                new = new.size,
                due = due.size,
                practiceName = practiceName,
                destination = cards.takeIf { it.isNotEmpty() }?.let(destination),
                totalNew = progress?.new?.size ?: 0,
                totalDue = progress?.due?.size ?: 0,
                totalDone = progress?.done?.size ?: 0,
                moreNew = more.size,
                moreDestination = more.takeIf { it.isNotEmpty() }?.let(destination)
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
                today(
                    progress = deck.progressMap[practiceType.dataType],
                    isLocked = deck.id in locked.letterDeckIds,
                    batchSize = if (limits.isLetterLimitCombined) limits.letterCombinedLimit.new
                    else limits.letterSeparatedLimit[practiceType.dataType]?.new ?: 4,
                    practiceName = when (practiceType) {
                        ScreenLetterPracticeType.Writing -> "writing"
                        ScreenLetterPracticeType.Reading -> "reading"
                    }
                ) { letters ->
                    MainDestination.LetterPractice(
                        LetterPracticeScreenConfiguration(
                            cards = letters.map { LetterPracticeScreenConfiguration.Card(it, deck.id) },
                            practiceType = practiceType
                        )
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
                today(
                    progress = deck.progressMap[practiceType.dataType],
                    isLocked = deck.id in locked.vocabDeckIds,
                    batchSize = if (limits.isVocabLimitCombined) limits.vocabCombinedLimit.new
                    else limits.vocabSeparatedLimit[practiceType.dataType]?.new ?: 4,
                    practiceName = when (practiceType) {
                        ScreenVocabPracticeType.Flashcard -> "flashcards"
                        ScreenVocabPracticeType.ReadingPicker -> "reading quiz"
                        ScreenVocabPracticeType.Writing -> "writing"
                    }
                ) { cardIds ->
                    MainDestination.VocabPractice(
                        VocabPracticeScreenConfiguration(
                            cards = cardIds.map { VocabPracticeScreenConfiguration.Card(it, deck.id) },
                            practiceType = practiceType
                        )
                    )
                }
            }
        }
    }
    return result
}

/** The deck page's main action: study today's new cards and reviews in this deck. */
@Composable
fun DeckStudyTodayButton(today: DeckStudyToday, onStart: (MainDestination) -> Unit) {
    val destination = today.destination
    val more = today.moreDestination
    when {
        destination != null -> EditorialStartButton(
            title = "Study today",
            detail = when {
                today.due == 0 -> "${today.new} new · ${today.practiceName}"
                today.new == 0 -> "${today.due} to review · ${today.practiceName}"
                else -> "${today.new} new · ${today.due} to review · ${today.practiceName}"
            },
            onClick = { onStart(destination) },
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // Today's cards are done; get ahead with the next new ones. They come back as reviews.
        more != null -> EditorialStartButton(
            title = "Study more",
            detail = "+${today.moreNew} new · about ${today.moreNew * 2} more reviews this week",
            onClick = { onStart(more) },
            modifier = Modifier.padding(bottom = 12.dp)
        )

        else -> EditorialStartButton(
            title = "All done for today",
            detail = "Come back tomorrow for more ${today.practiceName}",
            onClick = {},
            enabled = false,
            modifier = Modifier.padding(bottom = 12.dp)
        )
    }
}

/**
 * Where the whole deck stands: a ring split into learned, to review and new,
 * with the three counts beside it. Brings back the progress circle the old
 * deck list had.
 */
@Composable
fun DeckProgressSummary(today: DeckStudyToday) {
    val total = today.totalNew + today.totalDue + today.totalDone
    if (total == 0) return
    val colors = MaterialTheme.extraColorScheme
    val started = today.totalDone + today.totalDue

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin).padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            ProgressRing(
                parts = listOf(
                    colors.success to today.totalDone,
                    colors.due to today.totalDue,
                    colors.new to today.totalNew
                ),
                modifier = Modifier.fillMaxSize()
            )
            Text(
                text = "${(started * 100f / total).roundToInt()}%",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
            Count(colors.new, "New", today.totalNew)
            Count(colors.due, "To review", today.totalDue)
            Count(colors.success, "Done", today.totalDone)
            Count(MaterialTheme.colorScheme.outline, "Total", total)
        }
    }
}

@Composable
private fun Count(color: Color, label: String, value: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = value.toString(),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProgressRing(parts: List<Pair<Color, Int>>, modifier: Modifier = Modifier) {
    val total = parts.sumOf { it.second }.coerceAtLeast(1)
    // Each share animates, so the ring moves when you come back from a practice.
    val shares = parts.map { (color, value) -> color to animateFloatAsState(value.toFloat() / total).value }
    Canvas(modifier) {
        val strokeWidth = 7.dp.toPx()
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(strokeWidth / 2, strokeWidth / 2)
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
