package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Path
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.arkhins.nihonjo.core.PathApproximation
import com.arkhins.nihonjo.core.PointF
import com.arkhins.nihonjo.core.analytics.AnalyticsManager
import com.arkhins.nihonjo.core.approximateEvenly
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.DictionaryHome
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.DrawSearchState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract.WordResults
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.data.RadicalSearchState

class SearchViewModel(
    private val viewModelScope: CoroutineScope,
    private val processInputUseCase: SearchScreenContract.ProcessInputUseCase,
    private val loadMoreWordsUseCase: SearchScreenContract.LoadMoreWordsUseCase,
    private val loadRadicalsUseCase: SearchScreenContract.LoadRadicalsUseCase,
    private val searchByRadicalsUseCase: SearchScreenContract.SearchByRadicalsUseCase,
    private val updateEnabledRadicalsUseCase: SearchScreenContract.UpdateEnabledRadicalsUseCase,
    private val dictionaryHomeUseCase: SearchScreenContract.DictionaryHomeUseCase,
    private val drawSearchUseCase: SearchScreenContract.DrawSearchUseCase,
    private val analyticsManager: AnalyticsManager
) : SearchScreenContract.ViewModel {

    /** A typed search, or a JLPT level's list. */
    private sealed interface SearchRequest {
        data class Text(val input: String) : SearchRequest
        data class Level(val deck: String) : SearchRequest
    }

    private val searchQueriesChannel = Channel<SearchRequest>(Channel.BUFFERED)
    private val loadMoreWordsChannel = Channel<Int>(Channel.RENDEZVOUS, BufferOverflow.DROP_LATEST)

    private val radicalsDataInitialLoadChannel = Channel<Unit>(Channel.BUFFERED)
    private val radicalsLoadedCompletable = CompletableDeferred<Unit>()
    private val radicalsSearchQueriesChannel = Channel<Set<String>>(Channel.BUFFERED)
    private val drawSearchChannel = Channel<List<List<PointF>>>(Channel.CONFLATED)

    override val state = mutableStateOf(
        ScreenState(
            isLoading = false,
            characters = emptyList(),
            words = mutableStateOf(WordResults.Empty),
            query = ""
        )
    )

    override val radicalsState = mutableStateOf(
        RadicalSearchState(
            radicalsListItems = emptyList(),
            characterListItems = emptyList(),
            isLoading = true
        )
    )

    override val home = mutableStateOf(DictionaryHome())

    override val drawState = mutableStateOf(DrawSearchState())

    init {
        handleSearchQueries()
        handleRadicalsLoading(radicalsLoadedCompletable)
        handleRadicalSearchQueries(radicalsLoadedCompletable)
        handleLoadMoreWordsRequests()
        handleDrawSearches()
        loadHome()
    }

    override fun search(input: String) {
        Logger.d("sending input $input")
        searchQueriesChannel.trySend(SearchRequest.Text(input))
    }

    override fun showLevel(deck: String) {
        searchQueriesChannel.trySend(SearchRequest.Level(deck))
    }

    override fun loadMoreWords() {
        Logger.d(">>")
        val currentState = state.value.words.value
        loadMoreWordsChannel.trySend(currentState.items.size)
    }

    override fun rememberSearch(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            val recent = withContext(Dispatchers.IO) { dictionaryHomeUseCase.rememberSearch(query) }
            home.value = home.value.copy(recentSearches = recent)
        }
    }

    override fun clearRecentSearches() {
        home.value = home.value.copy(recentSearches = emptyList())
        viewModelScope.launch {
            withContext(Dispatchers.IO) { dictionaryHomeUseCase.clearRecentSearches() }
        }
    }

    override fun loadRadicalsData() {
        radicalsDataInitialLoadChannel.trySend(Unit)
    }

    override fun radicalsSearch(radicals: Set<String>) {
        radicalsSearchQueriesChannel.trySend(radicals)
    }

    override fun drawSearch(strokes: List<Path>) {
        // Read the points here: the drawn paths belong to the pad.
        val points = strokes.map { it.toPoints() }
        if (points.isEmpty()) drawState.value = DrawSearchState()
        drawSearchChannel.trySend(points)
    }

    private fun Path.toPoints(): List<PointF> {
        val approximation = approximateEvenly(DrawnStrokePoints) as? PathApproximation.Success
        // A tap with no length is a dot where it was.
        return approximation?.points ?: listOf(getBounds().center.let { PointF(it.x, it.y) })
    }

    private fun handleDrawSearches() = viewModelScope.launch {
        drawSearchChannel.consumeAsFlow()
            .collectLatest { strokes ->
                if (strokes.isEmpty()) {
                    drawState.value = DrawSearchState()
                    return@collectLatest
                }
                drawState.value = drawState.value.copy(isLoading = true)
                runCatching { withContext(Dispatchers.IO) { drawSearchUseCase.search(strokes) } }
                    .onSuccess { drawState.value = DrawSearchState(candidates = it) }
                    .onFailure {
                        if (it is kotlinx.coroutines.CancellationException) throw it
                        Logger.e(it.message ?: it.stackTraceToString())
                        drawState.value = drawState.value.copy(isLoading = false)
                    }
            }
    }

    private fun loadHome() = viewModelScope.launch {
        runCatching { withContext(Dispatchers.IO) { dictionaryHomeUseCase.load() } }
            .onSuccess { home.value = it }
            .onFailure { Logger.e(it.message ?: it.stackTraceToString()) }
    }

    private fun handleSearchQueries() = viewModelScope.launch {
        searchQueriesChannel.consumeAsFlow()
            .distinctUntilChanged()
            .onEach {
                Logger.d("loading for $it")
                state.value = state.value.copy(isLoading = true)
            }
            .collectLatest { request ->
                kotlin.runCatching {
                    // Wait for typing to pause, so each letter doesn't start a search of its own.
                    if (request is SearchRequest.Text && request.input.isNotBlank()) delay(TypingPauseMillis)
                    /***
                     * Async is not interrupted here, it executes completelly but result is ignored,
                     * runInterruptible doesn't work as well, TODO interrupt
                     * More details: https://github.com/Kotlin/kotlinx.coroutines/issues/3109
                     */
                    Logger.d("start searching for $request")
                    async(coroutineContext + Dispatchers.IO) {
                        Logger.d("processing $request in background")
                        val result = when (request) {
                            is SearchRequest.Text -> processInputUseCase.process(request.input)
                            is SearchRequest.Level -> processInputUseCase.processLevel(request.deck)
                        }
                        Logger.d("finished searching for $request")
                        result
                    }.also {
                        Logger.d("applying new state for $request")
                        state.value = it.await()
                    }
                }.onFailure {
                    Logger.d("search for $request was interrupted, reason[$it]")
                    // A search that broke (not one replaced by a newer one) stops the spinner.
                    if (it !is kotlinx.coroutines.CancellationException) {
                        state.value = state.value.copy(isLoading = false)
                    }
                }
            }
    }

    private fun handleRadicalsLoading(radicalsLoadedCompletable: CompletableDeferred<Unit>) {
        radicalsDataInitialLoadChannel.consumeAsFlow()
            .take(1)
            .onEach {
                val updatedState = withContext(Dispatchers.IO) {
                    RadicalSearchState(
                        radicalsListItems = loadRadicalsUseCase.load(),
                        characterListItems = emptyList(),
                        isLoading = false
                    )
                }
                radicalsState.value = updatedState
                radicalsLoadedCompletable.complete(Unit)
            }
            .launchIn(viewModelScope)
    }

    private fun handleRadicalSearchQueries(
        radicalsLoadedCompletable: CompletableDeferred<Unit>
    ) = viewModelScope.launch {
        radicalsSearchQueriesChannel.consumeAsFlow()
            .distinctUntilChanged()
            .onStart { radicalsLoadedCompletable.await() }
            .onEach { radicalsState.value = radicalsState.value.copy(isLoading = true) }
            .collectLatest { radicals ->
                val currentState = radicalsState.value

                val updatedState = async(Dispatchers.IO) {
                    val searchResult = searchByRadicalsUseCase.search(radicals)
                    val updatedRadicals = updateEnabledRadicalsUseCase.update(
                        allRadicals = currentState.radicalsListItems,
                        selectedRadicals = radicals
                    )
                    RadicalSearchState(
                        radicalsListItems = updatedRadicals,
                        characterListItems = searchResult.listData,
                        isLoading = false
                    )
                }

                radicalsState.value = updatedState.await()
            }
    }

    private fun handleLoadMoreWordsRequests() = viewModelScope.launch {
        loadMoreWordsChannel.consumeAsFlow()
            .collect {
                runCatching { loadMoreWordsUseCase.loadMore(state.value) }
                    .onFailure { Logger.e(it.message ?: it.stackTraceToString()) }
            }
    }

    private companion object {
        const val TypingPauseMillis = 400L
        const val DrawnStrokePoints = 32
    }

}
