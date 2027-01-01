package com.arkhins.nihonjo.core.srs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.core.srs.fsrs.retrievability
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import com.arkhins.nihonjo.core.course.studyDate

/** The kinds of card the charts tell apart. */
enum class ChartPart(val label: String, val japanese: String) {
    Kanji("Kanji", "漢字"),
    Words("Words", "語彙"),
    Grammar("Grammar", "文法");

    companion object {
        fun of(practiceType: Long): ChartPart? = when (practiceType) {
            SrsPracticeType.LetterWriting.value, SrsPracticeType.LetterReading.value -> Kanji
            SrsPracticeType.VocabFlashcard.value, SrsPracticeType.VocabReadingPicker.value,
            SrsPracticeType.VocabWriting.value -> Words
            SrsPracticeType.Grammar.value -> Grammar
            else -> null
        }
    }
}

/** How firmly an item is held: the chance it is still remembered a month from now without reviews. */
enum class MemoryBand(val label: String, val detail: String) {
    Strong("Strong", "90 % or more"),
    Good("Good", "75 to 89 %"),
    Fading("Fading", "50 to 74 %"),
    Weak("Weak", "under 50 %");

    companion object {
        fun of(percent: Int): MemoryBand = when {
            percent >= 90 -> Strong
            percent >= 75 -> Good
            percent >= 50 -> Fading
            else -> Weak
        }
    }
}

/** One axis of the strength chart: 0 to 100, or null when there is nothing to measure yet. */
data class PartStrength(val label: String, val japanese: String, val percent: Int?, val from: String)

/** One finished test on the score chart. */
data class ExamPoint(val date: LocalDate, val percent: Int, val passed: Boolean, val levelLabel: String)

data class ProgressChartsData(
    /** Items still reviewed (a kanji, a word) in each band, for each part. Grammar is never reviewed, so it has none. */
    val memory: Map<ChartPart, Map<MemoryBand, Int>>,
    /** Each item's part and percent held in a month, the weakest first: one dot each on the memory field. */
    val memoryItems: List<Pair<ChartPart, Int>>,
    /** The forgetting curve per part: see [MemoryReport.curve]. */
    val memoryCurve: Map<ChartPart, List<Int>>,
    val strength: List<PartStrength>,
    /** The days on the growth chart: from just before the first study day (at most [GrowthDays] back) to today. */
    val growth: List<LocalDate>,
    /** Items started up to each of [growth]'s days, per part. */
    val growthByPart: Map<ChartPart, List<Int>>,
    /** Reviews on each weekday, Monday first, over the last [HabitDays] days. */
    val weekdays: List<Int>,
    /** Minutes studied on each of the last [StudyTimeDays] study days, oldest first, today last. */
    val studyMinutes: List<Int>,
    /** Reviews due on each of the next [AheadDays] days, today first (anything overdue counts as today), per part. */
    val upcoming: Map<ChartPart, List<Int>>,
    val exams: List<ExamPoint>
) {
    val memoryTotal: Int get() = memory.values.sumOf { it.values.sum() }
}

/**
 * The whole record for the Charts page, kept per study day so any range can be cut from it. Days
 * with nothing on them are simply missing from the maps.
 */
data class ChartTimeline(
    val today: LocalDate,
    /** The first day with a review, or null before the first one. */
    val firstDay: LocalDate?,
    /** The last day a review is due: today or later. */
    val lastDueDay: LocalDate,
    /** Reviews on each day. */
    val reviews: Map<LocalDate, Int>,
    /** Study time on each day, each review counted up to a minute. */
    val millis: Map<LocalDate, Long>,
    /** Items first reviewed on each day, per part. */
    val started: Map<ChartPart, Map<LocalDate, Int>>,
    /** Reviews due on each day from today on, per part. */
    val due: Map<ChartPart, Map<LocalDate, Int>>
)

/**
 * Works out the Progress tab's charts from the cards, the review history and the tests. Every
 * number comes from what is already kept on the device; nothing new is stored.
 */
