package com.arkhins.nihonjo.widget

import android.content.Context
import android.os.SystemClock
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.data.ReadingType
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.TodaySummary
import com.arkhins.nihonjo.core.course.currentStudyDate
import com.arkhins.nihonjo.core.course.loadTodaySummary
import com.arkhins.nihonjo.core.course.otherStudyDates
import com.arkhins.nihonjo.core.course.toTodaySummary
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.srs.VocabSrsManager
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import com.arkhins.nihonjo.core.user_data.database.currentStreak
import com.arkhins.nihonjo.core.user_data.database.withDays
import com.arkhins.nihonjo.core.user_data.database.withRestDays
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract

/** Everything the home-screen widgets show, read once for all of them. */
data class WidgetData(
    val kanji: KanjiOfTheDay?,
    val word: WordOfTheDay?,
    val kanjiDue: Int,
    val wordsDue: Int,
    /** Kana reviews, while the course teaches kana; 0 otherwise. */
    val kanaDue: Int,
    val streak: Int,
    /** The last seven study days, oldest first, today last: whether each was studied. */
    val lastWeek: List<Boolean>,
    val today: TodaySummary
) {

    /** A kanji of the learner's level for the day. */
    data class KanjiOfTheDay(
        val kanji: String,
        /** The first on and kun reading, "ニチ · ひ". */
        val readings: String,
        val meaning: String,
        /** "N5". */
        val level: String
    )

    /** The dictionary's word of the day, short enough for the home screen. */
    data class WordOfTheDay(
        val written: String,
        /** The kana, when the word is written with kanji; null when it is kana already. */
        val reading: String?,
        val meaning: String
    )

    val reviewsDue: Int get() = kanjiDue + wordsDue + kanaDue

    /** How much of today's parts is done, 0 to 1. */
    val todayDone: Float
        get() = today.parts.size.takeIf { it > 0 }
            ?.let { (it - today.partsLeft.size).toFloat() / it } ?: 1f
}

/**
 * Reads [WidgetData] the way the app counts it, for every widget at once: the due cards and the
 * Today parts are the Study tab's (course and your own decks; without a course, the decks'), the
 * streak is the Progress screen's, and the word is the Search tab's word of the day. A read is
 * kept a few seconds, so the widgets redrawn together share it instead of each working out the
 * whole day again.
 */
object WidgetDataLoader : KoinComponent {

    private const val KeptMillis = 15_000L

    private val mutex = Mutex()
    private var cached: WidgetData? = null
    private var cachedAt = 0L

    /** Null when the data can't be read yet (first launch, database still being prepared). */
    suspend fun load(): WidgetData? = mutex.withLock {
        val now = SystemClock.elapsedRealtime()
        cached?.takeIf { now - cachedAt < KeptMillis }?.let { return@withLock it }
        runCatching { read() }
            .onFailure { Logger.d("Widgets could not load: $it") }
            .getOrNull()
            ?.also { cached = it; cachedAt = now }
    }

    /** Forgets the last read, so the next redraw shows what was just studied. */
    suspend fun invalidate() = mutex.withLock { cached = null }

