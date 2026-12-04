package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.use_case

import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.DictionaryWordRef
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.DictionaryWord

/** Gives each word its JLPT level, read in one go for the whole page. */
internal suspend fun AppDataRepository.withLevels(
    words: List<JapaneseWord>,
    knownLevels: Map<Long, String> = emptyMap()
): List<DictionaryWord> {
    val missing = words.map { it.id }.filter { it !in knownLevels }
    val found = if (missing.isEmpty()) emptyMap() else getJlptLevels(missing)
    val levels = knownLevels + found
    return words.map { DictionaryWord(it, levels[it.id]) }
}

/** Reads the full words for some refs, with their levels. */
internal suspend fun AppDataRepository.loadDictionaryWords(
    refs: List<DictionaryWordRef>,
    meaning: String?
): List<DictionaryWord> {
    val words = getWordsFromRefs(refs, meaning)
    val known = refs.mapNotNull { ref -> ref.level?.let { ref.id to it } }.toMap()
    return withLevels(words, known)
}

/** Adds whole-dictionary matches for an English [meaning] after the words already found. */
internal suspend fun AppDataRepository.withWideSearch(
    refs: List<DictionaryWordRef>,
    meaning: String
): List<DictionaryWordRef> {
    val listed = refs.map { it.id }.toSet()
    // Ask for enough that the ones already listed can be dropped and still leave a full page.
    val limit = SearchScreenContract.WideSearchLimit + listed.size.coerceAtMost(300)
    val more = searchAllWordsByMeaning(meaning, limit)
        .filter { it.id !in listed }
        .distinctBy { it.id }
        .take(SearchScreenContract.WideSearchLimit)
    return refs + more
}
