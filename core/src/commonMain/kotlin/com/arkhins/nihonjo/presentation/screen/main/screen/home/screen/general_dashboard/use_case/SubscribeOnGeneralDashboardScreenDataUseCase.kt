package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.use_case

import kotlin.time.Duration.Companion.milliseconds
import com.arkhins.nihonjo.core.course.studyDate
import com.arkhins.nihonjo.core.course.otherStudyDates
import com.arkhins.nihonjo.core.user_data.database.withDays
import com.arkhins.nihonjo.core.user_data.database.withRestDays
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import com.arkhins.nihonjo.core.RefreshableData
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.logger.runWithTimeLog
import com.arkhins.nihonjo.core.mergeSharedFlows
import com.arkhins.nihonjo.core.refreshableDataProducerFlow
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.LetterSrsDeck
import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.srs.SrsDecksData
import com.arkhins.nihonjo.core.srs.VocabPracticeType
import com.arkhins.nihonjo.core.srs.VocabSrsDeck
import com.arkhins.nihonjo.core.srs.VocabSrsManager
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import com.arkhins.nihonjo.core.user_data.database.StreakData
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.LifecycleState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.GeneralDashboardScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.GeneralDashboardStats
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.StreakCalendarItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.StudyTarget
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.StudyTargetPracticeOptions
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.StudyTargetProgress
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.StudyTargetState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import kotlin.time.Duration.Companion.days

interface SubscribeOnGeneralDashboardScreenDataUseCase {

    operator fun invoke(
        coroutineScope: CoroutineScope, lifecycleState: StateFlow<LifecycleState>
    ): Flow<RefreshableData<ScreenState.Loaded>>

}

