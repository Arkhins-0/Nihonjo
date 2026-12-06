package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search

import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Path
import com.arkhins.nihonjo.core.PointF
import com.arkhins.nihonjo.core.app_data.DictionaryWordRef
import com.arkhins.nihonjo.core.app_data.WordOfTheDay
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.data.RadicalSearchListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.data.RadicalSearchState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.data.SearchByRadicalsResult

interface SearchScreenContract {

    companion object {
        const val InitialWordsCount = 50
        const val LoadMoreWordsCount = 50
        const val LoadMoreWordsFromEndThreshold = 20

        /** Fewer JLPT and reading hits than this, and the whole dictionary is searched at once. */
        const val WideSearchThreshold = 20

        /** How many more words the whole-dictionary meaning search adds. */
        const val WideSearchLimit = 50

        /** How many words a romaji reading can bring. */
        const val KanaSearchLimit = 200

        /** How many searches the dictionary keeps. */
        const val RecentSearchesCount = 8
    }

    interface ViewModel {

        val state: State<ScreenState>
        val radicalsState: State<RadicalSearchState>
        val home: State<DictionaryHome>
        val drawState: State<DrawSearchState>

        fun search(input: String)

        /** Lists one JLPT level's words; [deck] is "n5" to "n1". */
        fun showLevel(deck: String)
        fun loadMoreWords()

        fun rememberSearch(query: String)
        fun clearRecentSearches()

        // Added for performance issues, loaded list makes switching to screen junky
        fun loadRadicalsData()
        fun radicalsSearch(radicals: Set<String>)

        /** Draw to search: the strokes on the pad so far (in the 109-unit kanji box); empty clears it. */
        fun drawSearch(strokes: List<Path>)

    }

    data class ScreenState(
        val isLoading: Boolean,
        val characters: List<String>,
        val words: State<WordResults>,
        val query: String,
        /** "N5" to "N1" while a level's word list is shown. */
        val level: String? = null,
        /** The English text whose matches are marked in the meanings. */
        val meaning: String? = null
    )

    /** A word in the results, with its JLPT level when it is on a list. */
    data class DictionaryWord(
        val word: JapaneseWord,
        val level: String?
    )

    data class WordResults(
        val totalCount: Int,
        val items: List<DictionaryWord>,
        val source: WordSource,
        /** How far into the source the items have been read. */
        val consumed: Int = items.size
    ) {
        val canLoadMore: Boolean = when (source) {
            is WordSource.Text -> consumed < totalCount
            is WordSource.Listed -> consumed < source.refs.size || source.wideSearchPending
            WordSource.None -> false
        }

        companion object {
            val Empty = WordResults(0, emptyList(), WordSource.None)
        }
    }

    /** Where the next page of words comes from. */
    sealed interface WordSource {

        data object None : WordSource

        /** Japanese text, read from the dictionary page by page. */
        data class Text(val text: String) : WordSource

        /**
         * Words found up front (English meanings, romaji readings, a level's list).
         * When [wideSearchPending], scrolling past them searches the whole dictionary for [meaning].
         */
        data class Listed(
            val refs: List<DictionaryWordRef>,
            val meaning: String?,
            val wideSearchPending: Boolean
        ) : WordSource
    }

    /** Draw to search: the kanji that look most like the drawing, best first. */
    data class DrawSearchState(
        val candidates: List<String> = emptyList(),
        val isLoading: Boolean = false
    )

    /** What the dictionary shows before anything is typed. */
    data class DictionaryHome(
        val wordOfTheDay: WordOfTheDay? = null,
        val recentSearches: List<String> = emptyList(),
        /** "N5" to "N1" with how many words each has. */
        val levels: List<Pair<String, Int>> = emptyList(),
        val wordCount: Int = 0
    )

    interface ProcessInputUseCase {
        suspend fun process(input: String): ScreenState
        suspend fun processLevel(deck: String): ScreenState
    }

    interface LoadRadicalsUseCase {
        suspend fun load(): List<RadicalSearchListItem>
    }

    interface SearchByRadicalsUseCase {
        suspend fun search(radicals: Set<String>): SearchByRadicalsResult
    }

    interface LoadMoreWordsUseCase {
        suspend fun loadMore(state: ScreenState)
    }

    interface UpdateEnabledRadicalsUseCase {
        suspend fun update(
            allRadicals: List<RadicalSearchListItem>,
            selectedRadicals: Set<String>
        ): List<RadicalSearchListItem>
    }

    interface DrawSearchUseCase {
        /** The kanji closest to [strokes], each stroke as points in the 109-unit box. */
        suspend fun search(strokes: List<List<PointF>>): List<String>
    }

    interface DictionaryHomeUseCase {
        suspend fun load(): DictionaryHome
        suspend fun recentSearches(): List<String>

        /** Puts [query] first in the recent searches and returns them. */
        suspend fun rememberSearch(query: String): List<String>
        suspend fun clearRecentSearches()
    }

}
