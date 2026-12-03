package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.exam.ExamMistakes
import com.arkhins.nihonjo.core.exam.ExamQuestion
import com.arkhins.nihonjo.core.exam.ExamSource
import com.arkhins.nihonjo.core.exam.MistakesSent
import com.arkhins.nihonjo.core.listening.ListeningBuilder
import com.arkhins.nihonjo.core.listening.ListeningConfig
import com.arkhins.nihonjo.core.listening.ListeningResponse
import com.arkhins.nihonjo.core.listening.respond
import com.arkhins.nihonjo.core.listening.toSpeakText
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeakText
import com.arkhins.nihonjo.core.speech.SpeechRate

interface ListeningSessionScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>

        /** What is being said right now, so the play button can show that it is playing. */
        val speaking: StateFlow<SpeakText?>

        fun start(config: ListeningConfig)

        /** Plays the current question again, at the usual speed or slowly. */
        fun play(slow: Boolean = false)
        fun stopPlaying()
        fun answer(choice: Int)
        fun answerTyped(text: String)
        fun next()

        /** The same drill again with new questions. */
        fun again()
        fun sendMistakes()
    }

    sealed interface ScreenState {

        data object Loading : ScreenState

        /** Nothing to ask, e.g. "What I've studied" before studying anything. */
        data object Empty : ScreenState

        /** One question at a time: listen, answer, then see what was said. */
        data class Asking(
            val config: ListeningConfig,
            val questions: List<ExamQuestion>,
            val current: Int,
            val responses: Map<String, ListeningResponse>
        ) : ScreenState {
            val question: ExamQuestion get() = questions[current]
            val response: ListeningResponse? get() = responses[question.id]
            val isLast: Boolean get() = current == questions.lastIndex
        }

        data class Finished(
            val config: ListeningConfig,
            val questions: List<ExamQuestion>,
            val responses: Map<String, ListeningResponse>,
            val mistakes: MistakesState
        ) : ScreenState {
            val total: Int get() = questions.size
            val correct: Int get() = questions.count { responses[it.id]?.correct == true }
            val wrongSources: List<ExamSource>
                get() = questions.filter { responses[it.id]?.correct != true }.map { it.source }
                    .filter { it != ExamSource.None }.distinct()
        }
    }

    sealed interface MistakesState {
        data object Idle : MistakesState
        data object Sending : MistakesState
        data class Sent(val result: MistakesSent) : MistakesState
    }

}

class ListeningSessionViewModel(
    private val viewModelScope: CoroutineScope,
    private val builder: ListeningBuilder,
    private val speech: JapaneseSpeech,
    private val mistakes: ExamMistakes
) : ListeningSessionScreenContract.ViewModel {

    private val _state = MutableStateFlow<ListeningSessionScreenContract.ScreenState>(ListeningSessionScreenContract.ScreenState.Loading)
    override val state: StateFlow<ListeningSessionScreenContract.ScreenState> = _state

    override val speaking: StateFlow<SpeakText?> get() = speech.speaking

    private var config: ListeningConfig? = null

    override fun start(config: ListeningConfig) {
        // Returning to the screen keeps the session going instead of building a new one.
        if (_state.value != ListeningSessionScreenContract.ScreenState.Loading) return
        this.config = config
        build(config)
    }

    override fun again() {
        val config = config ?: return
        speech.stop()
        _state.value = ListeningSessionScreenContract.ScreenState.Loading
        build(config)
    }

    private fun build(config: ListeningConfig) {
        viewModelScope.launch {
            val questions = builder.build(config)
            if (questions.isEmpty()) {
                _state.value = ListeningSessionScreenContract.ScreenState.Empty
                return@launch
            }
            _state.value = ListeningSessionScreenContract.ScreenState.Asking(
                config = config,
                questions = questions,
                current = 0,
                responses = emptyMap()
            )
            play()
        }
    }

    private fun asking() = _state.value as? ListeningSessionScreenContract.ScreenState.Asking

    override fun play(slow: Boolean) {
        val audio = asking()?.question?.audio ?: return
        speech.speak(audio.toSpeakText(), if (slow) SpeechRate.Slow else null)
    }

    override fun stopPlaying() = speech.stop()

    override fun answer(choice: Int) = respond { it.respond(choice) }

    override fun answerTyped(text: String) = respond { it.respond(text) }

    private fun respond(response: (ExamQuestion) -> ListeningResponse) {
        _state.update { state ->
            // The first answer stands: a second tap doesn't change it.
            if (state is ListeningSessionScreenContract.ScreenState.Asking && state.response == null) {
                state.copy(responses = state.responses + (state.question.id to response(state.question)))
            } else state
        }
    }

    override fun next() {
        val asking = asking() ?: return
        speech.stop()
        if (asking.isLast) {
            _state.value = ListeningSessionScreenContract.ScreenState.Finished(
                config = asking.config,
                questions = asking.questions,
                responses = asking.responses,
                mistakes = ListeningSessionScreenContract.MistakesState.Idle
            )
            return
        }
        val next = asking.current + 1
        _state.value = asking.copy(current = next)
        // The questions of one passage share its recording: it isn't played again for each.
        if (asking.questions[next].audio != asking.question.audio) play()
    }

    override fun sendMistakes() {
        val finished = _state.value as? ListeningSessionScreenContract.ScreenState.Finished ?: return
        if (finished.mistakes != ListeningSessionScreenContract.MistakesState.Idle) return
        _state.value = finished.copy(mistakes = ListeningSessionScreenContract.MistakesState.Sending)
        viewModelScope.launch {
            val result = mistakes.sendToReview(finished.wrongSources)
            _state.update {
                if (it is ListeningSessionScreenContract.ScreenState.Finished) {
                    it.copy(mistakes = ListeningSessionScreenContract.MistakesState.Sent(result))
                } else it
            }
        }
    }

}
