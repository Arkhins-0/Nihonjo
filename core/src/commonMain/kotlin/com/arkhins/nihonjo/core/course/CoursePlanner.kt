package com.arkhins.nihonjo.core.course

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.daysUntil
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
    fun plan(examDate: LocalDate, remaining: List<LevelWork>): CoursePlan {
        val daysLeft = timeUtils.getCurrentDate().daysUntil(examDate).coerceAtLeast(0)
        // Leave the last month for reviews and mock practice, when there is a month to spare.
        val buffer = if (daysLeft > 90) 30 else daysLeft / 4
        val studyDays = max(1, daysLeft - buffer)

        val open = remaining.filterNot { it.isEmpty }
        val current = open.firstOrNull()
        val totalWork = open.sumOf { work(it) }
        val levelDays = when {
            current == null || totalWork == 0L -> studyDays
            else -> max(1, (studyDays.toLong() * work(current) / totalWork).toInt())
        }
        // On exam day and after it, nothing new: dividing what is left by a single remaining
        // day used to hand out the whole rest of the level as new cards at once.
        val examReached = daysLeft == 0
        fun perDay(left: Int) = if (left <= 0 || examReached) 0 else (left + levelDays - 1) / levelDays

        return CoursePlan(
            daysLeft = daysLeft,
            studyDaysLeft = studyDays,
            kanjiRemaining = remaining.sumOf { it.kanji.coerceAtLeast(0) },
            vocabRemaining = remaining.sumOf { it.vocab.coerceAtLeast(0) },
            grammarRemaining = remaining.sumOf { it.grammar.coerceAtLeast(0) },
            currentLevel = current?.level ?: remaining.last().level,
            levelDaysLeft = levelDays,
            kanjiPerDay = perDay(current?.kanji ?: 0),
            vocabPerDay = perDay(current?.vocab ?: 0),
            grammarPerDay = perDay(current?.grammar ?: 0),
            allStarted = current == null,
            examReached = examReached
        )
    }

    /** Rough effort: a kanji takes about two words' time, a grammar point about three. */
    private fun work(level: LevelWork): Long =
        level.kanji.coerceAtLeast(0) * 2L + level.vocab.coerceAtLeast(0) + level.grammar.coerceAtLeast(0) * 3L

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
