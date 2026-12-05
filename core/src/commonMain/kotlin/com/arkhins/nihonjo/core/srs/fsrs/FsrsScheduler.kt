package com.arkhins.nihonjo.core.srs.fsrs

import kotlinx.datetime.Instant
import com.arkhins.nihonjo.core.srs.fsrs.FsrsCardStatus.Learning
import com.arkhins.nihonjo.core.srs.fsrs.FsrsCardStatus.New
import com.arkhins.nihonjo.core.srs.fsrs.FsrsCardStatus.Relearning
import com.arkhins.nihonjo.core.srs.fsrs.FsrsCardStatus.Review
import com.arkhins.nihonjo.core.srs.fsrs.FsrsReviewRating.Again
import com.arkhins.nihonjo.core.srs.fsrs.FsrsReviewRating.Easy
import com.arkhins.nihonjo.core.srs.fsrs.FsrsReviewRating.Good
import com.arkhins.nihonjo.core.srs.fsrs.FsrsReviewRating.Hard
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

interface FsrsScheduler {
    fun newCard(): FsrsCard

    /**
     * A card never answered, for something already learned another way (a kanji written in
     * its lesson): it skips the first step a minute away, so Good sends it to another day.
     */
    fun startedCard(): FsrsCard
    fun schedule(card: FsrsCard, reviewTime: Instant): FsrsAnswers
}

class DefaultFsrsScheduler(
    private val fsrsAlgorithm: FsrsAlgorithm,
) : FsrsScheduler {

    override fun newCard() = FsrsCard(
        status = New,
        params = FsrsCardParams.New,
        interval = Duration.ZERO,
        lapses = 0,
        repeats = 0
    )

    override fun startedCard() = newCard().copy(status = Learning)

    override fun schedule(card: FsrsCard, reviewTime: Instant): FsrsAnswers {

        fun FsrsCard.nextCard(
            status: FsrsCardStatus,
            rating: FsrsReviewRating,
            overriddenInterval: Duration? = null,
            incrementLapses: Boolean = false
        ): FsrsCard {
            val updatedParams = fsrsAlgorithm.updatedParams(this, rating, reviewTime)
            return FsrsCard(
                status = status,
                params = updatedParams,
                interval = overriddenInterval ?: fsrsAlgorithm.nextInterval(updatedParams),
                lapses = if (incrementLapses) lapses + 1 else lapses,
                repeats = repeats + 1
            )
        }

        val again: FsrsCard
        val hard: FsrsCard
        val good: FsrsCard
        val easy: FsrsCard

        when (card.status) {
            New -> {
                again = card.nextCard(Learning, Again, 1.minutes)
                hard = card.nextCard(Learning, Hard, 5.minutes)
                good = card.nextCard(Learning, Good, 10.minutes)
                easy = card.nextCard(Review, Easy)
            }

            Learning,
            Relearning -> {
                again = card.nextCard(card.status, Again, 5.minutes)
                hard = card.nextCard(card.status, Hard, 10.minutes)
                good = card.nextCard(Review, Good)

                val tmpEasy = card.nextCard(Review, Easy)
                val easyInterval = maxOf(tmpEasy.interval, good.interval + 1.days)

                easy = tmpEasy.copy(interval = easyInterval)
            }

            Review -> {
                again = card.nextCard(Relearning, Again, 5.minutes, true)

                // A lapse is a review forgotten: only Again counts as one.
                val tmpHard = card.nextCard(Review, Hard)
                val tmpGood = card.nextCard(Review, Good)
                val tmpEasy = card.nextCard(Review, Easy)

                val hardInterval = minOf(tmpHard.interval, tmpGood.interval)
                val goodInterval = maxOf(tmpGood.interval, hardInterval + 1.days)
                val easyInterval = maxOf(tmpEasy.interval, goodInterval + 1.days)

                hard = tmpHard.copy(interval = hardInterval)
                good = tmpGood.copy(interval = goodInterval)
                easy = tmpEasy.copy(interval = easyInterval)
            }
        }

        return FsrsAnswers(again, hard, good, easy)
    }

}
