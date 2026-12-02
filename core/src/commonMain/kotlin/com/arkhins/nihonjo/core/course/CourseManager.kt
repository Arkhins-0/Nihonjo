package com.arkhins.nihonjo.core.course

import kotlin.concurrent.Volatile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.srs.DailyLeftover
import com.arkhins.nihonjo.core.srs.DefaultPracticeLimit
import com.arkhins.nihonjo.core.srs.SrsDeckProgress
import com.arkhins.nihonjo.core.srs.DailyLimitManager
import com.arkhins.nihonjo.core.srs.SrsDeckData
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.srs.PracticeLimit
import com.arkhins.nihonjo.core.srs.VocabPracticeType
import com.arkhins.nihonjo.core.srs.VocabSrsManager
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.LetterPracticeRepository
import com.arkhins.nihonjo.core.user_data.database.VocabCardData
import com.arkhins.nihonjo.core.user_data.database.VocabPracticeRepository
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlin.math.max
import kotlin.math.min

/**
 * The JLPT course itself: kanji and vocab decks for every level up to the
 * target, daily limits paced to the exam date, and today's plan.
 *
 * The parts it is built from live beside it: [CourseContentRepository] reads
 * the bundled grammar and reading, [CoursePlanner] works out the pace,
 * [GrammarReviewManager] and [ReadingProgressManager] keep progress.
 */
