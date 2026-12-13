package com.arkhins.nihonjo.core.srs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import com.arkhins.nihonjo.core.course.otherStudyDates
import com.arkhins.nihonjo.core.course.studyDate
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import com.arkhins.nihonjo.core.user_data.database.StreakData
import com.arkhins.nihonjo.core.user_data.database.currentStreak
import com.arkhins.nihonjo.core.user_data.database.withDays
import com.arkhins.nihonjo.core.user_data.database.withRestDays
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract

/** One study day in the history: its reviews and the time they took. */
data class ArchiveDay(val reviews: Int, val millis: Long) {
    val minutes: Int get() = ((millis + 30_000) / 60_000).toInt()
}

/** One month in the history. */
data class ArchiveMonth(val year: Int, val month: Int, val reviews: Int, val millis: Long, val days: Int) {
    val minutes: Int get() = ((millis + 30_000) / 60_000).toInt()
}

/** What a milestone counts. */
enum class MilestoneKind(val noun: String, val japanese: String) {
    Kanji("kanji", "字"),
    Words("words", "語"),
    Grammar("grammar points", "法"),
    Reviews("reviews", "復"),
    Days("days studied", "日")
}

/** A count reached ([reachedOn] set) or the next one ahead, with how far along [current] is. */
data class ArchiveMilestone(val kind: MilestoneKind, val target: Int, val reachedOn: LocalDate?, val current: Int)

/** A day or a week that stands out, with its figure. */
data class ArchiveRecord(val date: LocalDate, val value: Int)

data class ProgressArchiveData(
    val today: LocalDate,
    /** The first day anything was studied, or null before the first review. */
    val firstDay: LocalDate?,
    /** Days with reviews. */
    val days: Map<LocalDate, ArchiveDay>,
    /** Days studied in any way: reviews, listening, a test or reading. */
    val studiedDays: Set<LocalDate>,
    val totalReviews: Int,
    val totalMillis: Long,
    val started: Map<ChartPart, Int>,
    val currentStreak: Int,
    val longestStreak: StreakData?,
    val bestDay: ArchiveRecord?,
    /** The most minutes in one day. */
    val longestDay: ArchiveRecord?,
    /** The best week, by the Monday it starts on. */
    val bestWeek: ArchiveRecord?,
    /** Newest first. */
    val months: List<ArchiveMonth>,
    /** Reached ones, newest first. */
    val milestones: List<ArchiveMilestone>,
    /** The next milestone of each kind. */
    val nextMilestones: List<ArchiveMilestone>
) {
    val totalMinutes: Int get() = ((totalMillis + 30_000) / 60_000).toInt()
}

/**
 * Everything studied since the first day, for You > Your history: built from the review history
 * and the other study days already kept on the device (and in its backups). Nothing new is stored.
 */
