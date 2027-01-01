package com.arkhins.nihonjo.core.sync.use_case

import com.arkhins.nihonjo.core.course.KeptStudyDays
import com.arkhins.nihonjo.core.ApiRequestIssue
import com.arkhins.nihonjo.core.backup.BackupManager
import com.arkhins.nihonjo.core.course.ConfusionNotes
import com.arkhins.nihonjo.core.course.CourseProgress
import com.arkhins.nihonjo.core.course.CourseSettings
import com.arkhins.nihonjo.core.exam.ExamHistory
import com.arkhins.nihonjo.core.file.PlatformFileHandler
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.reader.ReaderSentenceBook
import com.arkhins.nihonjo.core.srs.SrsPracticeType
import com.arkhins.nihonjo.core.sync.SyncBackupFileProvider
import com.arkhins.nihonjo.core.user_data.database.UserDataDatabaseContract
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.core.userdata.db.Fsrs_card
import com.arkhins.nihonjo.core.userdata.db.Letter_deck
import com.arkhins.nihonjo.core.userdata.db.Letter_deck_entry
import com.arkhins.nihonjo.core.userdata.db.Review_history
import com.arkhins.nihonjo.core.userdata.db.Text_analysis
import com.arkhins.nihonjo.core.userdata.db.Vocab_deck
import com.arkhins.nihonjo.core.userdata.db.Vocab_deck_entry

/**
 * "Keep both" on a sync conflict: the account's copy and this device's are joined, then the
 * result is uploaded so every device gets it.
 *
 * Decks with the same name become one deck holding the cards of both; every review from each side
 * is kept, and each card keeps the memory state of its latest review. Reading scores, exam results,
 * confusion notes, the words taught in kana, saved sentences, days studied without reviews and kanji
 * marked as known are joined too. Other settings come from the account.
 *
 * This device's data is saved to a file first and put back if any step fails, so a failed merge
 * leaves the device as it was.
 */
interface MergeSyncDataUseCase {
    suspend operator fun invoke(): MergeSyncResult
}

sealed interface MergeSyncResult {
    data object Success : MergeSyncResult
    data class Fail(val issue: ApiRequestIssue) : MergeSyncResult
}