class CourseManager(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val appDataRepository: AppDataRepository,
    private val letterRepository: LetterPracticeRepository,
    private val vocabRepository: VocabPracticeRepository,
    private val letterSrsManager: LetterSrsManager,
    private val vocabSrsManager: VocabSrsManager,
    private val dailyLimitManager: DailyLimitManager,
    private val content: CourseContentRepository,
    private val planner: CoursePlanner,
    private val grammarReviews: GrammarReviewManager,
    private val readingProgress: ReadingProgressManager,
    private val courseChanges: CourseChanges,
    private val timeUtils: TimeUtils
) {

    /** Anything the dashboard shows changed: settings, grammar, reading, kanji or vocab reviews. */
    val changes: Flow<Unit> = merge(
        courseChanges.flow,
        letterSrsManager.dataChangeFlow,
        vocabSrsManager.dataChangeFlow
    )

    // region Setup

    /** What the course for [target] holds in total, before anything is learned. */
    suspend fun preview(target: JlptLevel, examDate: LocalDate): CoursePlan = withContext(Dispatchers.IO) {
        val work = JlptLevel.upTo(target).map {
            LevelWork(
                level = it,
                kanji = appDataRepository.getKanjiForClassification(it.dbValue).size,
                vocab = appDataRepository.getImportDeckWordsCount(it.dbValue),
                grammar = content.grammar(it).size
            )
        }
        planner.plan(examDate, work)
    }

    /**
     * Start the course, or change its target or date: make sure each level up
     * to [target] has a kanji and a vocab deck, put them easiest first, and
     * pace the daily limits to [examDate].
     */
    suspend fun start(target: JlptLevel, examDate: LocalDate, kanjiWriting: Boolean) =
        withContext(Dispatchers.IO) {
            val previous = appPreferences.courseSettings.get()
            val levels = JlptLevel.upTo(target)

            val letterIds = mutableMapOf<Int, Long>()
            val vocabIds = mutableMapOf<Int, Long>()
            for (level in levels) {
                letterIds[level.number] = previous?.letterDeckIds?.get(level.number)
                    ?.takeIf { id -> letterRepository.getDecks().any { it.id == id } }
                    ?: createLetterDeck(level)
                vocabIds[level.number] = previous?.vocabDeckIds?.get(level.number)
                    ?.takeIf { id -> vocabRepository.getDecks().any { it.id == id } }
                    ?: createVocabDeck(level)
            }

            // Bigger positions come first, and new cards are handed out in deck order.
            val letterTop = letterRepository.getDecks().maxOfOrNull { it.position } ?: 0
            letterRepository.updateDeckPositions(
                levels.mapIndexed { i, level -> letterIds.getValue(level.number) to letterTop + levels.size - i }
                    .toMap()
            )
            val vocabTop = vocabRepository.getDecks().maxOfOrNull { it.position } ?: 0
            vocabRepository.updateDeckPositions(
                levels.mapIndexed { i, level -> vocabIds.getValue(level.number) to vocabTop + levels.size - i }
                    .toMap()
            )

            val settings = CourseSettings(
                targetLevel = target.number,
                examDate = examDate.toString(),
                kanjiWriting = kanjiWriting,
                letterDeckIds = letterIds,
                vocabDeckIds = vocabIds
            )
            appPreferences.courseSettings.set(settings)

            // JLPT tests reading and meaning, not handwriting: writing is opt-in.
            appPreferences.generalDashboardStudyTargets.set(
                mapOf(
                    "LetterFlashcards" to true,
                    "LetterWriting" to kanjiWriting,
                    "VocabFlashcard" to true,
                    "VocabReadingPicker" to false,
                    "VocabWriting" to false
                )
            )

            dashboard()?.let { applyDailyLimits(it.settings, it.plan) }
            courseChanges.notifyChanged()
        }

    /** Decks and progress stay; only the course plan goes. */
    suspend fun stop() {
        appPreferences.courseSettings.set(null)
        courseChanges.notifyChanged()
    }

    /*
     * A course started again after "Stop course" finds the decks it made
     * before by name instead of making copies. Review progress is kept per
     * kanji and word, not per deck, so reusing a deck loses nothing.
     */

    private suspend fun createLetterDeck(level: JlptLevel): Long {
        val title = "JLPT ${level.label} Kanji"
        letterRepository.getDecks().filter { it.name == title }.minOfOrNull { it.id }?.let { return it }
        letterRepository.createDeck(title, appDataRepository.getKanjiForClassification(level.dbValue))
        return letterRepository.getDecks().filter { it.name == title }.maxOf { it.id }
    }

    private suspend fun createVocabDeck(level: JlptLevel): Long {
        val title = "JLPT ${level.label} Vocab"
        vocabRepository.getDecks().filter { it.title == title }.minOfOrNull { it.id }?.let { return it }
        val words = appDataRepository.getImportDeckWords(level.dbValue).map {
            VocabCardData(
                kanjiReading = it.kanji,
                kanaReading = it.kana,
                meaning = it.meaning,
                dictionaryId = it.id
            )
        }
        vocabRepository.createDeck(title, words)
        return vocabRepository.getDecks().filter { it.title == title }.maxOf { it.id }
    }

    // endregion

    // region Dashboard

    /** Set while a missing course deck is being recreated, so the repair runs once. */
    @Volatile
    private var repairingDecks = false

    /** Today's plan and progress, or null when no course is running. */
    suspend fun dashboard(): CourseDashboard? = withContext(Dispatchers.IO) {
        val settings = appPreferences.courseSettings.get() ?: return@withContext null
        val target = JlptLevel.of(settings.targetLevel)
        val examDate = LocalDate.parse(settings.examDate)
        val levels = JlptLevel.upTo(target)

        val letterData = letterSrsManager.getDecks()
        val vocabData = vocabSrsManager.getDecks()
        val letterDecks = letterData.decks.associateBy { it.id }
        val vocabDecks = vocabData.decks.associateBy { it.id }

        // A course deck merged into another or deleted (Sort and merge, deck editing) made its
        // level look finished, so those kanji or words were never taught. Recreate the missing
        // deck the way start() does; progress is kept per kanji and word, so nothing is lost.
        val deckMissing = levels.any { level ->
            settings.letterDeckIds[level.number]?.let(letterDecks::containsKey) != true ||
                    settings.vocabDeckIds[level.number]?.let(vocabDecks::containsKey) != true
        }
        if (deckMissing && !repairingDecks) {
            repairingDecks = true
            try {
                start(target, examDate, settings.kanjiWriting)
            } finally {
                repairingDecks = false
            }
            return@withContext dashboard()
        }

        val grammarCards = grammarReviews.cards()
        val readingScores = readingProgress.scores()
        val today = currentStudyDate(appPreferences, timeUtils)
        val resetTime = appPreferences.dailyResetTime.get()

        // Started in any practice type: what the lists show, so writing practice counts too.
        fun <T> startedAnyhow(progress: Collection<SrsDeckProgress<T>>?): Int =
            progress.orEmpty().flatMap { it.done + it.due }.toSet().size

        val levelProgress = levels.map { level ->
            val letterDeck = settings.letterDeckIds[level.number]?.let { letterDecks[it] }
            val vocabDeck = settings.vocabDeckIds[level.number]?.let { vocabDecks[it] }
            val letterProgress = letterDeck?.progressMap?.get(LetterPracticeType.Reading)
            val vocabProgress = vocabDeck?.progressMap?.get(VocabPracticeType.Flashcard)
            val points = content.grammar(level)
            val passages = content.reading(level)
            LevelProgress(
                level = level,
                kanjiLearned = letterProgress?.let { it.done.size + it.due.size } ?: 0,
                kanjiTotal = letterProgress?.itemsData?.size ?: 0,
                vocabLearned = vocabProgress?.let { it.done.size + it.due.size } ?: 0,
                vocabTotal = vocabProgress?.itemsData?.size ?: 0,
                grammarLearned = points.count { it.id in grammarCards },
                grammarTotal = points.size,
                readingDone = passages.count { it.id in readingScores },
                readingTotal = passages.size,
                kanjiStarted = startedAnyhow(letterDeck?.progressMap?.values),
                vocabStarted = startedAnyhow(vocabDeck?.progressMap?.values)
            )
        }

        val grammarNewToday = grammarReviews.newStartedToday()
        // New course cards started today, per level: recognition for kanji, flashcards for words.
        // Writing practice and your own decks don't count against the course's day.
        fun kanjiNewToday(level: JlptLevel): Int = settings.letterDeckIds[level.number]?.let { letterDecks[it] }
            ?.progressMap?.get(LetterPracticeType.Reading)?.newStartedToday ?: 0

        fun vocabNewToday(level: JlptLevel): Int = settings.vocabDeckIds[level.number]?.let { vocabDecks[it] }
            ?.progressMap?.get(VocabPracticeType.Flashcard)?.newStartedToday ?: 0

        // The level being learned today: the first one with anything not yet started.
        // What was started today still counts towards it, so the level and pace hold through the day.
        val todayLevel = levelProgress.firstOrNull {
            it.kanjiLearned < it.kanjiTotal || it.vocabLearned < it.vocabTotal || it.grammarLearned < it.grammarTotal
        }?.level
        val plan = planner.plan(
            examDate = examDate,
            remaining = levelProgress.map {
                val startedToday = it.level == todayLevel
                LevelWork(
                    level = it.level,
                    kanji = it.kanjiTotal - it.kanjiLearned + if (startedToday) kanjiNewToday(it.level) else 0,
                    vocab = it.vocabTotal - it.vocabLearned + if (startedToday) vocabNewToday(it.level) else 0,
                    grammar = it.grammarTotal - it.grammarLearned + if (startedToday) grammarNewToday else 0
                )
            }
        )
        val currentLevel = plan.currentLevel

        val letterCourseDecks = levels.mapNotNull { settings.letterDeckIds[it.number]?.let(letterDecks::get) }
            .sortedByDescending { it.position }
        val vocabCourseDecks = levels.mapNotNull { settings.vocabDeckIds[it.number]?.let(vocabDecks::get) }
            .sortedByDescending { it.position }
        val letterCurrentDeck = settings.letterDeckIds[currentLevel.number]?.let(letterDecks::get)
        val vocabCurrentDeck = settings.vocabDeckIds[currentLevel.number]?.let(vocabDecks::get)

        // Each "Study more" today adds one more day's worth on top of the plan.
        val extra = extraBatchesToday()
        val dayShare = 1 + extra

        // The course and your own decks each get a day's worth of new cards, counted apart:
        // what is learned in one doesn't use up the other. The daily limit itself now counts
        // every deck together, so these lists are worked out here from each side's own count.
        // From exam day on the course adds nothing new (see CoursePlan.examReached).
        val courseKanjiBudget = if (plan.examReached) 0 else pacedNew(plan.kanjiPerDay) * dayShare
        val courseVocabBudget = if (plan.examReached) 0 else pacedNew(plan.vocabPerDay) * dayShare
        fun <T> budgeted(progress: SrsDeckProgress<T>?, budget: Int): List<T> =
            progress?.let { it.new.take((budget - it.newStartedToday).coerceAtLeast(0)) }.orEmpty()

        // New cards come from the current level only; reviews from every course level.
        fun kanjiToday(type: LetterPracticeType): TodayCards<String> {
            val left = letterData.dailyProgress.leftoversByPracticeTypeMap[type]
            return TodayCards(
                new = budgeted(letterCurrentDeck?.progressMap?.get(type), courseKanjiBudget)
                    .map { it to letterCurrentDeck!!.id },
                due = letterCourseDecks.flatMap { deck -> deck.progressMap[type]?.dailyDue.orEmpty().map { it to deck.id } }
                    .distinctBy { it.first }.take(left?.due ?: Int.MAX_VALUE)
            )
        }

        val vocabToday = VocabPracticeType.Flashcard.let { type ->
            val left = vocabData.dailyProgress.leftoversByPracticeTypeMap[type]
            TodayCards(
                new = budgeted(vocabCurrentDeck?.progressMap?.get(type), courseVocabBudget)
                    .map { it to vocabCurrentDeck!!.id },
                due = vocabCourseDecks.flatMap { deck -> deck.progressMap[type]?.dailyDue.orEmpty().map { it to deck.id } }
                    .take(left?.due ?: Int.MAX_VALUE)
            )
        }

        // Your own decks: each has its own daily new cards, shown without repeating the course's.
        // Decks named after a level you haven't reached wait for new cards, as in lockedDecks().
        // Every harder level, also those above a lowered target (see lockedDecks()).
        val lockedLevels = JlptLevel.entries.filter { it.number < currentLevel.number }
        val lockedLetterTitles = lockedLevels.map { "JLPT ${it.label} Kanji" }.toSet()
        val lockedVocabTitles = lockedLevels.map { "JLPT ${it.label} Vocab" }.toSet()
        val courseLetterIds = settings.letterDeckIds.values.toSet()
        val courseVocabIds = settings.vocabDeckIds.values.toSet()

        fun <T, P> ownToday(
            decks: List<SrsDeckData<P, T>>,
            type: P,
            lockedTitles: Set<String>,
            left: DailyLeftover?,
            newPerDay: Int,
            course: TodayCards<T>
        ): TodayCards<T>? {
            if (decks.isEmpty()) return null
            val inCourse = course.all.map { it.first }.toSet()
            val dueLeft = left?.let { (it.due - course.due.size).coerceAtLeast(0) } ?: Int.MAX_VALUE
            val open = decks.filter { it.title !in lockedTitles }
            // A day's worth across all your decks together: new cards already started today in
            // any of them count. It used to be per deck, so a second deck offered a full day more.
            val startedToday = open.sumOf { it.progressMap[type]?.newStartedToday ?: 0 }
            return TodayCards(
                new = open
                    .flatMap { deck -> deck.progressMap[type]?.new.orEmpty().map { it to deck.id } }
                    .filter { it.first !in inCourse }.distinctBy { it.first }
                    .take((newPerDay - startedToday).coerceAtLeast(0)),
                due = decks.flatMap { deck -> deck.progressMap[type]?.dailyDue.orEmpty().map { it to deck.id } }
                    .filter { it.first !in inCourse }.distinctBy { it.first }.take(dueLeft)
            )
        }

        val kanjiRecognition = kanjiToday(LetterPracticeType.Reading)
        val ownKanji = ownToday(
            decks = letterData.decks.filter { it.id !in courseLetterIds },
            type = LetterPracticeType.Reading,
            lockedTitles = lockedLetterTitles,
            left = letterData.dailyProgress.leftoversByPracticeTypeMap[LetterPracticeType.Reading],
            newPerDay = pacedNew(plan.kanjiPerDay) * dayShare,
            course = kanjiRecognition
        )
        val ownVocab = ownToday(
            decks = vocabData.decks.filter { it.id !in courseVocabIds },
            type = VocabPracticeType.Flashcard,
            lockedTitles = lockedVocabTitles,
            left = vocabData.dailyProgress.leftoversByPracticeTypeMap[VocabPracticeType.Flashcard],
            newPerDay = pacedNew(plan.vocabPerDay) * dayShare,
            course = vocabToday
        )

        val dueGrammar = grammarCards.count { (id, card) ->
            grammarReviews.isDue(card, today, resetTime) && content.levelOfId(id) in levels
        }
        val currentProgress = levelProgress.firstOrNull { it.level == currentLevel }
        val currentGrammarLeft = currentProgress?.let { it.grammarTotal - it.grammarLearned } ?: 0
        val nextReading = readingProgress.next(levelProgress, currentLevel)

        // What one more press would add: a day of the current level, as far as it still has new material.
        val nextExtraBatch = currentProgress?.let { progress ->
            val kanji = min(plan.kanjiPerDay, progress.kanjiTotal - progress.kanjiLearned).coerceAtLeast(0)
            val words = min(plan.vocabPerDay, progress.vocabTotal - progress.vocabLearned).coerceAtLeast(0)
            val grammar = min(plan.grammarPerDay, currentGrammarLeft - (plan.grammarPerDay * dayShare - grammarNewToday)
                .coerceAtLeast(0)).coerceAtLeast(0)
            val cards = kanji * (if (settings.kanjiWriting) 2 else 1) + words
            ExtraBatch(kanji = kanji, words = words, grammar = grammar, reviewsThisWeek = cards * 2)
                .takeIf { kanji + words + grammar > 0 || nextReading != null }
        }

        CourseDashboard(
            settings = settings,
            target = target,
            examDate = examDate,
            plan = plan,
            currentLevel = currentLevel,
            kanjiRecognition = kanjiRecognition,
            kanjiWriting = if (settings.kanjiWriting) kanjiToday(LetterPracticeType.Writing) else null,
            vocab = vocabToday,
            grammarNewLeft = (plan.grammarPerDay * dayShare - grammarNewToday).coerceAtLeast(0)
                .coerceAtMost(currentGrammarLeft),
            grammarDue = dueGrammar,
            nextReading = nextReading,
            // One passage a day, plus one for each extra day studied.
            readingDoneToday = readingProgress.readsToday() >= dayShare,
            levels = levelProgress,
            ownKanji = ownKanji,
            ownVocab = ownVocab,
            extraBatchesToday = extra,
            nextExtraBatch = nextExtraBatch
        )
    }

    /** The day's new cards at the course pace; once the course has none left, the app's usual few. */
    private fun pacedNew(perDay: Int): Int = perDay.takeIf { it > 0 } ?: DefaultPracticeLimit.new

    /**
     * Keep the daily new-card limits at the course pace. Every kind of
     * practice has its own allowance: recognition, writing and the word
     * quizzes each get the day's number. With one shared allowance, writing
     * practice used up the recognition cards the course meant to teach (and
     * with writing on, recognition could take both halves). Only writes when
     * the numbers change.
     */
    @Suppress("UNUSED_PARAMETER")
    suspend fun applyDailyLimits(settings: CourseSettings, plan: CoursePlan) {
        val current = dailyLimitManager.getConfiguration()
        // "Study more" raises today's allowance by a day's worth per press; tomorrow it is back to one.
        val dayShare = 1 + extraBatchesToday()
        val letterDue = max(
            max(current.letterCombinedLimit.due, current.letterSeparatedLimit.values.maxOfOrNull { it.due } ?: 0),
            300
        )
        val vocabDue = max(
            max(current.vocabCombinedLimit.due, current.vocabSeparatedLimit.values.maxOfOrNull { it.due } ?: 0),
            500
        )
        val updated = current.copy(
            isLetterLimitCombined = false,
            letterSeparatedLimit = LetterPracticeType.values()
                .associateWith { PracticeLimit(new = pacedNew(plan.kanjiPerDay) * dayShare, due = letterDue) },
            isVocabLimitCombined = false,
            vocabSeparatedLimit = VocabPracticeType.values()
                .associateWith { PracticeLimit(new = pacedNew(plan.vocabPerDay) * dayShare, due = vocabDue) }
        )
        if (!dailyLimitManager.isEnabled() || updated != current) {
            dailyLimitManager.update(isEnabled = true, configuration = updated)
        }
    }

    // endregion

    /**
     * The kanji and word decks of levels after the current one. Every other
     * deck list uses this so new cards never come from a level that is not open.
     */
    suspend fun lockedDecks(): LockedCourseDecks {
        val dashboard = dashboard() ?: return LockedCourseDecks.None
        // Every harder level, not only those up to the target: after lowering the target
        // (say N2 to N4) the N3 and N2 decks leave the course but must not start handing out cards.
        val locked = JlptLevel.entries.filter { it.number < dashboard.currentLevel.number }
        // Copies of a course deck made by an older version carry the same name; they wait too.
        val letterTitles = locked.map { "JLPT ${it.label} Kanji" }.toSet()
        val vocabTitles = locked.map { "JLPT ${it.label} Vocab" }.toSet()
        return LockedCourseDecks(
            letterDeckIds = locked.mapNotNull { dashboard.settings.letterDeckIds[it.number] }.toSet() +
                    letterRepository.getDecks().filter { it.name in letterTitles }.map { it.id },
            vocabDeckIds = locked.mapNotNull { dashboard.settings.vocabDeckIds[it.number] }.toSet() +
                    vocabRepository.getDecks().filter { it.title in vocabTitles }.map { it.id }
        )
    }

    // region Study more

    /** Extra days' worth asked for today; a new day starts from none. */
    private suspend fun extraBatchesToday(): Int {
        val progress = appPreferences.courseProgress.get()
        return if (progress.extraDate == currentStudyDate(appPreferences, timeUtils).toString()) progress.extraBatches else 0
    }

    /**
     * Today's plan is done and you want more: add one more day's worth of the
     * current level (kanji, words, grammar and a reading passage). The plan is
     * worked out again from what is left, so the days after get lighter.
     */
    suspend fun studyMore() = withContext(Dispatchers.IO) {
        val today = currentStudyDate(appPreferences, timeUtils).toString()
        val progress = appPreferences.courseProgress.get()
        val count = if (progress.extraDate == today) progress.extraBatches + 1 else 1
        appPreferences.courseProgress.set(progress.copy(extraDate = today, extraBatches = count))
        dashboard()?.let { applyDailyLimits(it.settings, it.plan) }
        courseChanges.notifyChanged()
    }

    // endregion

    // region Grammar session

    /**
     * Today's grammar: due points first, then new points in course order up
     * to the day's quota. With [pointIds], exactly those points instead.
     */
    suspend fun grammarSession(pointIds: List<String>? = null): List<GrammarSessionItem> =
        withContext(Dispatchers.IO) {
            val cards = grammarReviews.cards()
            if (pointIds != null) {
                return@withContext pointIds.mapNotNull { id ->
                    content.findGrammar(id)?.let { (level, point) -> GrammarSessionItem(level, point, id !in cards) }
                }
            }
            val dashboard = dashboard() ?: return@withContext emptyList()
            val today = currentStudyDate(appPreferences, timeUtils)
            val resetTime = appPreferences.dailyResetTime.get()
            val levels = JlptLevel.upTo(dashboard.target)
            val all = levels.flatMap { level -> content.grammar(level).map { level to it } }
            val due = all
                .filter { (_, point) -> cards[point.id]?.let { grammarReviews.isDue(it, today, resetTime) } == true }
                .sortedBy { (_, point) -> cards[point.id]?.expectedReview }
                .map { (level, point) -> GrammarSessionItem(level, point, isNew = false) }
            // New points only from the level being learned; due points from every level.
            val new = all
                .filter { (level, point) -> level == dashboard.currentLevel && point.id !in cards }
                .take(dashboard.grammarNewLeft)
                .map { (level, point) -> GrammarSessionItem(level, point, isNew = true) }
            due + new
        }

    // endregion

}
