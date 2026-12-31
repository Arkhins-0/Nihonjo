package com.arkhins.nihonjo.core.course

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import com.arkhins.nihonjo.core.time.TimeUtils
import kotlin.math.max

/** Exam dates and the daily pace that finishes the course before one. */
class CoursePlanner(
    private val timeUtils: TimeUtils
) {

    /**
     * [remaining] lists every course level, easiest first. The first level
     * with anything left is the current one. Study days are shared between
     * the unfinished levels by how much each holds, so working one level at
     * a time still finishes everything before the exam.
     */
    fun plan(
        examDate: LocalDate,
        remaining: List<LevelWork>,
        reviewDays: Int = DefaultReviewDays,
        most: DailyMost = DailyMost(),
        /** The study day (by the reset time) the plan is for; the calendar date when not given. */
        today: LocalDate = timeUtils.getCurrentDate()
    ): CoursePlan {
        val daysLeft = today.daysUntil(examDate).coerceAtLeast(0)
        // New material is planned to end on a fixed date, [reviewDays] before the exam. It used
        // to be worked out again each day from the days left, so the finish line kept moving
        // towards the exam and the review time was never kept.
        val finishDate = examDate.minus(reviewDays.coerceAtLeast(0), DateTimeUnit.DAY)
        val daysToFinish = today.daysUntil(finishDate)
        // Past the finish date with material left: carry on up to the exam instead.
        val behindSchedule = daysToFinish < 1 && remaining.any { !it.isEmpty }
        val studyDays = max(1, if (daysToFinish >= 1) daysToFinish else daysLeft)

        val open = remaining.filterNot { it.isEmpty }
        val current = open.firstOrNull()
        val totalWork = open.sumOf { work(it) }
        fun daysFor(level: LevelWork) = when {
            totalWork == 0L -> studyDays
            else -> max(1, (studyDays.toLong() * work(level) / totalWork).toInt())
        }
        val levelDays = current?.let(::daysFor) ?: studyDays
        // On exam day and after it, nothing new: dividing what is left by a single remaining
        // day used to hand out the whole rest of the level as new cards at once.
        val examReached = daysLeft == 0
        // A day never asks for more than a learner can take in, however late it is, nor more
        // than the learner's own daily most.
        fun perDay(left: Int, days: Int, cap: Int, own: Int?) =
            if (left <= 0) 0 else ((left + days - 1) / days).coerceAtMost(cap).coerceAtMost(own ?: Int.MAX_VALUE).coerceAtLeast(1)
        fun perDay(left: Int, most: Int, own: Int?) = if (examReached) 0 else perDay(left, levelDays, most, own)

        // Every level at these amounts: how long it takes, and whether the daily most makes it late.
        val projectedDays = open.sumOf { level -> levelDaysAt(level, daysFor(level), most) }
        val projectedFinish = today.plus(projectedDays, DateTimeUnit.DAY)

        return CoursePlan(
            daysLeft = daysLeft,
            studyDaysLeft = studyDays,
            kanjiRemaining = remaining.sumOf { it.kanji.coerceAtLeast(0) },
            vocabRemaining = remaining.sumOf { it.vocab.coerceAtLeast(0) },
            grammarRemaining = remaining.sumOf { it.grammar.coerceAtLeast(0) },
            currentLevel = current?.level ?: remaining.last().level,
            levelDaysLeft = current?.let { levelDaysAt(it, levelDays, most) } ?: levelDays,
            kanjiPerDay = perDay(current?.kanji ?: 0, MaxKanjiPerDay, most.kanji),
            vocabPerDay = perDay(current?.vocab ?: 0, MaxWordsPerDay, most.words),
            grammarPerDay = perDay(current?.grammar ?: 0, MaxGrammarPerDay, null),
            readingPerDay = perDay(current?.reading ?: 0, MaxReadingPerDay, most.reading),
            allStarted = current == null,
            examReached = examReached,
            finishDate = finishDate,
            behindSchedule = behindSchedule,
            projectedFinish = projectedFinish.takeIf { open.isNotEmpty() },
            heldByDailyMost = most.isSet && open.isNotEmpty() && projectedFinish > finishDate
        )
    }

    /** Days [level] takes when spread over [days], each kind of material held to its daily most. */
    private fun levelDaysAt(level: LevelWork, days: Int, most: DailyMost): Int {
        fun take(left: Int, cap: Int, own: Int?): Int {
            if (left <= 0) return 0
            val perDay = ((left + days - 1) / days).coerceAtMost(cap).coerceAtMost(own ?: Int.MAX_VALUE).coerceAtLeast(1)
            return (left + perDay - 1) / perDay
        }
        return maxOf(
            take(level.kanji, MaxKanjiPerDay, most.kanji), take(level.vocab, MaxWordsPerDay, most.words),
            take(level.grammar, MaxGrammarPerDay, null), take(level.reading, MaxReadingPerDay, most.reading), 1
        )
    }

    /**
     * The plan for a learner with no exam date: a fixed amount a day, one level at a time.
     * [CoursePlan.daysLeft] is how long the rest takes at that pace.
     */
    fun planOwnPace(
        remaining: List<LevelWork>,
        pace: CoursePace,
        most: DailyMost = DailyMost(),
        today: LocalDate = timeUtils.getCurrentDate()
    ): CoursePlan {
        val kanjiADay = most.kanji ?: pace.kanji
        val wordsADay = most.words ?: pace.words
        val readingADay = most.reading ?: OwnPaceReadingPerDay
        fun days(left: Int, perDay: Int) = if (left <= 0) 0 else (left + perDay - 1) / perDay
        fun levelDays(level: LevelWork) =
            maxOf(
                days(level.kanji, kanjiADay), days(level.vocab, wordsADay), days(level.grammar, pace.grammar),
                days(level.reading, readingADay)
            )

        val open = remaining.filterNot { it.isEmpty }
        val current = open.firstOrNull()
        val daysLeft = open.sumOf { levelDays(it) }
        fun perDay(left: Int, amount: Int) = if (left <= 0) 0 else minOf(left, amount)

        return CoursePlan(
            daysLeft = daysLeft,
            studyDaysLeft = daysLeft,
            kanjiRemaining = remaining.sumOf { it.kanji.coerceAtLeast(0) },
            vocabRemaining = remaining.sumOf { it.vocab.coerceAtLeast(0) },
            grammarRemaining = remaining.sumOf { it.grammar.coerceAtLeast(0) },
            currentLevel = current?.level ?: remaining.last().level,
            levelDaysLeft = current?.let { levelDays(it) } ?: 0,
            kanjiPerDay = perDay(current?.kanji ?: 0, kanjiADay),
            vocabPerDay = perDay(current?.vocab ?: 0, wordsADay),
            grammarPerDay = perDay(current?.grammar ?: 0, pace.grammar),
            readingPerDay = perDay(current?.reading ?: 0, readingADay),
            allStarted = current == null,
            finishDate = today.plus(daysLeft, DateTimeUnit.DAY),
            projectedFinish = today.plus(daysLeft, DateTimeUnit.DAY).takeIf { open.isNotEmpty() },
            ownPace = true
        )
    }

    private companion object {
        // The most new material a day, however close the exam: about 70 new items, which grow
        // to some 700 reviews a day. More than that isn't learned, only seen.
        const val MaxKanjiPerDay = 15
        const val MaxWordsPerDay = 40
        const val MaxGrammarPerDay = 6
        // Reading passages a day at the learner's own pace.
        const val OwnPaceReadingPerDay = 3
        // However close the date, no more passages a day than can be read with care.
        const val MaxReadingPerDay = 5
    }

    /** Rough effort: a kanji takes about two words' time, a grammar point about three, a passage about four. */
    private fun work(level: LevelWork): Long =
        level.kanji.coerceAtLeast(0) * 2L + level.vocab.coerceAtLeast(0) + level.grammar.coerceAtLeast(0) * 3L +
                level.reading.coerceAtLeast(0) * 4L

    /** JLPT is held on the first Sunday of July and December. */
    fun upcomingExamDates(count: Int = 4): List<LocalDate> {
        val today = timeUtils.getCurrentDate()
        return (today.year..today.year + 3)
            .flatMap { year -> listOf(Month.JULY, Month.DECEMBER).map { firstSunday(year, it) } }
            .filter { it > today.plus(7, DateTimeUnit.DAY) }
            .take(count)
    }

    /** The first sitting with about five months to prepare; a closer one is still pickable. */
    fun suggestedExamDate(dates: List<LocalDate>): LocalDate {
        val today = timeUtils.getCurrentDate()
        return dates.firstOrNull { today.daysUntil(it) >= 150 } ?: dates.first()
    }

    private fun firstSunday(year: Int, month: Month): LocalDate {
        var date = LocalDate(year, month, 1)
        while (date.dayOfWeek != DayOfWeek.SUNDAY) date = date.plus(1, DateTimeUnit.DAY)
        return date
    }

}
