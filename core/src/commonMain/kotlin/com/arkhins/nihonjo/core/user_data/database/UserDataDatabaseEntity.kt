package com.arkhins.nihonjo.core.user_data.database

import kotlinx.datetime.plus
import app.cash.sqldelight.db.SqlDriver
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import com.arkhins.nihonjo.core.file.PlatformFile
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.user_data.db.UserDataDatabase
import kotlin.time.Duration


data class DatabaseConnection(
    val sqlDriver: SqlDriver,
    val database: UserDataDatabase
) {
    fun closeConnection() = sqlDriver.close()
}

sealed interface DatabaseMigrationState {
    data object Idle : DatabaseMigrationState

    data class Running(
        val message: String,
        val progress: Progress? = null
    ) : DatabaseMigrationState {
        data class Progress(val current: Int, val total: Int)
    }
}

class UserDatabaseInfo(
    val version: Long,
    val file: PlatformFile
)


data class LetterDeck(
    val id: Long,
    val name: String,
    val position: Int,
)

data class CharacterStudyProgress(
    val character: String,
    val practiceType: LetterPracticeType,
    val lastReviewTime: Instant,
    val repeats: Int,
    val lapses: Int,
)


data class VocabDeck(
    val id: Long,
    val title: String,
    val position: Int
)

data class VocabCardData(
    val kanjiReading: String?,
    val kanaReading: String,
    val meaning: String?,
    val dictionaryId: Long?
)

data class SavedVocabCard(
    val cardId: Long,
    val deckId: Long,
    val data: VocabCardData
)


data class ReviewHistoryItem(
    val key: String,
    val practiceType: Long,
    val timestamp: Instant,
    val duration: Duration,
    val grade: Int,
    val mistakes: Int,
    val deckId: Long,
)

data class ReviewHistoryStatItem(
    val key: String,
    val practiceTypeToDataMap: Map<Long, PracticeTypeData>
) {
    data class PracticeTypeData(val firstReview: Instant, val lastReview: Instant)
}

class StreakData(
    val start: LocalDate,
    val end: LocalDate,
    val length: Int
)

/** These streaks with [days] studied otherwise added: the runs of days are made again over both. */
fun List<StreakData>.withDays(days: Collection<LocalDate>): List<StreakData> {
    if (days.isEmpty()) return this
    val all = HashSet<LocalDate>(days)
    forEach { streak ->
        var day = streak.start
        while (day <= streak.end) {
            all += day
            day = day.plus(1, DateTimeUnit.DAY)
        }
    }
    val runs = mutableListOf<StreakData>()
    all.sorted().forEach { day ->
        val last = runs.lastOrNull()
        if (last != null && last.end.plus(1, DateTimeUnit.DAY) == day) {
            runs[runs.lastIndex] = StreakData(last.start, day, last.length + 1)
        } else {
            runs += StreakData(day, day, 1)
        }
    }
    return runs
}

/** How often a missed day can be a rest day: once in this many days. */
private const val RestDayEvery = 7

/**
 * These streaks with rest days: one missed day between two study days, at most once a week,
 * doesn't break a streak (the rest day itself isn't counted). A broken streak makes people give
 * up more than a kept one helps them (Silverman and Barasch, 2023), and one that can be kept
 * through a bad day is given up less. If the last study day was the day before yesterday and a
 * rest day is free, yesterday is the rest day and the streak is still alive on [today].
 */
fun List<StreakData>.withRestDays(today: LocalDate): List<StreakData> {
    if (isEmpty()) return this
    val runs = mutableListOf<StreakData>()
    var lastRest: LocalDate? = null
    fun restFree(day: LocalDate) = lastRest?.let { it.plus(RestDayEvery, DateTimeUnit.DAY) <= day } ?: true
    sortedBy { it.start }.forEach { run ->
        val last = runs.lastOrNull()
        val gap = last?.end?.plus(1, DateTimeUnit.DAY)
        if (last != null && gap != null && gap.plus(1, DateTimeUnit.DAY) == run.start && restFree(gap)) {
            runs[runs.lastIndex] = StreakData(last.start, run.end, last.length + run.length)
            lastRest = gap
        } else {
            runs += run
        }
    }
    val last = runs.last()
    val yesterday = today.minus(1, DateTimeUnit.DAY)
    if (last.end.plus(1, DateTimeUnit.DAY) == yesterday && restFree(yesterday)) {
        runs[runs.lastIndex] = StreakData(last.start, yesterday, last.length)
    }
    return runs
}

/** The streak still running on [today]: it is alive if the last study day was today or yesterday. */
fun List<StreakData>.currentStreak(today: LocalDate): Int {
    val yesterday = today.minus(1, DateTimeUnit.DAY)
    return filter { it.end == today || it.end == yesterday }.maxOfOrNull { it.length } ?: 0
}

