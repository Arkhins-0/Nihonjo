package com.arkhins.nihonjo.core.srs

import kotlinx.datetime.Instant
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import com.arkhins.nihonjo.core.srs.fsrs.FsrsReviewRating
import com.arkhins.nihonjo.core.srs.fsrs.FsrsScheduler

interface SrsScheduler {
    fun newCard(): SrsCard

    /** See [FsrsScheduler.startedCard]. */
    fun startedCard(): SrsCard
    fun answers(data: SrsCard, reviewTime: Instant): SrsAnswers
}

/**
 * How many times a card started at [start] comes back in its first [days] days when every
 * answer is Good. The steps minutes apart on the first day are part of learning the card
 * and aren't counted; only reviews on later days are.
 */
fun SrsScheduler.reviewsInFirstDays(start: Instant, days: Int = 7): Int {
    val end = start + days.days
    var card = newCard()
    var time = start
    var reviews = 0
    // A card can't come back more often than this in a week; the bound only stops a runaway loop.
    repeat(days * 4) {
        card = answers(card, time).good.card
        time += card.interval
        if (time > end) return reviews
        if (card.interval >= 12.hours) reviews++
    }
    return reviews
}

class DefaultSrsScheduler(
    private val fsrsScheduler: FsrsScheduler
) : SrsScheduler {

    override fun newCard(): SrsCard = SrsCard(fsrsScheduler.newCard())

    override fun startedCard(): SrsCard = SrsCard(fsrsScheduler.startedCard())

    override fun answers(
        data: SrsCard,
        reviewTime: Instant
    ): SrsAnswers {
        return fsrsScheduler.schedule(data.fsrsCard, reviewTime).let {
            SrsAnswers(
                again = SrsAnswer(FsrsReviewRating.Again.grade, SrsCard(it.again)),
                hard = SrsAnswer(FsrsReviewRating.Hard.grade, SrsCard(it.hard)),
                good = SrsAnswer(FsrsReviewRating.Good.grade, SrsCard(it.good)),
                easy = SrsAnswer(FsrsReviewRating.Easy.grade, SrsCard(it.easy))
            )
        }
    }

}