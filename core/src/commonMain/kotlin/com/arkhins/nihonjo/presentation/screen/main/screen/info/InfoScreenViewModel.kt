package com.arkhins.nihonjo.presentation.screen.main.screen.info

import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import com.arkhins.nihonjo.core.srs.MemoryState
import com.arkhins.nihonjo.core.srs.StudyMemory
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.arkhins.nihonjo.core.analytics.AnalyticsManager
import com.arkhins.nihonjo.core.japanese.isKanji
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenContract.ScreenState

class InfoScreenViewModel(
    private val viewModelScope: CoroutineScope,
    screenData: InfoScreenData,
    private val loadLetterStateUseCase: InfoScreenContract.LoadLetterStateUseCase,
    private val loadVocabStateUseCase: InfoScreenContract.LoadVocabStateUseCase,
    private val analyticsManager: AnalyticsManager,
    private val studyMemory: StudyMemory
) : InfoScreenContract.ViewModel {

    override val state = mutableStateOf<ScreenState>(ScreenState.Loading)

    override val memory = MutableStateFlow<MemoryState?>(null)

    init {
        viewModelScope.launch {
            state.value = withContext(Dispatchers.IO) { screenData.toState() }
            memory.value = loadMemory()
        }
    }

    private suspend fun loadMemory(): MemoryState? = when (val loaded = state.value) {
        is ScreenState.Loaded.Letter -> studyMemory.letter(loaded.data.character)
        is ScreenState.Loaded.Vocab -> studyMemory.word(loaded.data.word.id)
        else -> null
    }

    override fun setKnown(known: Boolean) {
        viewModelScope.launch {
            when (val loaded = state.value) {
                is ScreenState.Loaded.Letter -> studyMemory.setLetterKnown(loaded.data.character, known)
                is ScreenState.Loaded.Vocab -> studyMemory.setWordKnown(loaded.data.word.id, known)
                else -> return@launch
            }
            memory.value = loadMemory()
        }
    }

    private suspend fun InfoScreenData.toState(): ScreenState {
        return when (this) {
            is InfoScreenData.Letter -> {
                if (letter.length == 1) {
                    reportLetter(letter)
                    loadLetterStateUseCase(letter, viewModelScope)
                } else {
                    loadVocabStateUseCase(asVocabData(), viewModelScope)
                }
            }

            is InfoScreenData.Vocab -> {
                loadVocabStateUseCase(this, viewModelScope)
            }
        }
    }

    private fun InfoScreenData.Letter.asVocabData(): InfoScreenData.Vocab {
        val kanjiReading: String?
        val kanaReading: String?

        when {
            letter.any { it.isKanji() } -> {
                kanjiReading = letter
                kanaReading = null
            }

            else -> {
                kanjiReading = null
                kanaReading = letter
            }
        }

        return InfoScreenData.Vocab(
            id = null,
            kanjiReading = kanjiReading,
            kanaReading = kanaReading
        )
    }

    private fun reportLetter(letter: String) {
        analyticsManager.sendEvent("kanji_info_open") { put("character", letter) }
    }

}