class DefaultSubscribeOnGeneralDashboardScreenDataUseCase(
    private val letterSrsManager: LetterSrsManager,
    private val vocabSrsManager: VocabSrsManager,
    private val preferencesRepository: PreferencesContract.AppPreferences,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val timeUtils: TimeUtils,
    private val courseManager: CourseManager
) : SubscribeOnGeneralDashboardScreenDataUseCase {

    override fun invoke(
        coroutineScope: CoroutineScope,
        lifecycleState: StateFlow<LifecycleState>
    ): Flow<RefreshableData<ScreenState.Loaded>> = refreshableDataProducerFlow(
        dataChangeFlow = mergeSharedFlows(
            coroutineScope,
            letterSrsManager.dataChangeFlow,
            vocabSrsManager.dataChangeFlow
        ),
        lifecycleState = lifecycleState,
        producer = { withContext(Dispatchers.IO) { produceState() } }
    )

    private suspend fun ProducerScope<ScreenState.Loaded>.produceState() {
        Logger.d("produceState")

        val deferredLettersDecks = async {
            runWithTimeLog("letterDecksData") { letterSrsManager.getDecks() }
        }

        val deferredVocabDecks = async {
            runWithTimeLog("vocabDecksData") { vocabSrsManager.getDecks() }
        }

        val locked = courseManager.lockedDecks()

        val deferredStreakData = async {
            runWithTimeLog("streakData") { getStats() }
        }

        val preferencesStudyTargets = preferencesRepository.generalDashboardStudyTargets.get()
            .mapNotNull { (name, enabled) ->
                val target = StudyTarget.entries.find { it.name == name } ?: return@mapNotNull null
                target to enabled
            }

        val missingStudyTargets = StudyTarget.entries
            .minus(preferencesStudyTargets.map { it.first })
            .map { it to false }

        val studyTargets = mutableStateOf(
            preferencesStudyTargets.plus(missingStudyTargets).map { (studyTarget, enabled) ->
                async {
                    StudyTargetState(
                        studyTarget = studyTarget,
                        enabled = enabled,
                        progress = when (studyTarget.practiceType) {
                            is LetterPracticeType -> getPracticeTypeProgress(
                                decksData = deferredLettersDecks.await(),
                                practiceType = studyTarget.practiceType,
                                lockedDeckIds = locked.letterDeckIds
                            )

                            is VocabPracticeType -> getPracticeTypeProgress(
                                decksData = deferredVocabDecks.await(),
                                practiceType = studyTarget.practiceType,
                                lockedDeckIds = locked.vocabDeckIds
                            )
                        }
                    )
                }
            }.awaitAll()
        )

        val state = ScreenState.Loaded(
            studyTargets = studyTargets,
            stats = deferredStreakData.await()
        )
        send(state)

        snapshotFlow { studyTargets.value }
            .drop(1)
            .onEach {
                val updatedMap = it.associate { it.studyTarget.name to it.enabled }
                preferencesRepository.generalDashboardStudyTargets.set(updatedMap)
            }
            .launchIn(this)

    }

    private fun CoroutineScope.getPracticeTypeProgress(
        decksData: SrsDecksData<LetterSrsDeck, LetterPracticeType>,
        practiceType: LetterPracticeType,
        lockedDeckIds: Set<Long>
    ): StudyTargetProgress {
        if (decksData.decks.isEmpty()) return StudyTargetProgress.NoDecks

        val combinedDailyNew = mutableMapOf<String, Long>()
        val combinedDailyDue = mutableMapOf<String, Long>()
        val combinedNotNew = mutableSetOf<String>()

        decksData.decks
            .map { it.id to it.progressMap.getValue(practiceType) }
            .forEach { (deckId, srsProgress) ->
                // Locked course levels hand out reviews only.
                if (deckId !in lockedDeckIds) srsProgress.dailyNew.associateWith { deckId }
                    .forEach { combinedDailyNew[it.key] = it.value }
                srsProgress.dailyDue.associateWith { deckId }
                    .forEach { combinedDailyDue[it.key] = it.value }

                combinedNotNew.addAll(srsProgress.due)
                combinedNotNew.addAll(srsProgress.done)
            }

        val leftover = decksData.dailyProgress.leftoversByPracticeTypeMap.getValue(practiceType)

        fun Pair<String, Long>.mapToCard() = LetterPracticeScreenConfiguration.Card(first, second)

        val resultNew = combinedDailyNew.toList().take(leftover.new).map { it.mapToCard() }
        val dueCards = combinedDailyDue.toList().take(leftover.due).map { it.mapToCard() }
        val combinedCards = resultNew.plus(dueCards)

        return StudyTargetProgress.WithDecks(
            options = StudyTargetPracticeOptions(
                newCards = resultNew,
                dueCards = dueCards,
                combinedCards = combinedCards
            ),
            totalProgress = getProgress(decksData.uniqueCardsCount, combinedNotNew.size)
        )
    }

    private fun CoroutineScope.getPracticeTypeProgress(
        decksData: SrsDecksData<VocabSrsDeck, VocabPracticeType>,
        practiceType: VocabPracticeType,
        lockedDeckIds: Set<Long>
    ): StudyTargetProgress {
        if (decksData.decks.isEmpty()) return StudyTargetProgress.NoDecks

        val combinedDailyNew = mutableMapOf<Long, Long>()
        val combinedDailyDue = mutableMapOf<Long, Long>()
        val combinedNotNew = mutableSetOf<Long>()

        decksData.decks
            .map { it.id to it.progressMap.getValue(practiceType) }
            .forEach { (deckId, srsProgress) ->
                // Locked course levels hand out reviews only.
                if (deckId !in lockedDeckIds) srsProgress.dailyNew.associateWith { deckId }
                    .forEach { combinedDailyNew[it.key] = it.value }
                srsProgress.dailyDue.associateWith { deckId }
                    .forEach { combinedDailyDue[it.key] = it.value }

                combinedNotNew.addAll(srsProgress.due)
                combinedNotNew.addAll(srsProgress.done)
            }

        val leftover = decksData.dailyProgress.leftoversByPracticeTypeMap.getValue(practiceType)

        fun Pair<Long, Long>.mapToCard() = VocabPracticeScreenConfiguration.Card(first, second)

        val resultNew = combinedDailyNew.toList().take(leftover.new).map { it.mapToCard() }
        val dueCards = combinedDailyDue.toList().take(leftover.due).map { it.mapToCard() }
        val combinedCards = resultNew.plus(dueCards)

        return StudyTargetProgress.WithDecks(
            options = StudyTargetPracticeOptions(
                newCards = resultNew,
                dueCards = dueCards,
                combinedCards = combinedCards
            ),
            totalProgress = getProgress(decksData.uniqueCardsCount, combinedNotNew.size)
        )
    }

    private suspend fun getStats(): GeneralDashboardStats {

        fun StreakData.includesDate(date: LocalDate): Boolean {
            return date in start..end
        }

        val resetTime = preferencesRepository.dailyResetTime.get()
        val streaks = reviewHistoryRepository.getStreaks(resetTime).withDays(preferencesRepository.otherStudyDates())
        // The study day, by the reset time, as the streak and the Stats tab count it.
        val zone = TimeZone.currentSystemDefault()
        val currentDate = timeUtils.now().studyDate(resetTime, zone)
        // The streak counts rest days; the calendar shows only the days studied.
        val rested = streaks.withRestDays(currentDate)
        val longestStreak = rested.maxByOrNull { it.length }
        val streakCalendarStartDate = currentDate.minus(
            value = STREAK_CALENDAR_DAYS - 1,
            unit = DateTimeUnit.DAY
        )

        val displayDateRange = streakCalendarStartDate..currentDate
        val streaksForCalendar = streaks.filter { it.end in displayDateRange }
        val streakCalendarItems = mutableListOf<StreakCalendarItem>()

        var date = streakCalendarStartDate
        do {
            val hasReviews = streaksForCalendar.any { it.includesDate(date) }
            streakCalendarItems.add(StreakCalendarItem(date, hasReviews))
            date = date.plus(1, DateTimeUnit.DAY)
        } while (date <= currentDate)

        val currentStreakSearchDates = setOf(
            currentDate, currentDate.minus(1, DateTimeUnit.DAY)
        )
        val currentStreak = rested.find { streak ->
            currentStreakSearchDates.any { streak.includesDate(it) }
        }

        val reviewsToday = currentDate
            .atStartOfDayIn(zone)
            .plus(resetTime.toMillisecondOfDay().milliseconds)
            .let {
                reviewHistoryRepository.getReviews(
                    start = it,
                    end = it.plus(1.days)
                )
            }
            .size

        return GeneralDashboardStats(
            currentStreak = currentStreak?.length ?: 0,
            longestStreak = longestStreak?.length ?: 0,
            reviewsToday = reviewsToday
        )
    }

    private fun getProgress(uniqueCardsCount: Int, notNewCardsCount: Int): Float = uniqueCardsCount
        .takeIf { it != 0 }
        ?.let { notNewCardsCount.toFloat() / it }
        ?: 0f

    companion object {
        private const val STREAK_CALENDAR_DAYS = 7
    }

}