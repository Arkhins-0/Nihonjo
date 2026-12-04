package com.arkhins.nihonjo.core.course

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract

/**
 * The study day this moment belongs to. Before the daily reset time (You > Daily reset time)
 * it is still the day before: the same rule the kanji and word decks use, so grammar,
 * reading and "Study more" roll over together with them instead of at midnight.
 */
fun Instant.studyDate(resetTime: LocalTime, timeZone: TimeZone = TimeZone.currentSystemDefault()): LocalDate {
    val local = toLocalDateTime(timeZone)
    return if (local.time < resetTime) local.date.minus(1, DateTimeUnit.DAY) else local.date
}

/** Today's study day, by the user's reset time. */
suspend fun currentStudyDate(appPreferences: PreferencesContract.AppPreferences, timeUtils: TimeUtils): LocalDate =
    timeUtils.now().studyDate(appPreferences.dailyResetTime.get())

/** How many of the other study days are kept: well over a year, for the longest streak. */
private const val KeptStudyDays = 800

/**
 * Notes today as studied: listening, a test and reading keep the streak going as card
 * reviews do. Once a day is enough.
 */
suspend fun PreferencesContract.AppPreferences.markStudiedToday() {
    val today = kotlinx.datetime.Clock.System.now().studyDate(dailyResetTime.get()).toString()
    val days = otherStudyDays.get()
    if (today !in days) otherStudyDays.set((days + today).takeLast(KeptStudyDays))
}

/** The days studied without card reviews. */
suspend fun PreferencesContract.AppPreferences.otherStudyDates(): List<LocalDate> =
    otherStudyDays.get().mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
