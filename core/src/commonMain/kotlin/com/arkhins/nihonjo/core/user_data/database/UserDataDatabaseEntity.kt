package com.arkhins.nihonjo.core.user_data.database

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

/** The streak still running on [today]: it is alive if the last study day was today or yesterday. */
fun List<StreakData>.currentStreak(today: LocalDate): Int {
    val yesterday = today.minus(1, DateTimeUnit.DAY)
    return filter { it.end == today || it.end == yesterday }.maxOfOrNull { it.length } ?: 0
}

