package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.use_case

import androidx.compose.runtime.MutableState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.WordResults
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.WordSource

class SearchScreenLoadMoreWordsUseCase(
    private val appDataRepository: AppDataRepository
) : SearchScreenContract.LoadMoreWordsUseCase {

    override suspend fun loadMore(state: SearchScreenContract.ScreenState) {
        val wordsState = state.words as MutableState
        val currentWords = wordsState.value
        if (!currentWords.canLoadMore) return
        wordsState.value = withContext(Dispatchers.IO) { nextPage(currentWords) }
    }

    private suspend fun nextPage(current: WordResults): WordResults = when (val source = current.source) {
        WordSource.None -> current

        is WordSource.Text -> {
            val newWords = appDataRepository.getWordsWithText(
                text = source.text,
                offset = current.consumed,
                limit = SearchScreenContract.LoadMoreWordsCount
            )
            current.copy(
                items = current.items + appDataRepository.withLevels(newWords),
                consumed = current.consumed + newWords.size
            )
        }

        is WordSource.Listed -> {
            // Past the words found up front: now search the whole dictionary's meanings.
            val listed = if (current.consumed >= source.refs.size && source.wideSearchPending && source.meaning != null) {
                source.copy(
                    refs = appDataRepository.withWideSearch(source.refs, source.meaning),
                    wideSearchPending = false
                )
            } else {
                source
            }
            val page = listed.refs.drop(current.consumed).take(SearchScreenContract.LoadMoreWordsCount)
            current.copy(
                totalCount = listed.refs.size,
                items = current.items + appDataRepository.loadDictionaryWords(page, listed.meaning),
                source = listed,
                consumed = current.consumed + page.size
            )
        }
    }

}
