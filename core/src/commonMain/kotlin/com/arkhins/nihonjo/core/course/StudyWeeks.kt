package com.arkhins.nihonjo.core.course

import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** One study week, Monday to Sunday, and the reviews done in it. */
data class StudyWeek(val start: LocalDate, val reviews: Int)

/** The last weeks of study, oldest first; the last one is this week. */
data class StudyWeeks(val weeks: List<StudyWeek>) {

    val thisWeek: StudyWeek get() = weeks.last()

    /** The best week before this one, if any week had reviews. */
    val previousBest: StudyWeek?
        get() = weeks.dropLast(1).filter { it.reviews > 0 }.maxByOrNull { it.reviews }

    /** This week beats every earlier week (a first week of study doesn't count as a record). */
    val isPersonalBest: Boolean
        get() = previousBest.let { best -> best != null && thisWeek.reviews > best.reviews }

    /** The highest week, this one included, for scaling bars. */
    val top: Int get() = weeks.maxOf { it.reviews }

    companion object {

        /**
         * Counts [timestamps] into the [count] weeks up to the week of [today]. A study day starts at
         * [resetTime], so a review just after midnight still counts for the day before, as streaks do.
         */
        fun of(
            timestamps: List<Instant>,
            today: LocalDate,
            resetTime: LocalTime,
            zone: TimeZone,
            count: Int = WeeksShown
        ): StudyWeeks {
            val thisMonday = today.studyWeekStart()
            val starts = (count - 1 downTo 0).map { thisMonday.minus(it * 7, DateTimeUnit.DAY) }
            val byWeek = timestamps.groupingBy { studyDate(it, resetTime, zone).studyWeekStart() }.eachCount()
            return StudyWeeks(starts.map { StudyWeek(it, byWeek[it] ?: 0) })
        }

        fun studyDate(instant: Instant, resetTime: LocalTime, zone: TimeZone): LocalDate {
            val local = instant.toLocalDateTime(zone)
            return if (local.time < resetTime) local.date.minus(1, DateTimeUnit.DAY) else local.date
        }

        const val WeeksShown = 52
    }
}

/** The Monday that starts this date's week. */
fun LocalDate.studyWeekStart(): LocalDate = minus(dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)

/** Loads [StudyWeeks] from the review history. */
class StudyWeeksLoader(
    private val reviewHistory: ReviewHistoryRepository,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val timeUtils: TimeUtils
) {

    suspend fun load(): StudyWeeks {
        val zone = TimeZone.currentSystemDefault()
        val resetTime = appPreferences.dailyResetTime.get()
        val today = StudyWeeks.studyDate(timeUtils.now(), resetTime, zone)
        val from = today.studyWeekStart()
            .minus((StudyWeeks.WeeksShown - 1) * 7, DateTimeUnit.DAY)
            .atStartOfDayIn(zone)
        val reviews = reviewHistory.getReviews(from, timeUtils.now().plus(1, DateTimeUnit.DAY, zone))
        return StudyWeeks.of(reviews.map { it.timestamp }, today, resetTime, zone)
    }
}
