package com.arkhins.nihonjo.core.srs

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import com.arkhins.nihonjo.core.course.studyDate
import com.arkhins.nihonjo.core.srs.fsrs.FsrsCardStatus
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.time.Duration.Companion.days

/**
 * Spreads reviews out, so a big study day doesn't come back as one big review day. A card answered
 * with a few days or more to wait may move a little either side of its date, to the day with the
 * fewest reviews already due: a week out by a day, a month out by a few. The nearest of the quietest
 * days wins, so most cards keep their date. It moves only by the day, never by the hour; how well a
 * card is remembered is worked out from the time that really passed, so a day either way changes
 * nothing about it.
 */
object ReviewSpread {

    /** Days a review [days] out may move either way: none under [MinDays], then about a sixth, a twentieth far out. */
    fun window(days: Int): Int = when {
        days < MinDays -> 0
        days <= 7 -> 1
        days <= 20 -> ceil(days * 0.15).toInt()
        else -> ceil(days * 0.05).toInt().coerceIn(3, MaxShift)
    }

    /**
     * The day, in days from today, for a review due [days] from today: the day in its [window] with the
     * fewest reviews by [load], the nearest such day to [days] first. A tie at the same distance goes
     * the way [seed] says (a card's own number), so cards due the same day don't all move together.
     * Never sooner than tomorrow.
     */
    fun pick(days: Int, seed: Int, load: (Int) -> Int): Int {
        val window = window(days)
        if (window == 0) return days
        val laterFirst = seed and 1 == 0
        return (days - window..days + window)
            .filter { it >= 1 }
            .minWith(
                compareBy<Int> { load(it) }
                    .thenBy { abs(it - days) }
                    .thenBy { if (laterFirst) -it else it }
            )
    }

    const val MinDays = 3
    const val MaxShift = 7

}

/**
 * Moves each answered card's next review with [ReviewSpread], counting the reviews already due on each
 * study day. The counts are read once, on the first card, and kept up to date as cards are placed, so a
 * session's own answers spread out too. One per practice session.
 */
class ReviewSpreader(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val comingUp: ComingUp
) {

    private var counts: MutableMap<LocalDate, Int>? = null

    /** [card] as just answered at [answeredAt], with its next review moved to a quieter day if one is near. */
    suspend fun spread(key: SrsCardKey, card: SrsCard, answeredAt: Instant): SrsCard {
        if (card.fsrsCard.status != FsrsCardStatus.Review) return card
        val due = card.expectedReview ?: return card
        val reset = appPreferences.dailyResetTime.get()
        val today = answeredAt.studyDate(reset)
        val dueDay = due.studyDate(reset)
        val days = (dueDay.toEpochDays() - today.toEpochDays()).toInt()
        if (ReviewSpread.window(days) == 0) return card

        val settings = appPreferences.courseSettings.get()
        if (!key.isReviewed(settings, quizzed = emptySet())) return card
        // The load of each day is what comes up on it (see ComingUp): words waiting for a kanji are
        // no load on any day, and first quizzes count on the day they are paced to.
        val load = counts ?: comingUp.cards().map { it.day }
            .groupingBy { it }.eachCount()
            .toMutableMap()
            .also { counts = it }

        val picked = ReviewSpread.pick(days, seed = key.itemKey.hashCode()) { offset ->
            load[today.plus(offset, DateTimeUnit.DAY)] ?: 0
        }
        val day = today.plus(picked, DateTimeUnit.DAY)
        load[day] = (load[day] ?: 0) + 1
        if (picked == days) return card
        return card.copy(fsrsCard = card.fsrsCard.copy(interval = card.fsrsCard.interval + (picked - days).days))
    }

}
