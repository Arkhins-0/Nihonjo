package com.arkhins.nihonjo.core.srs

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * First word quizzes asked in a day. A word learned on a flashcard gets its first quiz once that
 * flashcard comes due, and these used to come all at once on top of the day's limit: 282 in one
 * day after a week of new words, and a whole batch the day a kanji freed the words waiting for it.
 */
const val FirstQuizzesPerDay = 40

/**
 * The study day each waiting first quiz is asked: the oldest first, [leftToday] of them today and
 * [perDay] on each day after, none before the day its flashcard comes due ([due]; a day already
 * past counts as today). Words due on the same day go by their id, so every count picks the same ones.
 */
fun paceFirstQuizzes(
    due: Map<Long, LocalDate>,
    today: LocalDate,
    leftToday: Int,
    perDay: Int = FirstQuizzesPerDay
): Map<Long, LocalDate> {
    val each = perDay.coerceAtLeast(1)
    val room = HashMap<LocalDate, Int>()
    fun roomOn(day: LocalDate): Int = room[day] ?: if (day == today) leftToday.coerceAtLeast(0) else each
    val days = LinkedHashMap<Long, LocalDate>()
    due.entries.sortedWith(compareBy({ it.value }, { it.key })).forEach { (word, dueDay) ->
        var day = if (dueDay < today) today else dueDay
        while (roomOn(day) <= 0) day = day.plus(1, DateTimeUnit.DAY)
        room[day] = roomOn(day) - 1
        days[word] = day
    }
    return days
}