class DefaultMergeSyncDataUseCase(
    private val userDataDatabaseManager: UserDataDatabaseContract.Manager,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val applyRemoteSyncDataUseCase: ApplyRemoteSyncDataUseCase,
    private val uploadSyncDataUseCase: UploadSyncDataUseCase,
    private val backupManager: BackupManager,
    private val syncBackupFileProvider: SyncBackupFileProvider,
    private val platformFileHandler: PlatformFileHandler
) : MergeSyncDataUseCase {

    private class LocalData(
        val letterDecks: List<Letter_deck>,
        val letterEntries: List<Letter_deck_entry>,
        val vocabDecks: List<Vocab_deck>,
        val vocabEntries: List<Vocab_deck_entry>,
        val fsrsCards: List<Fsrs_card>,
        val reviews: List<Review_history>,
        val textAnalysis: List<Text_analysis>,
        val courseSettings: CourseSettings?,
        val courseProgress: CourseProgress,
        val examHistory: ExamHistory,
        val confusionNotes: ConfusionNotes,
        val readerSentences: ReaderSentenceBook,
        val otherStudyDays: List<String>,
        val knownLetters: Set<String>
    )

    override suspend fun invoke(): MergeSyncResult {
        Logger.logMethod()
        val safetyCopy = syncBackupFileProvider.mergeSafetyCopy()

        val local = try {
            backupManager.backupTo(safetyCopy)
            readLocal()
        } catch (e: Exception) {
            platformFileHandler.delete(safetyCopy)
            return MergeSyncResult.Fail(ApiRequestIssue.classify(e))
        }

        // The account's copy replaces this device's; nothing changed yet if this fails.
        when (val applied = applyRemoteSyncDataUseCase()) {
            ApplySyncResult.Success -> Unit
            is ApplySyncResult.Fail -> {
                platformFileHandler.delete(safetyCopy)
                return MergeSyncResult.Fail(applied.issue)
            }
        }

        try {
            mergeDatabase(local)
            mergePreferences(local)
        } catch (e: Exception) {
            Logger.d("merge failed, putting this device's data back: $e")
            runCatching { backupManager.restoreFrom(safetyCopy) }
                .onFailure { Logger.d("could not put the data back: $it") }
            platformFileHandler.delete(safetyCopy)
            return MergeSyncResult.Fail(ApiRequestIssue.classify(e))
        }
        platformFileHandler.delete(safetyCopy)

        // The joined data is now on this device; uploading it makes it the account's copy too.
        return when (val uploaded = uploadSyncDataUseCase()) {
            UploadSyncDataResult.Success -> MergeSyncResult.Success
            is UploadSyncDataResult.Fail -> MergeSyncResult.Fail(uploaded.issue)
        }
    }

    private suspend fun readLocal(): LocalData {
        val tables = userDataDatabaseManager.readTransaction {
            listOf(
                getAllLetterDecks().executeAsList(),
                getAllLetterDeckEntries().executeAsList(),
                getVocabDecks().executeAsList(),
                getVocabDeckEntries().executeAsList(),
                getFsrsCards().executeAsList(),
                getAllReviewHistory().executeAsList(),
                getAllTextAnalysisData().executeAsList()
            )
        }
        @Suppress("UNCHECKED_CAST")
        return LocalData(
            letterDecks = tables[0] as List<Letter_deck>,
            letterEntries = tables[1] as List<Letter_deck_entry>,
            vocabDecks = tables[2] as List<Vocab_deck>,
            vocabEntries = tables[3] as List<Vocab_deck_entry>,
            fsrsCards = tables[4] as List<Fsrs_card>,
            reviews = tables[5] as List<Review_history>,
            textAnalysis = tables[6] as List<Text_analysis>,
            courseSettings = appPreferences.courseSettings.get(),
            courseProgress = appPreferences.courseProgress.get(),
            examHistory = appPreferences.examHistory.get(),
            confusionNotes = appPreferences.confusionNotes.get(),
            readerSentences = appPreferences.readerSentences.get(),
            otherStudyDays = appPreferences.otherStudyDays.get(),
            knownLetters = appPreferences.knownItems.get().letters
        )
    }

    /** This device's deck ids to the merged ones, from the last [mergeDatabase]. */
    private var letterDeckIds: Map<Long, Long> = emptyMap()
    private var vocabDeckIds: Map<Long, Long> = emptyMap()

    private suspend fun mergeDatabase(local: LocalData) {
        userDataDatabaseManager.writeTransaction {
            // Letter decks: one with the same name takes this device's characters.
            val letterByName = getAllLetterDecks().executeAsList().associate { it.name to it.id }.toMutableMap()
            val letterIds = local.letterDecks.associate { deck ->
                deck.id to letterByName.getOrPut(deck.name) {
                    insertLetterDeck(deck.name)
                    getLastInsertRowId().executeAsOne()
                }
            }
            local.letterEntries.forEach { entry ->
                val deckId = letterIds[entry.deck_id] ?: return@forEach
                insertOrIgnoreLetterDeckEntry(entry.character, deckId)
            }

            // Word decks: the same, with a card added only when the deck doesn't hold that word yet.
            val vocabByTitle = getVocabDecks().executeAsList().associate { it.title to it.id }.toMutableMap()
            val vocabIds = local.vocabDecks.associate { deck ->
                deck.id to vocabByTitle.getOrPut(deck.title) {
                    insertVocabDeck(deck.title)
                    getLastInsertRowId().executeAsOne()
                }
            }
            val heldWords = getVocabDeckEntries().executeAsList()
                .map { listOf(it.deck_id, it.kanji_reading, it.kana_reading, it.word_id) }
                .toMutableSet()
            local.vocabEntries.forEach { entry ->
                val deckId = vocabIds[entry.deck_id] ?: return@forEach
                val word = listOf(deckId, entry.kanji_reading, entry.kana_reading, entry.word_id)
                if (heldWords.add(word)) {
                    insertVocabDeckEntry(deckId, entry.kanji_reading, entry.kana_reading, entry.meaning, entry.word_id)
                }
            }

            // Reviews: every one from both sides; one at the same moment is the same review.
            local.reviews.forEach { review ->
                val deckId = when (review.practice_type) {
                    in LetterTypes -> letterIds[review.deck_id] ?: review.deck_id
                    in VocabTypes -> vocabIds[review.deck_id] ?: review.deck_id
                    else -> review.deck_id
                }
                insertOrIgnoreReview(
                    review.key, review.practice_type, review.timestamp, review.duration,
                    review.grade, review.mistakes, deckId
                )
            }

            // A card's memory state comes from whichever side reviewed it last.
            val accountCards = getFsrsCards().executeAsList().associateBy { it.key to it.practice_type }
            local.fsrsCards.forEach { card ->
                val other = accountCards[card.key to card.practice_type]
                if (other == null || card.last_review > other.last_review) upsertFsrsCard(card)
            }

            // Texts read in the reader: one with the same text and time is already there.
            val heldTexts = getAllTextAnalysisData().executeAsList().map { it.text to it.timestamp }.toMutableSet()
            local.textAnalysis.forEach { text ->
                if (heldTexts.add(text.text to text.timestamp)) {
                    insertTextAnalysisData(text.text, text.timestamp, text.translation, text.annotatedTextJson)
                }
            }

            letterDeckIds = letterIds
            vocabDeckIds = vocabIds
        }
    }

    private suspend fun mergePreferences(local: LocalData) {
        // A course only on this device comes along, pointing at its decks' merged ids.
        if (appPreferences.courseSettings.get() == null && local.courseSettings != null) {
            val course = local.courseSettings
            appPreferences.courseSettings.set(
                course.copy(
                    letterDeckIds = course.letterDeckIds.mapValues { (_, id) -> letterDeckIds[id] ?: id },
                    vocabDeckIds = course.vocabDeckIds.mapValues { (_, id) -> vocabDeckIds[id] ?: id },
                    kanaDeckIds = course.kanaDeckIds.map { letterDeckIds[it] ?: it }
                )
            )
        }

        val progress = appPreferences.courseProgress.get()
        val scores = progress.readingScores.toMutableMap()
        local.courseProgress.readingScores.forEach { (id, score) -> scores[id] = maxOf(score, scores[id] ?: 0) }
        appPreferences.courseProgress.set(
            progress.copy(
                readingScores = scores,
                kanaTaughtWords = progress.kanaTaughtWords + local.courseProgress.kanaTaughtWords,
                kanjiRetaughtWords = progress.kanjiRetaughtWords + local.courseProgress.kanjiRetaughtWords,
                listeningDone = progress.listeningDone + local.courseProgress.listeningDone
            )
        )

        val exams = appPreferences.examHistory.get()
        appPreferences.examHistory.set(
            ExamHistory(
                (exams.attempts + local.examHistory.attempts)
                    .distinctBy { it.finishedAt to it.title }
                    .sortedByDescending { it.finishedAt }
                    .take(ExamHistory.MaxAttempts)
            )
        )

        val notes = appPreferences.confusionNotes.get().entries.associateBy { it.key }.toMutableMap()
        local.confusionNotes.entries.forEach { mine ->
            val theirs = notes[mine.key]
            notes[mine.key] = if (theirs == null) mine else theirs.copy(
                count = maxOf(theirs.count, mine.count),
                lastAt = maxOf(theirs.lastAt, mine.lastAt)
            )
        }
        appPreferences.confusionNotes.set(ConfusionNotes(notes.values.sortedByDescending { it.lastAt }))

        // Sentences saved in Read anything: both sides', the later one for a word saved on both.
        appPreferences.readerSentences.set(appPreferences.readerSentences.get().mergedWith(local.readerSentences))

        // Days studied without card reviews (tests, listening) on either side, so no streak breaks.
        appPreferences.otherStudyDays.set(
            (appPreferences.otherStudyDays.get() + local.otherStudyDays).distinct().sorted().takeLast(KeptStudyDays)
        )
        // Kanji marked as known on either side. Words marked known are kept by card id, which a merge
        // renumbers, so those stay as the account has them.
        val known = appPreferences.knownItems.get()
        appPreferences.knownItems.set(known.copy(letters = known.letters + local.knownLetters))
    }

    private companion object {
        val LetterTypes = setOf(SrsPracticeType.LetterWriting.value, SrsPracticeType.LetterReading.value)
        val VocabTypes = setOf(
            SrsPracticeType.VocabFlashcard.value,
            SrsPracticeType.VocabReadingPicker.value,
            SrsPracticeType.VocabWriting.value
        )
    }

}
