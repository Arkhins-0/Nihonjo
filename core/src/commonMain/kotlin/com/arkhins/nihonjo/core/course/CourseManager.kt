package com.arkhins.nihonjo.core.course

import com.arkhins.nihonjo.core.user_data.database.withDays
import com.arkhins.nihonjo.core.user_data.database.withRestDays
import kotlin.concurrent.Volatile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.japanese.CharacterClassification
import com.arkhins.nihonjo.core.japanese.isKanji
import com.arkhins.nihonjo.core.srs.DailyLeftover
import com.arkhins.nihonjo.core.srs.FirstQuizzesPerDay
import com.arkhins.nihonjo.core.srs.paceFirstQuizzes
import com.arkhins.nihonjo.core.srs.DefaultPracticeLimit
import com.arkhins.nihonjo.core.srs.SrsDeckProgress
import com.arkhins.nihonjo.core.srs.DailyLimitManager
import com.arkhins.nihonjo.core.srs.SrsDeckData
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.srs.PracticeLimit
import com.arkhins.nihonjo.core.srs.SrsScheduler
import com.arkhins.nihonjo.core.srs.reviewsInFirstDays
import com.arkhins.nihonjo.core.srs.VocabPracticeType
import com.arkhins.nihonjo.core.srs.VocabSrsManager
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.LetterPracticeRepository
import com.arkhins.nihonjo.core.user_data.database.ReviewHistoryRepository
import com.arkhins.nihonjo.core.user_data.database.VocabCardData
import com.arkhins.nihonjo.core.user_data.database.VocabPracticeRepository
import com.arkhins.nihonjo.core.user_data.database.currentStreak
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
    private val timeUtils: TimeUtils,
    private val reviewHistory: ReviewHistoryRepository,
    private val srsScheduler: SrsScheduler,
    private val knownKanji: KnownKanji,
    private val knownWords: KnownWords
) {

    /** Anything the dashboard shows changed: settings, grammar, reading, kanji or vocab reviews. */
    val changes: Flow<Unit> = merge(
        courseChanges.flow,
        letterSrsManager.dataChangeFlow,
        vocabSrsManager.dataChangeFlow
    )

    // region Setup

    /** What the course for [target] holds in total, before anything is learned. */
    suspend fun preview(
        target: JlptLevel,
        examDate: LocalDate,
        reviewDays: Int = DefaultReviewDays,
        startLevel: JlptLevel = JlptLevel.N5,
        pace: CoursePace? = null,
        most: DailyMost = DailyMost()
    ): CoursePlan = withContext(Dispatchers.IO) {
        val work = JlptLevel.between(startLevel, target).map {
            LevelWork(
                level = it,
                kanji = appDataRepository.getKanjiForClassification(it.dbValue).size,
                vocab = appDataRepository.getImportDeckWordsCount(it.dbValue),
                grammar = content.grammar(it).size,
                reading = content.reading(it).size
            )
        }
        if (pace != null) planner.planOwnPace(work, pace, most) else planner.plan(examDate, work, reviewDays, most)
    }

    /**
     * Start the course, or change its target or date: make sure each level up
     * to [target] has a kanji and a vocab deck, put them easiest first, and
     * pace the daily limits to [examDate].
     */
    suspend fun start(
        target: JlptLevel,
        examDate: LocalDate,
        kanjiWriting: Boolean,
        reviewDays: Int = DefaultReviewDays,
        kanaFirst: Boolean = false,
        startLevel: JlptLevel = JlptLevel.N5,
        pace: CoursePace? = null,
        ownDeadline: Boolean = false,
        most: DailyMost = DailyMost()
    ) =
        withContext(Dispatchers.IO) {
            val previous = appPreferences.courseSettings.get()
            // A learner who has done the easier levels starts later; a start past the target makes no sense.
            val first = if (startLevel.number < target.number) target else startLevel
            val levels = JlptLevel.between(first, target)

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
            // Kana first: a hiragana and a katakana deck, kept above the kanji decks.
            // Saving the course again keeps the kana decks it already has, with their progress.
            val existingKana = previous?.kanaDeckIds.orEmpty()
                .takeIf { ids -> ids.size == 2 && ids.all { id -> letterRepository.getDecks().any { it.id == id } } }
            val kanaIds = if (!kanaFirst) emptyList() else existingKana ?: listOf(
                createKanaDeck("Hiragana", CharacterClassification.Kana.Hiragana.characters),
                createKanaDeck("Katakana", CharacterClassification.Kana.Katakana.characters)
            ).also { ids ->
                val top = letterRepository.getDecks().maxOfOrNull { it.position } ?: 0
                letterRepository.updateDeckPositions(ids.mapIndexed { i, id -> id to top + ids.size - i }.toMap())
            }

            // Decks the course no longer uses (kana first turned off, or a level now skipped) go
            // too, unless something in them has been studied. Left behind, they showed up as the
            // learner's own decks.
            val letterDecksNow = letterSrsManager.getDecks().decks.associateBy { it.id }
            val unusedLetterDecks = (if (kanaFirst) emptyList() else previous?.kanaDeckIds.orEmpty()) +
                    previous?.letterDeckIds.orEmpty().filterKeys { number -> levels.none { it.number == number } }.values
            unusedLetterDecks.forEach { id ->
                val deck = letterDecksNow[id] ?: return@forEach
                if (deck.progressMap.values.all { it.done.isEmpty() && it.due.isEmpty() }) letterRepository.deleteDeck(id)
            }
            val vocabDecksNow = vocabSrsManager.getDecks().decks.associateBy { it.id }
            previous?.vocabDeckIds.orEmpty().filterKeys { number -> levels.none { it.number == number } }.values
                .forEach { id ->
                    val deck = vocabDecksNow[id] ?: return@forEach
                    if (deck.progressMap.values.all { it.done.isEmpty() && it.due.isEmpty() }) vocabRepository.deleteDeck(id)
                }

            val vocabTop = vocabRepository.getDecks().maxOfOrNull { it.position } ?: 0
            vocabRepository.updateDeckPositions(
                levels.mapIndexed { i, level -> vocabIds.getValue(level.number) to vocabTop + levels.size - i }
                    .toMap()
            )

            val settings = CourseSettings(
                targetLevel = target.number,
                examDate = examDate.toString(),
                kanjiWriting = kanjiWriting,
                learnByWriting = kanjiWriting,
                letterDeckIds = letterIds,
                vocabDeckIds = vocabIds,
                reviewDays = reviewDays,
                kanaFirst = kanaFirst,
                kanaDeckIds = kanaIds,
                startLevel = first.number,
                ownPace = pace?.id,
                ownDeadline = ownDeadline && pace == null,
                maxKanjiPerDay = most.kanji,
                maxWordsPerDay = most.words,
                maxReadingPerDay = most.reading
            )
            appPreferences.courseSettings.set(settings)

            // New kanji are learned by writing unless that was switched off.
            appPreferences.generalDashboardStudyTargets.set(
                mapOf(
                    "LetterFlashcards" to true,
                    "LetterWriting" to kanjiWriting,
                    "VocabFlashcard" to true,
                    "VocabReadingPicker" to false,
                    "VocabWriting" to false
                )
            )

            ensureReviewRoom()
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

    private suspend fun createKanaDeck(title: String, characters: List<String>): Long {
        letterRepository.getDecks().filter { it.name == title }.minOfOrNull { it.id }?.let { return it }
        letterRepository.createDeck(title, characters)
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

    /** The kanji of the levels this course skips as already known. */
    suspend fun skippedLevelKanji(settings: CourseSettings): Set<Char> =
        settings.skippedLevels
            .flatMap { appDataRepository.getKanjiForClassification(it.dbValue) }
            .mapNotNull { it.singleOrNull() }
            .toSet()

    /** How each word of a deck is written (its kanji form, or null for kana-only), by card id. */
    private var wordWritingsCache: Triple<Long, Int, Map<Long, String?>>? = null

    /** The kana of each word of the deck last read by [wordWritings], by card id. */
    private var wordKanaCache: Map<Long, String> = emptyMap()

    /** The kanji form of every word of the course's word decks (null for kana-only), by card id. */
    private var courseWordKanjiCache: Pair<List<Pair<Long, Int>>, Map<Long, String?>>? = null

    /** [decks]: the id and size of each word deck of the course; read again when either changes. */
    private suspend fun courseWordKanji(decks: List<Pair<Long, Int>>): Map<Long, String?> {
        courseWordKanjiCache?.let { (key, map) -> if (key == decks) return map }
        val ids = decks.map { it.first }.toSet()
        val map = vocabRepository.getAllCards().filter { it.deckId in ids }
            .associate { it.cardId to it.data.kanjiReading }
        courseWordKanjiCache = decks to map
        return map
    }

    private suspend fun wordWritings(deckId: Long, deckSize: Int): Map<Long, String?> {
        wordWritingsCache?.let { (id, size, map) -> if (id == deckId && size == deckSize) return map }
        val cards = vocabRepository.getAllCards().filter { it.deckId == deckId }
        val map = cards.associate { it.cardId to it.data.kanjiReading }
        wordKanaCache = cards.associate { it.cardId to it.data.kanaReading }
        wordWritingsCache = Triple(deckId, deckSize, map)
        return map
    }

    private companion object {
        /** New grammar is picked from this many next points in course order. */
        const val GrammarLookAhead = 6

        /** Words learned in kana brought back in a day to be taught again with their kanji. */
        const val KanjiAgainPerDay = 10

        /** A new kanji is taught ahead of its theme when it opens at least this many waiting words. */
        const val MinWordsOpened = 2

        /** Example sentences in a day's unit. */
        const val UnitSentenceCount = 3

        /** Of those, how many are for the newest kanji; the rest are for older ones, different each day. */
        const val NewestSentenceKanji = 2

        /** Passages a day, on top of the level's own, read from levels already learned. */
        const val ReadingCatchUpPerDay = 2
    }

    /** Set while a missing course deck is being recreated, so the repair runs once. */
    @Volatile
    private var repairingDecks = false

    private var wordDecksTidied = false

    /**
     * Once each time the app runs: a course word deck drops a card that a corrected dictionary list
     * no longer has, where the same word is in the deck with the right entry (see [supersededCards]).
     * A course deck is made once from the list, so a fix to the list doesn't reach it by itself.
     */
    private suspend fun tidyWordDecks(settings: CourseSettings, levels: List<JlptLevel>) {
        if (wordDecksTidied) return
        wordDecksTidied = true
        runCatching {
            val cards = vocabRepository.getAllCards().groupBy { it.deckId }
            for (level in levels) {
                val deck = cards[settings.vocabDeckIds[level.number]] ?: continue
                val listed = appDataRepository.getImportDeckWords(level.dbValue).map { it.id }.toSet()
                supersededCards(
                    deck = deck.map { DeckWord(it.cardId, it.data.kanjiReading, it.data.kanaReading, it.data.dictionaryId) },
                    listed = listed
                ).forEach { vocabRepository.deleteCard(it) }
            }
        }
    }

    /** Today's plan and progress, or null when no course is running. */
    suspend fun dashboard(): CourseDashboard? = withContext(Dispatchers.IO) {
        content.kanjiOrder()
        val settings = appPreferences.courseSettings.get() ?: return@withContext null
        val target = JlptLevel.of(settings.targetLevel)
        val examDate = LocalDate.parse(settings.examDate)
        val levels = settings.levels

        tidyWordDecks(settings, levels)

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
        } || settings.kanaDeckIds.any { it !in letterDecks }
        if (deckMissing && !repairingDecks) {
            repairingDecks = true
            try {
                // Everything the learner chose is kept, the daily maximums and own deadline too.
                start(
                    target, examDate, settings.writes, settings.reviewDaysOrDefault, settings.kanaFirst,
                    settings.start, settings.pace, ownDeadline = settings.ownDeadline, most = settings.dailyMost
                )
            } finally {
                repairingDecks = false
            }
            return@withContext dashboard()
        }

        val grammarCards = grammarReviews.cards()
        val readingScores = readingProgress.scores()
        val today = currentStudyDate(appPreferences, timeUtils)
        val resetTime = appPreferences.dailyResetTime.get()
        // How new kanji and kana are learned: by writing them, or on flashcards.
        val learnType = if (settings.writes) LetterPracticeType.Writing else LetterPracticeType.Reading

        // Characters learned so far, the way the course learns them. When it writes, those already
        // learned on flashcards (in a course from before writing came in) count too, and aren't
        // handed out again as new writing cards.
        fun SrsDeckData<LetterPracticeType, String>.flashcardLearned(): Set<String> =
            if (learnType == LetterPracticeType.Reading) emptySet()
            else progressMap[LetterPracticeType.Reading]?.let { (it.done + it.due).toSet() }.orEmpty()

        fun SrsDeckData<LetterPracticeType, String>.learnNew(): List<String> {
            val learned = flashcardLearned()
            return CourseKanjiOrder.sorted(progressMap[learnType]?.new.orEmpty().filterNot { it in learned })
        }

        fun SrsDeckData<LetterPracticeType, String>.learnedCount(): Int =
            progressMap[learnType]?.let { (it.done + it.due).toSet() + flashcardLearned() }?.size ?: 0

        // Started in any practice type: what the lists show, so writing practice counts too.
        fun <T> startedAnyhow(progress: Collection<SrsDeckProgress<T>>?): Int =
            progress.orEmpty().flatMap { it.done + it.due }.toSet().size

        val levelProgress = levels.map { level ->
            val letterDeck = settings.letterDeckIds[level.number]?.let { letterDecks[it] }
            val vocabDeck = settings.vocabDeckIds[level.number]?.let { vocabDecks[it] }
            val letterProgress = letterDeck?.progressMap?.get(learnType)
            val vocabProgress = vocabDeck?.progressMap?.get(VocabPracticeType.Flashcard)
            val points = content.grammar(level)
            val passages = content.reading(level)
            LevelProgress(
                level = level,
                kanjiLearned = letterDeck?.learnedCount() ?: 0,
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
        // New course cards started today, per level: kanji the way they are learned, flashcards
        // for words. Your own decks don't count against the course's day.
        fun kanjiNewToday(level: JlptLevel): Int = settings.letterDeckIds[level.number]?.let { letterDecks[it] }
            ?.progressMap?.get(learnType)?.newStartedToday ?: 0

        fun vocabNewToday(level: JlptLevel): Int = settings.vocabDeckIds[level.number]?.let { vocabDecks[it] }
            ?.progressMap?.get(VocabPracticeType.Flashcard)?.newStartedToday ?: 0

        // The level being learned today: the first one with anything not yet started, its reading
        // passages included: the next level starts only once everything in this one is done.
        // What was started today still counts towards it, so the level and pace hold through the day.
        val todayLevel = levelProgress.firstOrNull {
            it.kanjiLearned < it.kanjiTotal || it.vocabLearned < it.vocabTotal || it.grammarLearned < it.grammarTotal ||
                    it.readingDone < it.readingTotal
        }?.level
        val remainingWork = levelProgress.map {
                val startedToday = it.level == todayLevel
                LevelWork(
                    level = it.level,
                    kanji = it.kanjiTotal - it.kanjiLearned + if (startedToday) kanjiNewToday(it.level) else 0,
                    vocab = it.vocabTotal - it.vocabLearned + if (startedToday) vocabNewToday(it.level) else 0,
                    grammar = it.grammarTotal - it.grammarLearned + if (startedToday) grammarNewToday else 0,
                    reading = it.readingTotal - it.readingDone
                )
            }
        // No exam date: the learner's own pace. Otherwise paced to finish before the exam.
        // Days counted from the study day, so the pace doesn't jump at midnight before the reset.
        val plan = settings.pace?.let { planner.planOwnPace(remainingWork, it, settings.dailyMost, today) }
            ?: planner.plan(
                examDate = examDate, remaining = remainingWork, reviewDays = settings.reviewDaysOrDefault,
                most = settings.dailyMost, today = today
            )
        val currentLevel = plan.currentLevel

        val letterCourseDecks = levels.mapNotNull { settings.letterDeckIds[it.number]?.let(letterDecks::get) }
            .sortedByDescending { it.position }
        val vocabCourseDecks = levels.mapNotNull { settings.vocabDeckIds[it.number]?.let(vocabDecks::get) }
            .sortedByDescending { it.position }

        // A course word with a kanji not learned yet is learned in kana, and the quiz leaves it out
        // until every kanji of it is learned (CourseWordView.isKanaForNow, the same rule). It is no
        // review until then: counted, the Study page showed 221 words to review over a session of 19,
        // and the pile of them held new cards back as a catch-up day.
        val knownNow: Set<Char> = knownKanji.get().orEmpty()
        val wordKanji = courseWordKanji(vocabCourseDecks.map { it.id to it.items.size })
        fun waitsForKanji(cardId: Long): Boolean = wordKanji[cardId]?.hasUnmetKanji(knownNow) == true

        // Words are learned on flashcards and reviewed in the reading quiz. A word learned on a
        // flashcard gets its first quiz when that flashcard comes due (a day after the lesson),
        // so words learned before the quiz took over come over at the pace they were due anyway.
        fun SrsDeckData<VocabPracticeType, Long>.firstWordQuizzes(): List<Long> {
            val learned = progressMap[VocabPracticeType.Flashcard]?.due.orEmpty().toSet()
            return progressMap[VocabPracticeType.ReadingPicker]?.new.orEmpty()
                .filter { it in learned && !waitsForKanji(it) }
        }
        val letterCurrentDeck = settings.letterDeckIds[currentLevel.number]?.let(letterDecks::get)
        val vocabCurrentDeck = settings.vocabDeckIds[currentLevel.number]?.let(vocabDecks::get)

        // Each "Study more" today adds one more day's worth on top of the plan.
        val extra = extraBatchesToday()
        val dayShare = 1 + extra

        // The course and your own decks each get a day's worth of new cards, counted apart:
        // what is learned in one doesn't use up the other. The daily limit itself now counts
        // every deck together, so these lists are worked out here from each side's own count.
        // From exam day on the course adds nothing new (see CoursePlan.examReached).
        // Kana first: until every kana has been started, the day is kana only. Afterwards the
        // kana decks stay in the course for their reviews.
        val kanaType = learnType
        val kanaDecks = settings.kanaDeckIds.mapNotNull(letterDecks::get)
        val kanaStage = kanaDecks.any { it.learnNew().isNotEmpty() }
        val kanaToday = if (kanaDecks.isEmpty()) null else TodayCards(
            new = kanaDecks
                .flatMap { deck -> deck.learnNew().map { it to deck.id } }
                .take((KanaPerDay * dayShare - kanaDecks.sumOf { it.progressMap[kanaType]?.newStartedToday ?: 0 }).coerceAtLeast(0)),
            due = kanaDecks.flatMap { deck -> deck.progressMap[kanaType]?.dailyDue.orEmpty().map { it to deck.id } }
        )
        val holdNew = plan.examReached || kanaStage

        // Reviews before new cards: when reviews have piled up (back after days away, or a pace
        // too fast to keep), new cards wait until the pile is down. Each new card brings about
        // ten reviews a day once it is going, so adding more to a backlog only makes it grow.
        val reviewsWaiting = letterCourseDecks.sumOf { deck ->
            deck.progressMap[LetterPracticeType.Reading]?.due.orEmpty().size +
                    (if (settings.writes) deck.progressMap[LetterPracticeType.Writing]?.due.orEmpty().size else 0)
        } + vocabCourseDecks.sumOf { deck ->
            (deck.progressMap[VocabPracticeType.ReadingPicker]?.due.orEmpty().filterNot { waitsForKanji(it) } +
                    deck.firstWordQuizzes()).distinct().size
        }
        // Grammar is learned once and never reviewed, so new grammar adds no reviews.
        val newPerDay = plan.kanjiPerDay * (if (settings.writes) 2 else 1) + plan.vocabPerDay
        val resumesBelow = catchUpAt(newPerDay)
        val catchUp = !holdNew && reviewsWaiting >= resumesBelow
        // New cards held: on exam day, in the kana stage, and on a catch-up day.
        val holdNewCards = holdNew || catchUp

        // Flashcard reviews when new characters are learned by writing: the usual due cards, plus
        // the first flashcard of each one written on an earlier day (it is asked, not taught again).
        // One written today waits until tomorrow: asking for it straight after writing it tests nothing.
        fun flashcardReviews(decks: List<SrsDeckData<LetterPracticeType, String>>): TodayCards<String> {
            val left = letterData.dailyProgress.leftoversByPracticeTypeMap[LetterPracticeType.Reading]
            val due = decks.flatMap { deck ->
                deck.progressMap[LetterPracticeType.Reading]?.dailyDue.orEmpty().map { it to deck.id }
            }.distinctBy { it.first }.take(left?.due ?: Int.MAX_VALUE)
            val written = decks.flatMap { deck ->
                val writing = deck.progressMap[LetterPracticeType.Writing] ?: return@flatMap emptyList()
                val met = (writing.done + writing.due)
                    .filter { writing.itemsData[it]?.firstReviewSrsDate != today }.toSet()
                deck.progressMap[LetterPracticeType.Reading]?.new.orEmpty().filter { it in met }.map { it to deck.id }
            }
            return TodayCards(new = emptyList(), due = (due + written).distinctBy { it.first })
        }
        val kanaReview = if (settings.writes && kanaDecks.isNotEmpty()) flashcardReviews(kanaDecks) else null

        val courseKanjiBudget = if (holdNewCards) 0 else pacedNew(plan.kanjiPerDay) * dayShare
        val courseVocabBudget = if (holdNewCards) 0 else pacedNew(plan.vocabPerDay) * dayShare
        fun <T> budgeted(progress: SrsDeckProgress<T>?, budget: Int): List<T> =
            progress?.let { it.new.take((budget - it.newStartedToday).coerceAtLeast(0)) }.orEmpty()

        // Kanji met so far. Met kanji include those marked as known, as KnownKanji has them, so
        // this agrees with the word cards and the furigana help.
        val metKanji: Set<Char> = letterData.decks.asSequence()
            .flatMap { deck -> deck.progressMap.values.asSequence().flatMap { it.done.asSequence() + it.due.asSequence() } }
            .mapNotNull { it.singleOrNull() }
            .toSet() + skippedLevelKanji(settings) + knownNow

        // A passage opens once 95% of its kanji are met (see kanjiToGoBeforeReading). Only the
        // kanji of this level and the easier ones count; harder ones are read from their furigana.
        val levelKanji: Set<Char> = levels.filter { it.number >= currentLevel.number }
            .mapNotNull { settings.letterDeckIds[it.number]?.let(letterDecks::get) }
            .flatMap { deck -> deck.items.mapNotNull { it.singleOrNull() } }
            .toSet()
        val unreadReadingList = readingProgress.unread(levelProgress, currentLevel)
        // When no unread passage can be read yet, the kanji that open the one closest to opening
        // are taught first. The kanji come by theme (seasons, times of day...), and those themes
        // often aren't in the passages: "Opens after 3 more kanji" then stayed at 3 however many
        // kanji were studied.
        val readingFirst: List<String> = if (
            unreadReadingList.any { (level, passage) ->
                level != currentLevel || kanjiThatOpenReading(passage.text, metKanji, levelKanji + metKanji).isEmpty()
            }
        ) emptyList() else unreadReadingList
            .map { kanjiThatOpenReading(it.second.text, metKanji, levelKanji + metKanji) }
            .minByOrNull { it.size }.orEmpty().map { it.toString() }
        // Kanji that open words. A word learned in kana waits for the kanji it lacks; a kanji that
        // is the last one missing in several of them is taught ahead of its theme, the one that
        // opens the most first, so the pile of waiting words goes down and each of those kanji is
        // met together with words already known by ear. The rest keep the order of their themes.
        val learnedWords: Set<Long> = vocabCourseDecks.flatMap { deck ->
            listOf(VocabPracticeType.Flashcard, VocabPracticeType.ReadingPicker).flatMap { type ->
                deck.progressMap[type]?.let { it.done + it.due }.orEmpty()
            }
        }.toSet()
        val opensWords: Map<Char, Int> = wordsOpenedBy(
            waiting = learnedWords.mapNotNull { wordKanji[it] }.filter { it.hasUnmetKanji(knownNow) },
            known = knownNow
        )
        fun opened(letter: String): Int = letter.singleOrNull()?.let(opensWords::get) ?: 0
        fun SrsDeckData<LetterPracticeType, String>.courseNew(): List<String> {
            val new = learnNew()
            val first = readingFirst.filter { it in new }
            val openers = new.filter { it !in first && opened(it) >= MinWordsOpened }.sortedByDescending(::opened)
            return first + openers + new.filterNot { it in first || it in openers }
        }

        // New cards come from the current level only; reviews from every course level.
        fun kanjiToday(type: LetterPracticeType): TodayCards<String> {
            val left = letterData.dailyProgress.leftoversByPracticeTypeMap[type]
            return TodayCards(
                new = budgeted(
                    letterCurrentDeck?.let { deck -> deck.progressMap[type]?.copy(new = deck.courseNew()) },
                    courseKanjiBudget
                )
                    .map { it to letterCurrentDeck!!.id },
                due = letterCourseDecks.flatMap { deck -> deck.progressMap[type]?.dailyDue.orEmpty().map { it to deck.id } }
                    .distinctBy { it.first }.take(left?.due ?: Int.MAX_VALUE)
            )
        }

        // New words follow the kanji. First the words the kanji open: all their kanji met or new
        // today, those with the newest kanji first. Then words written in kana only, then the rest:
        // those are taught and asked in kana until their kanji are met, then taught once more with
        // them (CourseWordForms). Today's kanji count as met whether or not they have been studied
        // yet, so the order stays the same all day.
        // The unit: today's new kanji, studied first.
        val unitKanji: List<String> = if (holdNewCards) emptyList() else kanjiToday(learnType).new.map { it.first }
        val readableKanji = metKanji + unitKanji.mapNotNull { it.singleOrNull() }
        // Where each kanji comes in its level: a word is as new as its newest kanji.
        val kanjiOrder: Map<Char, Int> = CourseKanjiOrder.sorted(letterCurrentDeck?.items.orEmpty())
            .mapIndexedNotNull { index, letter -> letter.singleOrNull()?.let { it to index } }.toMap()
        val wordWriting = vocabCurrentDeck?.let { wordWritings(it.id, it.items.size) }.orEmpty()
        fun String.isOpened(): Boolean = hasKanji() && !hasUnmetKanji(readableKanji)
        fun wordRank(cardId: Long): Int {
            val written = wordWriting[cardId]
            return when {
                written == null || !written.hasKanji() -> 1
                written.isOpened() -> 0
                else -> 2
            }
        }
        fun newestKanji(cardId: Long): Int =
            wordWriting[cardId]?.takeIf { it.isOpened() }?.maxOfOrNull { kanjiOrder[it] ?: -1 } ?: -1

        // Words first learned in kana whose kanji are all learned now come back without waiting for
        // their next review, which can be weeks off for a word already known: they are taught once
        // more with their kanji ("Now with its kanji") and from then on shown in kanji.
        val wordProgress = appPreferences.courseProgress.get()
        fun wantsKanjiLesson(cardId: Long): Boolean {
            val written = wordWriting[cardId] ?: return false
            val kana = wordKanaCache[cardId] ?: return false
            val key = courseWordKey(written, kana)
            return written.allKanjiMet(metKanji) && key in wordProgress.kanaTaughtWords && key !in wordProgress.kanjiRetaughtWords
        }

        val vocabToday = VocabPracticeType.Flashcard.let { type ->
            val left = vocabData.dailyProgress.leftoversByPracticeTypeMap[type]
            val progress = vocabCurrentDeck?.progressMap?.get(type)
            val kanjiAgain = progress?.done.orEmpty().filter(::wantsKanjiLesson).take(KanjiAgainPerDay)
                .map { it to vocabCurrentDeck!!.id }
            TodayCards(
                new = budgeted(
                    progress?.copy(new = progress.new.sortedWith(compareBy(::wordRank).thenByDescending(::newestKanji))),
                    courseVocabBudget
                )
                    .map { it to vocabCurrentDeck!!.id },
                // Reviews are in the reading quiz (below); here only the words taught again with their kanji.
                due = kanjiAgain
            )
        }

        // Word reviews, in the reading quiz: those due, up to the day's limit, and each learned word's
        // first quiz. The limit counts only quiz cards already due, so the first quizzes come on top
        // of it: cut to it, a word learned yesterday never got its quiz while nothing else was due.
        // They have a pace of their own, FirstQuizzesPerDay, the oldest first: all at once it was 282
        // in a day, and a whole batch again each time a kanji freed the words waiting for it. Each
        // "Study more" adds a day's worth. ComingUp paces them the same way for the charts.
        val firstQuizDays: Map<Long, LocalDate> = paceFirstQuizzes(
            due = vocabCourseDecks.flatMap { deck ->
                val flashcards = deck.progressMap[VocabPracticeType.Flashcard]?.itemsData
                deck.firstWordQuizzes().map { it to (flashcards?.get(it)?.expectedReviewDate ?: today) }
            }.toMap(),
            today = today,
            leftToday = FirstQuizzesPerDay * dayShare -
                    vocabCourseDecks.sumOf { it.progressMap[VocabPracticeType.ReadingPicker]?.newStartedToday ?: 0 }
        )
        val vocabReview = VocabPracticeType.ReadingPicker.let { type ->
            val left = vocabData.dailyProgress.leftoversByPracticeTypeMap[type]
            val reviews = vocabCourseDecks.flatMap { deck ->
                deck.progressMap[type]?.dailyDue.orEmpty().filterNot { waitsForKanji(it) }.map { it to deck.id }
            }.distinctBy { it.first }.take(left?.due ?: Int.MAX_VALUE)
            val reviewed = reviews.map { it.first }.toSet()
            val firstQuizzes = vocabCourseDecks.flatMap { deck -> deck.firstWordQuizzes().map { it to deck.id } }
                .filter { it.first !in reviewed && firstQuizDays[it.first] == today }.distinctBy { it.first }
                .sortedBy { it.first }
            TodayCards(new = emptyList(), due = reviews + firstQuizzes)
        }

        // Your own decks: each has its own daily new cards, shown without repeating the course's.
        // Decks named after a level you haven't reached wait for new cards, as in lockedDecks().
        // Every harder level, also those above a lowered target (see lockedDecks()).
        val lockedLevels = JlptLevel.entries.filter { it.number < currentLevel.number }
        val lockedLetterTitles = lockedLevels.map { "JLPT ${it.label} Kanji" }.toSet()
        val lockedVocabTitles = lockedLevels.map { "JLPT ${it.label} Vocab" }.toSet()
        val courseLetterIds = settings.letterDeckIds.values.toSet() + settings.kanaDeckIds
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

        val kanjiWriting = if (settings.writes) kanjiToday(LetterPracticeType.Writing) else null
        val kanjiRecognition = if (settings.writes) flashcardReviews(letterCourseDecks) else kanjiToday(LetterPracticeType.Reading)
        val ownKanji = ownToday(
            decks = letterData.decks.filter { it.id !in courseLetterIds },
            type = LetterPracticeType.Reading,
            lockedTitles = lockedLetterTitles,
            left = letterData.dailyProgress.leftoversByPracticeTypeMap[LetterPracticeType.Reading],
            newPerDay = if (catchUp) 0 else pacedNew(plan.kanjiPerDay) * dayShare,
            // Kanji the course teaches today aren't offered again from your own decks.
            course = kanjiWriting?.let { TodayCards(it.new + kanjiRecognition.new, kanjiRecognition.due) } ?: kanjiRecognition
        )
        val ownVocab = ownToday(
            decks = vocabData.decks.filter { it.id !in courseVocabIds },
            type = VocabPracticeType.Flashcard,
            lockedTitles = lockedVocabTitles,
            left = vocabData.dailyProgress.leftoversByPracticeTypeMap[VocabPracticeType.Flashcard],
            newPerDay = if (catchUp) 0 else pacedNew(plan.vocabPerDay) * dayShare,
            course = vocabToday
        )

        val currentProgress = levelProgress.firstOrNull { it.level == currentLevel }
        val currentGrammarLeft = currentProgress?.let { it.grammarTotal - it.grammarLearned } ?: 0
        // A passage opens as soon as it can be read: when 95% of its kanji are met (today's
        // count), as reading with ease needs about 95% of a text known. Only the kanji of this
        // level and the easier ones count; harder ones are read from their furigana. Short
        // passages open early in a level, long ones later. Passages of finished levels stay open.
        val taughtKanji: Set<Char> = levelKanji + readableKanji
        fun kanjiToGo(reading: Pair<JlptLevel, ReadingPassage>): Int =
            if (reading.first != currentLevel) 0
            else kanjiToGoBeforeReading(reading.second.text, readableKanji, taughtKanji)
        // The easiest unread passage that can be read now. One passage using kanji still to come
        // used to hold back all the others behind it; it now waits its turn while they are read.
        // When none can be read yet, the one closest to opening is shown with what it waits for.
        val unreadReadings = unreadReadingList.map { it to kanjiToGo(it) }
        val candidateReading = (unreadReadings.firstOrNull { it.second == 0 } ?: unreadReadings.minByOrNull { it.second })
        val readingKanjiToGo = candidateReading?.second?.takeIf { it > 0 }
        val readingHeld = kanaStage || readingKanjiToGo != null
        val nextReading = candidateReading?.first.takeUnless { readingHeld }

        val courseProgress = appPreferences.courseProgress.get()
        val sentencesDone = courseProgress.sentencesDate == today.toString()
        // Each "Study more" today moves on to other sentences for the same kanji.
        val sentenceRound = if (courseProgress.extraDate == today.toString()) courseProgress.extraBatches else 0

        // What one more press would add: a day of the current level, as far as it still has new material.
        val nextExtraBatch = currentProgress?.let { progress ->
            val kanji = min(plan.kanjiPerDay, progress.kanjiTotal - progress.kanjiLearned).coerceAtLeast(0)
            val words = min(plan.vocabPerDay, progress.vocabTotal - progress.vocabLearned).coerceAtLeast(0)
            val grammar = min(plan.grammarPerDay, currentGrammarLeft - (plan.grammarPerDay * dayShare - grammarNewToday)
                .coerceAtLeast(0)).coerceAtLeast(0)
            // A kanji learned by writing also comes back on a flashcard. Grammar is never reviewed.
            val cards = kanji * (if (settings.writes) 2 else 1) + words
            val reviewsPerCard = srsScheduler.reviewsInFirstDays(timeUtils.now())
            ExtraBatch(kanji = kanji, words = words, grammar = grammar, reviewsThisWeek = cards * reviewsPerCard)
                .takeIf { kanji + words + grammar > 0 || nextReading != null }
        }.takeUnless { holdNewCards }

        val streaks = reviewHistory.getStreaks(resetTime).withDays(appPreferences.otherStudyDates())
            .withRestDays(today)

        // Reading keeps pace with the level: its passages are spread over the days the level has
        // left, as kanji and words are, so they're read by the time it is learned. Passages left
        // from levels already learned come on top, a couple a day, until they're read.
        val readingBacklog = levelProgress.filter { it.level.number > currentLevel.number }
            .sumOf { (it.readingTotal - it.readingDone).coerceAtLeast(0) }
        pacedReadingGoal = (plan.readingPerDay + min(ReadingCatchUpPerDay, readingBacklog))
            .coerceAtMost(settings.maxReadingPerDay ?: Int.MAX_VALUE).coerceAtLeast(1)

        CourseDashboard(
            settings = settings,
            target = target,
            examDate = examDate,
            plan = plan,
            currentLevel = currentLevel,
            kanjiRecognition = kanjiRecognition,
            kanjiWriting = kanjiWriting,
            vocab = vocabToday,
            vocabReview = vocabReview,
            grammarNewLeft = if (holdNewCards) 0 else (plan.grammarPerDay * dayShare - grammarNewToday).coerceAtLeast(0)
                .coerceAtMost(currentGrammarLeft),
            nextReading = nextReading,
            // The day's paced passages, plus one for each extra day studied.
            readingDoneToday = readingProgress.readsToday() >= readingGoalToday(),
            readingLeftToday = (readingGoalToday() - readingProgress.readsToday()).coerceAtLeast(0),
            levels = levelProgress,
            ownKanji = ownKanji,
            ownVocab = ownVocab,
            extraBatchesToday = extra,
            nextExtraBatch = nextExtraBatch,
            kana = kanaToday,
            kanaReview = kanaReview,
            kanaStage = kanaStage,
            readingKanjiToGo = readingKanjiToGo.takeUnless { kanaStage },
            passageKanjiToGo = unreadReadings.filter { it.second > 0 }.associate { it.first.second.id to it.second },
            catchUp = if (catchUp) CatchUp(reviews = reviewsWaiting, resumesBelow = resumesBelow) else null,
            streak = streaks.currentStreak(today),
            longestStreak = streaks.maxOfOrNull { it.length } ?: 0,
            unitKanji = unitKanji,
            // Named as the lesson will show them now: in kana while today's kanji aren't studied yet.
            unlockedWords = vocabToday.new.mapNotNull { (cardId, _) ->
                wordWriting[cardId]?.takeIf { it.isOpened() }?.let { written ->
                    if (!written.allKanjiMet(metKanji)) wordKanaCache[cardId] ?: written else written
                }
            }.distinct(), // 一日 is two words (いちにち, ついたち) but one to read
            unitSentences = if (holdNew || sentencesDone) emptyList() else unitSentences(kanjiOrder, readableKanji, today, sentenceRound),
            sentencesDoneToday = sentencesDone,
            dialogue = if (holdNew) null else dayDialogue(currentLevel, today)
        )
    }

    /**
     * The unit's sentences: up to [UnitSentenceCount] short example sentences, each with one kanji the
     * learner can read and no kanji they haven't met. A few are for the newest kanji; the rest for kanji
     * learned before, a different few each day, so older kanji keep coming up. Each kanji's sentence
     * changes from day to day too ([today]), going round all it has. The same all day, before and after
     * the lessons; a "Study more" [round] moves on to the next ones.
     */
    private suspend fun unitSentences(kanjiOrder: Map<Char, Int>, readable: Set<Char>, today: LocalDate, round: Int = 0): List<UnitSentence> {
        val learned = readable.filter { it in kanjiOrder }.sortedByDescending { kanjiOrder[it] }
        val newest = learned.take(NewestSentenceKanji)
        val older = learned.drop(NewestSentenceKanji)
        val day = today.toEpochDays().toInt()
        val others = if (older.isEmpty()) emptyList()
        else (0 until minOf(UnitSentenceCount - newest.size, older.size)).map { i ->
            older[((day + round) * (UnitSentenceCount - NewestSentenceKanji) + i).mod(older.size)]
        }
        val picked = mutableListOf<UnitSentence>()
        for (kanji in (newest + others).distinct()) {
            // Short ones, a different one each day, going round when a kanji has few.
            val fitting = appDataRepository.getSentencesWithText(kanji.toString(), 0, 80)
                .filter { it.value.length in 5..26 && !it.value.hasUnmetKanji(readable) && picked.none { p -> p.sentence.value == it.value } }
                .sortedBy { it.value.length }
            if (fitting.isEmpty()) continue
            // Each is asked as on the test: the word with the kanji underlined, its reading picked
            // from four. Reading them alone taught little. Sentences whose word can't be asked
            // (a reading the dictionary doesn't agree with) give way to the next that can.
            val start = (day + round).mod(fitting.size)
            val tried = (fitting.indices).map { fitting[(start + it) % fitting.size] }.take(8)
            val asked = tried.firstNotNullOfOrNull { sentence ->
                readingQuestion(sentence, kanji, appDataRepository)?.let { UnitSentence(sentence, it) }
            }
            picked += asked ?: UnitSentence(fitting[start])
        }
        return picked
    }

    /** A conversation a day, going round the level's two-person conversations in order. */
    private suspend fun dayDialogue(level: JlptLevel, today: LocalDate): DayDialogue? {
        val talks = content.listeningItems(level).filter { item ->
            item.type == "point" && item.lines.map { it.speaker }.distinct().size >= 2
        }
        if (talks.isEmpty()) return null
        val progress = appPreferences.courseProgress.get()
        val item = talks[progress.dialogueNext.mod(talks.size)]
        val done = dialoguesToday(progress, today.toString()) >= dialogueGoalToday(progress, today.toString())
        return DayDialogue(item.id, level, item.situationEn.ifBlank { "A conversation" }, done)
    }

    private fun dialoguesToday(progress: CourseProgress, today: String): Int =
        if (progress.dialogueDate == today) progress.dialogueCountToday.coerceAtLeast(1) else 0

    /** One dialogue a day, or as many as "Study more" asked for today. */
    private fun dialogueGoalToday(progress: CourseProgress, today: String): Int =
        if (progress.extraDate == today && progress.dialogueGoal > 0) progress.dialogueGoal else 1

    /** Today's passages, paced to the level (worked out in [dashboard]); at least one. */
    private var pacedReadingGoal = 1

    /** The day's paced passages, or as many as "Study more" asked for today. */
    private suspend fun readingGoalToday(): Int {
        val progress = appPreferences.courseProgress.get()
        val today = currentStudyDate(appPreferences, timeUtils).toString()
        return when {
            progress.extraDate != today -> pacedReadingGoal
            progress.readingGoal > 0 -> maxOf(progress.readingGoal, pacedReadingGoal)
            else -> pacedReadingGoal + progress.extraBatches // asked for before goals were kept
        }
    }

    /** The day's dialogue was opened: it counts as done, and the next one comes up next time. */
    suspend fun markDialogueDone() = withContext(Dispatchers.IO) {
        val progress = appPreferences.courseProgress.get()
        val today = currentStudyDate(appPreferences, timeUtils).toString()
        appPreferences.courseProgress.set(
            progress.copy(
                dialogueDate = today,
                dialogueCountToday = dialoguesToday(progress, today) + 1,
                dialogueNext = progress.dialogueNext + 1
            )
        )
        courseChanges.notifyChanged()
    }

    /** Every question of these listening items was asked, so they show as done on the level's listening list. */
    suspend fun markListeningDone(itemIds: Collection<String>) = withContext(Dispatchers.IO) {
        if (itemIds.isEmpty()) return@withContext
        val progress = appPreferences.courseProgress.get()
        if (progress.listeningDone.containsAll(itemIds)) return@withContext
        appPreferences.courseProgress.set(progress.copy(listeningDone = progress.listeningDone + itemIds))
        courseChanges.notifyChanged()
    }

    /** Ids of the listening items finished so far. */
    suspend fun listeningDoneIds(): Set<String> = withContext(Dispatchers.IO) { appPreferences.courseProgress.get().listeningDone }

    /** The unit's sentences were read: they count as done for today. */
    suspend fun markSentencesDone() = withContext(Dispatchers.IO) {
        val progress = appPreferences.courseProgress.get()
        appPreferences.courseProgress.set(progress.copy(sentencesDate = currentStudyDate(appPreferences, timeUtils).toString()))
        courseChanges.notifyChanged()
    }

    /** The day's new cards at the course pace; once the course has none left, the app's usual few. */
    private fun pacedNew(perDay: Int): Int = perDay.takeIf { it > 0 } ?: DefaultPracticeLimit.new

    /**
     * The course hands out its own new cards at its own pace, so it leaves the Daily limits
     * page alone; it used to rewrite those limits every time the Study tab opened, undoing
     * whatever was saved there. The one thing it needs is room for reviews, which cover every
     * level started: when the course starts, the review limits are raised if they are low.
     */
    private suspend fun ensureReviewRoom() {
        val current = dailyLimitManager.getConfiguration()
        fun PracticeLimit.withRoom(due: Int) = copy(due = max(this.due, due))
        val updated = current.copy(
            letterCombinedLimit = current.letterCombinedLimit.withRoom(300),
            letterSeparatedLimit = current.letterSeparatedLimit.mapValues { it.value.withRoom(300) },
            vocabCombinedLimit = current.vocabCombinedLimit.withRoom(500),
            vocabSeparatedLimit = current.vocabSeparatedLimit.mapValues { it.value.withRoom(500) }
        )
        if (updated != current) {
            dailyLimitManager.update(isEnabled = dailyLimitManager.isEnabled(), configuration = updated)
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
        // One more passage and one more dialogue than what is already read today, wherever it was read.
        val readingGoal = maxOf(readingProgress.readsToday(), readingGoalToday()) + 1
        val dialogueGoal = maxOf(dialoguesToday(progress, today), dialogueGoalToday(progress, today)) + 1
        appPreferences.courseProgress.set(
            progress.copy(
                extraDate = today, extraBatches = count, readingGoal = readingGoal, dialogueGoal = dialogueGoal,
                // The extra kanji bring sentences of their own: Sentences opens again, as Reading and Dialogue do.
                sentencesDate = progress.sentencesDate.takeIf { it != today }
            )
        )
        courseChanges.notifyChanged()
    }

    // endregion

    // region Grammar session

    /**
     * Today's grammar: new points in course order up to the day's quota. Grammar is learned once
     * and never comes back as a review. With [pointIds], exactly those points instead.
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
            val levels = dashboard.settings.levels
            val all = levels.flatMap { level -> content.grammar(level).map { level to it } }
            // New points only from the level being learned. Of the
            // next few in course order, those whose examples hold the fewest kanji not met yet
            // come first, so a grammar lesson shows words the learner can read.
            // Words not studied yet count the same way: a lesson should use words the learner knows.
            val known = knownKanji.get().orEmpty()
            fun unmetKanji(point: GrammarPoint): Int =
                point.examples.flatMap { example -> example.ja.filter { it.isKanji() && it !in known }.toList() }.distinct().size
            val ahead = all
                .filter { (level, point) -> level == dashboard.currentLevel && point.id !in cards }
                .take(GrammarLookAhead.coerceAtLeast(dashboard.grammarNewLeft))
            val unmet = ahead.associate { (_, point) ->
                point.id to unmetKanji(point) + knownWords.countNew(point.examples.flatMap { it.words }.distinct())
            }
            val new = ahead
                .sortedBy { (_, point) -> unmet[point.id] }
                .take(dashboard.grammarNewLeft)
                .map { (level, point) -> GrammarSessionItem(level, point.withEasiestQuizFirst(), isNew = true) }
            new
        }

    /** The point with its quiz items ordered by how many words in them are new, fewest first. */
    private suspend fun GrammarPoint.withEasiestQuizFirst(): GrammarPoint {
        val counts = quiz.map { knownWords.countNew(it.words) }
        return copy(quiz = quiz.indices.sortedBy { counts[it] }.map { quiz[it] })
    }

    // endregion

}
