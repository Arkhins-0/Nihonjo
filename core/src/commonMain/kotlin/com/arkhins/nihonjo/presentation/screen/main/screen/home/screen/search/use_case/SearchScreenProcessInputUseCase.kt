package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.use_case

import androidx.compose.runtime.mutableStateOf
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.japanese.Romaji
import com.arkhins.nihonjo.core.japanese.isKana
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.WordResults
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.WordSource

class SearchScreenProcessInputUseCase(
    private val appDataRepository: AppDataRepository
) : SearchScreenContract.ProcessInputUseCase {

    override suspend fun process(
        input: String
    ): SearchScreenContract.ScreenState {
        if (input.isBlank()) return emptyState(input)
        if (Romaji.isLatin(input)) return processLatin(input)

        val knownCharacters = input.mapNotNull {
            val charString = it.toString()
            val areStrokesAvailable = appDataRepository.getStrokes(charString).isNotEmpty()

            val isKnown = areStrokesAvailable && when {
                it.isKana() -> true
                else -> appDataRepository.getReadings(charString).isNotEmpty()
            }

            if (isKnown) charString else null
        }

        val wordsCount = appDataRepository.getWordsWithTextCount(input)
        val words = appDataRepository.getWordsWithText(
            text = input,
            limit = SearchScreenContract.InitialWordsCount
        )

        return SearchScreenContract.ScreenState(
            isLoading = false,
            characters = knownCharacters,
            words = mutableStateOf(
                WordResults(
                    totalCount = wordsCount,
                    items = appDataRepository.withLevels(words),
                    source = WordSource.Text(input)
                )
            ),
            query = input
        )
    }

    /**
     * Latin letters: an English meaning ("eat") or romaji ("taberu"), or both. Exact matches of
     * either come first, then the rest of the JLPT meanings, then the rest of the readings.
     * The whole dictionary's meanings follow, searched now only if that found little.
     */
    private suspend fun processLatin(input: String): SearchScreenContract.ScreenState {
        val text = input.trim().lowercase()
        val searchMeanings = text.length >= 2

        val english = if (searchMeanings) appDataRepository.searchJlptWordsByMeaning(text) else emptyList()
        val hiragana = Romaji.toHiragana(text)
        val readings = hiragana
            ?.let {
                appDataRepository.searchWordsByKana(
                    hiragana = it,
                    katakana = Romaji.toKatakana(it),
                    limit = SearchScreenContract.KanaSearchLimit
                )
            }
            ?: emptyList()

        var refs = (english.filter { it.rank == 0 } + readings.filter { it.rank == 0 } +
                english.filter { it.rank != 0 } + readings.filter { it.rank != 0 })
            .distinctBy { it.id }

        var widePending = searchMeanings
        // The whole dictionary is slow to search: only for 3 letters or more, and only when
        // the JLPT words found little.
        if (searchMeanings && text.length >= 3 && refs.size < SearchScreenContract.WideSearchThreshold) {
            refs = appDataRepository.withWideSearch(refs, text)
            widePending = false
        }

        val meaning = text.takeIf { searchMeanings }
        val firstPage = refs.take(SearchScreenContract.InitialWordsCount)

        return SearchScreenContract.ScreenState(
            isLoading = false,
            characters = emptyList(),
            words = mutableStateOf(
                WordResults(
                    totalCount = refs.size,
                    items = appDataRepository.loadDictionaryWords(firstPage, meaning),
                    source = WordSource.Listed(refs, meaning, widePending),
                    consumed = firstPage.size
                )
            ),
            query = input,
            meaning = meaning
        )
    }

    override suspend fun processLevel(deck: String): SearchScreenContract.ScreenState {
        val refs = appDataRepository.getJlptDeckWords(deck)
        val firstPage = refs.take(SearchScreenContract.InitialWordsCount)
        return SearchScreenContract.ScreenState(
            isLoading = false,
            characters = emptyList(),
            words = mutableStateOf(
                WordResults(
                    totalCount = refs.size,
                    items = appDataRepository.loadDictionaryWords(firstPage, null),
                    source = WordSource.Listed(refs, null, wideSearchPending = false),
                    consumed = firstPage.size
                )
            ),
            query = "",
            level = deck.uppercase()
        )
    }

    private fun emptyState(input: String) = SearchScreenContract.ScreenState(
        isLoading = false,
        characters = emptyList(),
        words = mutableStateOf(WordResults.Empty),
        query = input
    )

}
