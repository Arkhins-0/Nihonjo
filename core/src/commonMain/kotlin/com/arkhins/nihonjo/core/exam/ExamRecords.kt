package com.arkhins.nihonjo.core.exam

import com.arkhins.nihonjo.core.course.markStudiedToday
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import com.arkhins.nihonjo.core.course.GrammarReviewManager
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.srs.SrsScheduler
import com.arkhins.nihonjo.core.srs.VocabPracticeType
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlin.time.Duration

/** Finished tests, stored with the settings so they go into backups and sync. */
class ExamHistoryManager(
    private val appPreferences: PreferencesContract.AppPreferences
) {

    private val changes = MutableStateFlow(0)
    val changesFlow: Flow<Int> = changes

    suspend fun history(): ExamHistory = appPreferences.examHistory.get()

    suspend fun save(attempt: ExamAttempt) {
        appPreferences.examHistory.set(history().plus(attempt))
        appPreferences.markStudiedToday()
        changes.value++
    }

    /** The unfinished test, if one was left open: its questions and, when they belong to it, its answers. */
    suspend fun inProgress(): InProgressExam? {
        val saved = runCatching { appPreferences.examInProgress.get() }.getOrNull() ?: return null
        if (saved.exam.questions.isEmpty()) return null
        val answers = runCatching { appPreferences.examInProgressAnswers.get() }.getOrNull()
            ?.takeIf { it.startedAt == saved.startedAt }
        return InProgressExam(
            exam = saved.exam,
            answers = answers?.answers.orEmpty(),
            flagged = answers?.flagged.orEmpty(),
            current = answers?.current ?: 0,
            startedAt = saved.startedAt,
            played = answers?.played.orEmpty(),
            period = answers?.period ?: 0,
            periodStartedAt = answers?.periodStartedAt?.takeIf { it > 0 } ?: saved.startedAt,
            breakUntil = answers?.breakUntil,
            spent = answers?.spent.orEmpty()
        )
    }

    // region Redo my mistakes

    suspend fun mistakes(): MistakeBank = appPreferences.examMistakes.get()

    /** Up to [MistakeBank.TestSize] mistakes at [level], oldest first, in the paper's section order. */
    suspend fun mistakeQuestions(level: Int): List<ExamQuestion> =
        mistakes().entries.filter { it.level == level }
            .sortedBy { it.addedAt }
            .take(MistakeBank.TestSize)
            .map { it.question }
            .sortedBy { it.section.ordinal }

    /**
     * After a test: wrong answers go in (or start their count again); in a redo test, right answers
     * count towards leaving, and leave at [MistakeBank.RightToClear].
     */
    suspend fun recordMistakes(exam: Exam, answers: Map<String, List<Int>>, at: Long) {
        val level = exam.config.levelNumber
        val byKey = mistakes().entries.associateBy { it.key }.toMutableMap()
        exam.questions.forEach { question ->
            val key = question.mistakeKey
            val existing = byKey[key]
            if (question.isCorrect(answers[question.id])) {
                if (existing != null && exam.config.redo) {
                    val right = existing.right + 1
                    if (right >= MistakeBank.RightToClear) byKey.remove(key) else byKey[key] = existing.copy(right = right)
                }
            } else {
                byKey[key] = MistakeEntry(
                    key = key, level = level,
                    question = question.copy(id = ""),
                    right = 0, addedAt = existing?.addedAt ?: at
                )
            }
        }
        val kept = byKey.values.sortedByDescending { it.addedAt }.take(MistakeBank.MaxEntries)
        appPreferences.examMistakes.set(MistakeBank(kept))
        changes.value++
    }

    // endregion

    /** A new test: its questions are written once here. */
    suspend fun startInProgress(exam: Exam, startedAt: Long) {
        appPreferences.examInProgressAnswers.set(null)
        appPreferences.examInProgress.set(SavedExam(exam, startedAt))
        changes.value++
    }

    /** What each tap writes: only the answers, flags and position. */
    suspend fun saveAnswers(answers: SavedAnswers) {
        appPreferences.examInProgressAnswers.set(answers)
    }

    suspend fun clearInProgress() {
        if (appPreferences.examInProgress.get() == null && appPreferences.examInProgressAnswers.get() == null) return
        appPreferences.examInProgress.set(null)
        appPreferences.examInProgressAnswers.set(null)
        changes.value++
    }

}

/** How many mistakes went back to review, and how many weren't studied yet so stayed out. */
data class MistakesSent(val sent: Int, val notStudied: Int)

/**
 * Sends wrong answers back to review, the way practice does with "Again": the card goes into
 * relearning and shows in today's reviews. Only items already studied are touched; new items
 * keep their place in the new-card flow and don't count against today's limits. No review
 * history is added for kanji and words, since a test isn't a practice session.
 */
class ExamMistakes(
    private val srsCards: SrsCardRepository,
    private val srsScheduler: SrsScheduler,
    private val grammarReviews: GrammarReviewManager,
    private val timeUtils: TimeUtils
) {

    suspend fun sendToReview(sources: List<ExamSource>): MistakesSent = withContext(Dispatchers.IO) {
        var sent = 0
        var notStudied = 0
        var grammarIds: Set<String>? = null

        sources.distinct().forEach { source ->
            val done = when (source) {
                is ExamSource.Kanji -> again(
                    listOf(LetterPracticeType.Reading, LetterPracticeType.Writing).map { it.toSrsKey(source.character) }
                )

                is ExamSource.Word -> again(
                    listOf(VocabPracticeType.Flashcard, VocabPracticeType.ReadingPicker, VocabPracticeType.Writing)
                        .map { it.toSrsKey(source.id) }
                )

                is ExamSource.Grammar -> {
                    val ids = grammarIds ?: grammarReviews.learnedIds().also { grammarIds = it }
                    if (source.pointId in ids) {
                        grammarReviews.record(source.pointId, correct = false, mistakes = 1, duration = Duration.ZERO)
                        true
                    } else false
                }

                ExamSource.None -> null
            }
            when (done) {
                true -> sent++
                false -> notStudied++
                null -> Unit
            }
        }
        MistakesSent(sent, notStudied)
    }

    /** Marks the first existing card among [keys] as forgotten. False when none exists yet. */
    private suspend fun again(keys: List<com.arkhins.nihonjo.core.srs.SrsCardKey>): Boolean {
        for (key in keys) {
            val existing = srsCards.get(key) ?: continue
            srsCards.update(key, srsScheduler.answers(existing, timeUtils.now()).again.card)
            return true
        }
        return false
    }

}
