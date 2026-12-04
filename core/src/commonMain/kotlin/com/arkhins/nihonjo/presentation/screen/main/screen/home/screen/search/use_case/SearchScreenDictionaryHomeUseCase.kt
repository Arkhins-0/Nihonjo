package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.use_case

import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract

/** The dictionary before typing: word of the day, recent searches and the JLPT lists. */
class SearchScreenDictionaryHomeUseCase(
    private val appDataRepository: AppDataRepository,
    private val appPreferences: PreferencesContract.AppPreferences
) : SearchScreenContract.DictionaryHomeUseCase {

    override suspend fun load(): SearchScreenContract.DictionaryHome {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        val wordOfTheDay = runCatching { appDataRepository.getWordOfTheDay(today.toEpochDays().toLong()) }
            .onFailure { Logger.e(it.message ?: it.stackTraceToString()) }
            .getOrNull()
        val sizes = appDataRepository.getJlptDeckSizes()
        return SearchScreenContract.DictionaryHome(
            wordOfTheDay = wordOfTheDay,
            recentSearches = recentSearches(),
            levels = (5 downTo 1).map { "N$it" to (sizes["n$it"] ?: 0) },
            wordCount = appDataRepository.getWordCount()
        )
    }

    override suspend fun recentSearches(): List<String> =
        appPreferences.dictionaryRecentSearches.get()

    override suspend fun rememberSearch(query: String): List<String> {
        val text = query.trim()
        val current = appPreferences.dictionaryRecentSearches.get()
        if (text.isEmpty()) return current
        val updated = (listOf(text) + current.filterNot { it.equals(text, ignoreCase = true) })
            .take(SearchScreenContract.RecentSearchesCount)
        if (updated != current) appPreferences.dictionaryRecentSearches.set(updated)
        return updated
    }

    override suspend fun clearRecentSearches() {
        appPreferences.dictionaryRecentSearches.set(emptyList())
    }

}
