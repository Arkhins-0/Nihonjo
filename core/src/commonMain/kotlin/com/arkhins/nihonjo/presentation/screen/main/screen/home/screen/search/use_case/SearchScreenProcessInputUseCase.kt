package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.use_case

import androidx.compose.runtime.mutableStateOf
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.japanese.isKana
import com.arkhins.nihonjo.presentation.common.PaginatableJapaneseWordList
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract

class SearchScreenProcessInputUseCase(
    private val appDataRepository: AppDataRepository
) : SearchScreenContract.ProcessInputUseCase {

    override suspend fun process(
        input: String
    ): SearchScreenContract.ScreenState {

        val knownCharacters = input.mapNotNull {
            val charString = it.toString()
            val areStrokesAvailable = appDataRepository.getStrokes(charString).isNotEmpty()

            val isKnown = areStrokesAvailable && when {
                it.isKana() -> true
                else -> appDataRepository.getReadings(charString).isNotEmpty()
            }

            if (isKnown) charString else null
        }


        val (wordsCount, words) = input.takeIf { it.isNotEmpty() }
            ?.let {
                val wordsCount = appDataRepository.getWordsWithTextCount(input)
                val words = appDataRepository.getWordsWithText(
                    text = it,
                    limit = SearchScreenContract.InitialWordsCount
                )
                wordsCount to words
            }
            ?: (0 to emptyList())

        return SearchScreenContract.ScreenState(
            isLoading = false,
            characters = knownCharacters,
            words = mutableStateOf(PaginatableJapaneseWordList(wordsCount, words)),
            query = input
        )
    }

}