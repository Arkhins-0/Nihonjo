package com.arkhins.nihonjo.core.course

import kotlinx.datetime.Clock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.srs.VocabPracticeType
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract

/**
 * Which words the learner has studied, so course sentences can give the meaning of the rest
 * before asking about them. A word counts once it has a card in any word practice, or when its
 * level was skipped at the start of the course.
 *
 * Only while the course runs, like [KnownKanji]: without one nothing is assumed new.
 */
class KnownWords(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val srsCardRepository: SrsCardRepository,
    private val appDataRepository: AppDataRepository
) {

    private val mutex = Mutex()
    private var cached: Set<Long>? = null
    private var cachedAt = 0L

    /** Dictionary entry ids of the words studied, or null when no course runs. */
    suspend fun get(): Set<Long>? = mutex.withLock {
        appPreferences.courseSettings.get() ?: return@withLock null
        val now = Clock.System.now().toEpochMilliseconds()
        cached?.takeIf { now - cachedAt < CacheMillis }?.let { return@withLock it }
        val settings = appPreferences.courseSettings.get() ?: return@withLock null
        val wordTypes = VocabPracticeType.srsPracticeTypeValues.toSet()
        val studied = srsCardRepository.getAll().keys
            .filter { it.practiceType in wordTypes }
            .mapNotNull { it.itemKey.toLongOrNull() }
        val skipped = settings.skippedLevels.flatMap { appDataRepository.getImportDeckWords(it.dbValue) }.map { it.id }
        (studied + skipped).toSet().also {
            cached = it
            cachedAt = now
        }
    }

    /** Of [words], those not studied yet, in order. Empty when no course runs. */
    suspend fun newOf(words: List<SentenceWord>): List<SentenceWord> {
        if (words.isEmpty()) return emptyList()
        val known = get() ?: return emptyList()
        val forms = appDataRepository.findWordForms(words.flatMap { listOf(it.w, it.r) })
        return words.filter { word ->
            // The written form says which word it is; the reading only when nothing has that spelling.
            val entries = forms[word.w].orEmpty().ifEmpty { forms[word.r].orEmpty() }
            entries.none { it.entryId in known }
        }
    }

    /** How many of [words] are new: for putting the easiest sentences first. */
    suspend fun countNew(words: List<SentenceWord>): Int = newOf(words).size

    private companion object {
        const val CacheMillis = 60_000L
    }

}