class ProgressArchive(
    private val reviewHistory: ReviewHistoryRepository,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val timeUtils: TimeUtils
) {

    suspend fun load(): ProgressArchiveData = withContext(Dispatchers.IO) {
        val now = timeUtils.now()
        val resetTime = appPreferences.dailyResetTime.get()
        val today = now.studyDate(resetTime)
        val reviews = reviewHistory.getReviews(Instant.fromEpochMilliseconds(0), now).sortedBy { it.timestamp }
        val other = appPreferences.otherStudyDates()

        // Each review's study day, so a late session belongs to the day it started in.
        val reviewDays = reviews.map { it.timestamp.studyDate(resetTime) }
        val days = HashMap<LocalDate, ArchiveDay>()
        reviews.forEachIndexed { i, review ->
            val day = reviewDays[i]
            val millis = review.duration.coerceAtMost(ProgressCharts.ReviewTimeLimit).inWholeMilliseconds
            val old = days[day]
            days[day] = ArchiveDay((old?.reviews ?: 0) + 1, (old?.millis ?: 0) + millis)
        }
        val studiedDays = days.keys + other
        val firstDay = studiedDays.minOrNull()

        // When each item was first met, per part.
        val firstMet = HashMap<Pair<ChartPart, String>, LocalDate>()
        reviews.forEachIndexed { i, review ->
            val part = ChartPart.of(review.practiceType) ?: return@forEachIndexed
            firstMet.getOrPut(part to review.key) { reviewDays[i] }
        }
        val startDates = ChartPart.entries.associateWith { part ->
            firstMet.filterKeys { it.first == part }.values.sorted()
        }

        val streaks = reviewHistory.getStreaks(resetTime).withDays(other).withRestDays(today)

        val bestDay = days.maxByOrNull { it.value.reviews }?.let { ArchiveRecord(it.key, it.value.reviews) }
        val longestDay = days.maxByOrNull { it.value.millis }?.let { ArchiveRecord(it.key, it.value.minutes) }
        val bestWeek = days.entries
            .groupBy { it.key.minus(it.key.dayOfWeek.ordinal, DateTimeUnit.DAY) }
            .mapValues { (_, list) -> list.sumOf { it.value.reviews } }
            .maxByOrNull { it.value }
            ?.let { ArchiveRecord(it.key, it.value) }

        val months = studiedDays
            .groupBy { it.year to it.monthNumber }
            .map { (key, list) ->
                val inMonth = list.mapNotNull { days[it] }
                ArchiveMonth(
                    year = key.first,
                    month = key.second,
                    reviews = inMonth.sumOf { it.reviews },
                    millis = inMonth.sumOf { it.millis },
                    days = list.size
                )
            }
            .sortedWith(compareByDescending<ArchiveMonth> { it.year }.thenByDescending { it.month })

        // Milestones: the day the n-th item, review or study day was reached.
        val sortedStudied = studiedDays.sorted()
        val counted: Map<MilestoneKind, List<LocalDate>> = mapOf(
            MilestoneKind.Kanji to startDates.getValue(ChartPart.Kanji),
            MilestoneKind.Words to startDates.getValue(ChartPart.Words),
            MilestoneKind.Grammar to startDates.getValue(ChartPart.Grammar),
            MilestoneKind.Reviews to reviewDays,
            MilestoneKind.Days to sortedStudied
        )
        val reached = mutableListOf<ArchiveMilestone>()
        val next = mutableListOf<ArchiveMilestone>()
        counted.forEach { (kind, dates) ->
            Targets.getValue(kind).forEach { target ->
                if (dates.size >= target) {
                    reached += ArchiveMilestone(kind, target, dates[target - 1], dates.size)
                }
            }
            Targets.getValue(kind).firstOrNull { it > dates.size }?.let { target ->
                next += ArchiveMilestone(kind, target, null, dates.size)
            }
        }

        ProgressArchiveData(
            today = today,
            firstDay = firstDay,
            days = days,
            studiedDays = studiedDays,
            totalReviews = reviews.size,
            totalMillis = days.values.sumOf { it.millis },
            started = startDates.mapValues { it.value.size },
            currentStreak = streaks.currentStreak(today),
            longestStreak = streaks.maxByOrNull { it.length },
            bestDay = bestDay,
            longestDay = longestDay,
            bestWeek = bestWeek,
            months = months,
            milestones = reached.sortedWith(
                compareByDescending<ArchiveMilestone> { it.reachedOn }.thenByDescending { it.target }
            ),
            nextMilestones = next
        )
    }

    companion object {
        private val Targets: Map<MilestoneKind, List<Int>> = mapOf(
            MilestoneKind.Kanji to listOf(10, 50, 100, 250, 500, 1000, 1500, 2000),
            MilestoneKind.Words to listOf(50, 100, 250, 500, 1000, 2000, 4000, 6000, 8000),
            MilestoneKind.Grammar to listOf(10, 25, 50, 100, 200, 300, 400),
            MilestoneKind.Reviews to listOf(100, 500, 1000, 5000, 10000, 25000, 50000, 100000),
            MilestoneKind.Days to listOf(7, 30, 50, 100, 200, 365, 500, 1000)
        )
    }

}