class ProgressCharts(
    private val studyMemory: StudyMemory,
    private val srsCardRepository: SrsCardRepository,
    private val reviewHistory: ReviewHistoryRepository,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val timeUtils: TimeUtils
) {

    suspend fun load(): ProgressChartsData = withContext(Dispatchers.IO) {
        val now = timeUtils.now()
        val zone = TimeZone.currentSystemDefault()
        // Days are study days, by the reset time, as everywhere else in the app.
        val resetTime = appPreferences.dailyResetTime.get()
        val today = now.studyDate(resetTime, zone)

        // Memory: how likely each item is to be remembered a month from now with no more reviews. Measured
        // now it would always read about 90 %, because reviews are scheduled to keep it there; a month out
        // tells a word met last week from one that has settled. An item with several cards (reading and
        // writing) is as strong as its weakest one. Only cards still reviewed count: a card left
        // behind (grammar, a word's flashcard once its quiz took over) fades without telling anything.
        // The Memory page reads the very same list (StudyMemory.memoryReport), so the counts agree.
        val settings = appPreferences.courseSettings.get()
        val cards = srsCardRepository.getAll().reviewed(settings)
        val report = studyMemory.memoryReport()
        val memory = ChartPart.entries.associateWith { part ->
            val bands = report.items.filter { it.part == part }.groupingBy { it.band }.eachCount()
            MemoryBand.entries.associateWith { bands[it] ?: 0 }
        }
        val memoryPercent = ChartPart.entries.associateWith { part ->
            report.items.filter { it.part == part }.map { it.percent }
                .takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        }

        // The tests: each part's average over the last few tests that had it.
        val attempts = appPreferences.examHistory.get().attempts
        fun testPercent(section: ExamSection): Int? = attempts
            .mapNotNull { attempt -> attempt.sections.firstOrNull { it.section == section && it.total > 0 } }
            .take(RecentTests)
            .takeIf { it.isNotEmpty() }
            ?.let { scores -> scores.sumOf { it.correct } * 100 / scores.sumOf { it.total } }

        // Words blend what the cards say with the test's vocabulary section. Grammar is learned once
        // and never reviewed, so its strength is the tests' grammar section alone.
        fun blend(vararg parts: Int?): Int? = parts.filterNotNull().takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        val strength = listOf(
            PartStrength("Kanji", "漢字", memoryPercent[ChartPart.Kanji], "memory"),
            PartStrength(
                "Words", "語彙",
                blend(memoryPercent[ChartPart.Words], testPercent(ExamSection.Vocabulary)),
                "memory and tests"
            ),
            PartStrength("Grammar", "文法", testPercent(ExamSection.Grammar), "tests"),
            PartStrength("Reading", "読解", testPercent(ExamSection.Reading), "tests"),
            PartStrength("Listening", "聴解", testPercent(ExamSection.Listening), "tests")
        )

        // Growth: when each item was first reviewed, counted up to each of the last days.
        val all = reviewHistory.getReviews(Instant.fromEpochMilliseconds(0), now)
        val firstDay = all
            .mapNotNull { review -> ChartPart.of(review.practiceType)?.let { (it to review.key) to review.timestamp } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, times) -> times.min().studyDate(resetTime, zone) }
        // Start the day before the first study day, so the line rises from nothing, but show at least two weeks.
        val firstStudy = firstDay.values.minOrNull()
        val span = firstStudy?.let { (today.toEpochDays() - it.toEpochDays() + 1).coerceAtLeast(MinGrowthDays - 1) }
            ?: (MinGrowthDays - 1)
        val days = (span.coerceAtMost(GrowthDays - 1) downTo 0).map { today.minus(it, DateTimeUnit.DAY) }
        val growthByPart = ChartPart.entries.associateWith { part ->
            val starts = firstDay.filterKeys { it.first == part }.values.sorted()
            days.map { day -> starts.count { it <= day } }
        }

        // Habits over the last weeks.
        val since = today.minus(HabitDays - 1, DateTimeUnit.DAY)
        val recent = all.filter { it.timestamp.studyDate(resetTime, zone) >= since }
        val weekdays = IntArray(7)
        recent.forEach { review ->
            weekdays[review.timestamp.studyDate(resetTime, zone).dayOfWeek.ordinalFromMonday()]++
        }

        // Study time: each review counted up to a minute (a card left open does not count as study), by
        // study day, so a late night session belongs to the day it started in.
        val studyToday = today
        val millis = LongArray(StudyTimeDays)
        all.forEach { review ->
            val offset = studyToday.toEpochDays() - review.timestamp.studyDate(resetTime).toEpochDays()
            if (offset in 0 until StudyTimeDays) {
                millis[StudyTimeDays - 1 - offset] += review.duration.coerceAtMost(ReviewTimeLimit).inWholeMilliseconds
            }
        }
        val studyMinutes = millis.map { ((it + 30_000) / 60_000).toInt() }

        // Coming up: when each card still reviewed is next due, by study day, from today.
        val dueDays = cards.entries.mapNotNull { (key, card) ->
            val part = ChartPart.of(key.practiceType) ?: return@mapNotNull null
            val due = card.expectedReview ?: return@mapNotNull null
            val offset = (due.studyDate(resetTime).toEpochDays() - studyToday.toEpochDays()).coerceAtLeast(0)
            if (offset >= AheadDays) null else part to offset
        }
        val upcoming = ChartPart.entries.associateWith { part ->
            val counts = IntArray(AheadDays)
            dueDays.forEach { (p, offset) -> if (p == part) counts[offset]++ }
            counts.toList()
        }

        val exams = attempts.take(MaxExamPoints).reversed().map { attempt ->
            ExamPoint(
                date = Instant.fromEpochMilliseconds(attempt.finishedAt).toLocalDateTime(zone).date,
                percent = attempt.percent,
                passed = attempt.passed,
                levelLabel = "N${attempt.levelNumber}"
            )
        }

        ProgressChartsData(
            memory = memory,
            memoryItems = report.items.map { it.part to it.percent },
            memoryCurve = report.curve,
            strength = strength,
            growth = days,
            growthByPart = growthByPart,
            weekdays = weekdays.toList(),
            studyMinutes = studyMinutes,
            upcoming = upcoming,
            exams = exams
        )
    }

    /**
     * The whole record, day by day, for the Charts page: no fixed window, so any range can be cut from it
     * without reading the database again. The review history is read from the very start, and days are
     * study days by the reset time, exactly as in [load].
     */
    suspend fun loadTimeline(): ChartTimeline = withContext(Dispatchers.IO) {
        val now = timeUtils.now()
        val zone = TimeZone.currentSystemDefault()
        val resetTime = appPreferences.dailyResetTime.get()
        val today = now.studyDate(resetTime, zone)

        val all = reviewHistory.getReviews(Instant.fromEpochMilliseconds(0), now)
        val reviews = HashMap<LocalDate, Int>()
        val millis = HashMap<LocalDate, Long>()
        val firstMet = HashMap<Pair<ChartPart, String>, LocalDate>()
        // Oldest first, so the first time an item shows up is the day it was started.
        all.sortedBy { it.timestamp }.forEach { review ->
            val day = review.timestamp.studyDate(resetTime, zone)
            reviews[day] = (reviews[day] ?: 0) + 1
            millis[day] = (millis[day] ?: 0L) + review.duration.coerceAtMost(ReviewTimeLimit).inWholeMilliseconds
            ChartPart.of(review.practiceType)?.let { part -> firstMet.getOrPut(part to review.key) { day } }
        }
        val started = ChartPart.entries.associateWith { part ->
            val perDay = HashMap<LocalDate, Int>()
            firstMet.forEach { (key, day) -> if (key.first == part) perDay[day] = (perDay[day] ?: 0) + 1 }
            perDay
        }

        // Coming up: every card still reviewed, on the study day it is next due (overdue counts as today).
        val cards = srsCardRepository.getAll().reviewed(appPreferences.courseSettings.get())
        val due = ChartPart.entries.associateWith { HashMap<LocalDate, Int>() }
        var lastDue = today
        cards.entries.forEach { (key, card) ->
            val part = ChartPart.of(key.practiceType) ?: return@forEach
            val expected = card.expectedReview ?: return@forEach
            val day = expected.studyDate(resetTime, zone).let { if (it < today) today else it }
            val perDay = due.getValue(part)
            perDay[day] = (perDay[day] ?: 0) + 1
            if (day > lastDue) lastDue = day
        }

        ChartTimeline(
            today = today,
            firstDay = reviews.keys.minOrNull(),
            lastDueDay = lastDue,
            reviews = reviews,
            millis = millis,
            started = started,
            due = due
        )
    }

    private fun DayOfWeek.ordinalFromMonday(): Int = ordinal // kotlinx DayOfWeek starts on Monday

    companion object {
        const val GrowthDays = 60
        const val MinGrowthDays = 14
        const val MemoryHorizonDays = StudyMemory.MemoryHorizonDays
        const val AheadDays = 14
        const val HabitDays = 90
        const val StudyTimeDays = 14
        /** The most one review counts for in study time, as on the Today figures. */
        val ReviewTimeLimit = 1.minutes
        const val RecentTests = 5
        const val MaxExamPoints = 20
    }

}