    private suspend fun read(): WidgetData {
        val courseManager = get<CourseManager>()
        val letterSrsManager = get<LetterSrsManager>()
        val vocabSrsManager = get<VocabSrsManager>()
        val appPreferences = get<PreferencesContract.AppPreferences>()
        val timeUtils = get<TimeUtils>()
        val appDataRepository = get<AppDataRepository>()

        val dashboard = courseManager.dashboard()
        val kanjiDue: Int
        val wordsDue: Int
        val kanaDue: Int
        if (dashboard != null) {
            kanjiDue = dashboard.kanjiRecognition.due.size +
                    (dashboard.kanjiWriting?.due?.size ?: 0) +
                    (dashboard.ownKanji?.due?.size ?: 0)
            // Word reviews are in the word quiz; vocab.due holds only words taught again with their kanji.
            wordsDue = dashboard.vocab.due.size + dashboard.vocabReview.due.size + (dashboard.ownVocab?.due?.size ?: 0)
            kanaDue = (dashboard.kana?.due?.size ?: 0) + (dashboard.kanaReview?.due?.size ?: 0)
        } else {
            kanjiDue = letterSrsManager.getDecks().dailyProgress.totalLeftover.due
            wordsDue = vocabSrsManager.getDecks().dailyProgress.totalLeftover.due
            kanaDue = 0
        }
        val today = dashboard?.toTodaySummary() ?: loadTodaySummary(courseManager, letterSrsManager, vocabSrsManager)

        // The streak as the Progress screen and the Study tab work it out.
        val studyDay = currentStudyDate(appPreferences, timeUtils)
        val studied = get<ReviewHistoryRepository>().getStreaks(appPreferences.dailyResetTime.get())
            .withDays(appPreferences.otherStudyDates())
        val streak = studied.withRestDays(studyDay).currentStreak(studyDay)
        val lastWeek = (6 downTo 0).map { back ->
            val day = studyDay.minus(back, DateTimeUnit.DAY)
            studied.any { day >= it.start && day <= it.end }
        }

        // The same day number the dictionary uses, so the word matches the Search tab's.
        val dayNumber = Clock.System.todayIn(TimeZone.currentSystemDefault()).toEpochDays().toLong()
        val word = runCatching { appDataRepository.getWordOfTheDay(dayNumber) }
            .onFailure { Logger.d("Widgets have no word of the day: $it") }
            .getOrNull()
            ?.let {
                val reading = it.word.reading
                WidgetData.WordOfTheDay(
                    written = reading.kanjiReading ?: reading.kanaReading,
                    reading = reading.kanaReading.takeIf { reading.kanjiReading != null },
                    meaning = it.meaning
                )
            }

        val level = dashboard?.currentLevel ?: JlptLevel.N5
        val kanji = runCatching { kanjiOfTheDay(appDataRepository, level, dayNumber) }
            .onFailure { Logger.d("Widgets have no kanji of the day: $it") }
            .getOrNull()

        return WidgetData(
            kanji = kanji,
            word = word,
            kanjiDue = kanjiDue,
            wordsDue = wordsDue,
            kanaDue = kanaDue,
            streak = streak,
            lastWeek = lastWeek,
            today = today
        )
    }

    /** One kanji of [level] a day, stepped through the level as the word of the day steps through its list. */
    private suspend fun kanjiOfTheDay(
        appDataRepository: AppDataRepository,
        level: JlptLevel,
        dayNumber: Long
    ): WidgetData.KanjiOfTheDay? {
        val all = appDataRepository.getKanjiForClassification(level.dbValue).sorted()
        if (all.isEmpty()) return null
        val count = all.size.toLong()
        val kanji = all[(((dayNumber * 7919L) % count + count) % count).toInt()]
        val readings = appDataRepository.getReadings(kanji)
        val on = readings.entries.firstOrNull { it.value == ReadingType.ON }?.key
        val kun = readings.entries.firstOrNull { it.value == ReadingType.KUN }?.key
        return WidgetData.KanjiOfTheDay(
            kanji = kanji,
            readings = listOfNotNull(on, kun).joinToString(" · "),
            meaning = appDataRepository.getMeanings(kanji).take(2).joinToString(", "),
            level = level.label
        )
    }
}

/** Redraws every home-screen widget with fresh data. */
suspend fun updateAllWidgets(context: Context) {
    WidgetDataLoader.invalidate()
    listOf(
        KanjiOfTheDayWidget(),
        WordOfTheDayWidget(),
        ReviewsWidget(),
        StreakWidget(),
        TodayWidget(),
        StudyWidget()
    ).forEach { widget ->
        runCatching { widget.updateAll(context) }
            .onFailure { Logger.d("${widget::class.simpleName} refresh failed: $it") }
    }
}
