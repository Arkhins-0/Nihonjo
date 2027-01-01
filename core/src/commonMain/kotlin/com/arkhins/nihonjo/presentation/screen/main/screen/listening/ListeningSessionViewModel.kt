package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.markStudiedToday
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
import com.arkhins.nihonjo.core.listening.ListeningDrill
import com.arkhins.nihonjo.core.listening.ListeningResponse
import com.arkhins.nihonjo.core.listening.ListeningSeen
import com.arkhins.nihonjo.core.listening.ListeningSkill
import com.arkhins.nihonjo.core.listening.ListeningType
import com.arkhins.nihonjo.core.listening.respond
import com.arkhins.nihonjo.core.listening.toSpeakText
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeakText
import com.arkhins.nihonjo.core.speech.SpeechRate
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract

interface ListeningSessionScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>

        /** What is being said right now, so the play button can show that it is playing. */
        val speaking: StateFlow<SpeakText?>

        /** The line of the conversation being said, to light up its bubble; null when unknown. */
        val speakingLine: StateFlow<Int?>

        fun start(config: ListeningConfig)

        /** Plays the current question again, at the usual speed or slowly. */
        fun play(slow: Boolean = false)
        fun stopPlaying()
        fun answer(choice: Int)
        fun answerTyped(text: String)
        fun next()

        /** The same drill again with new questions. */
        fun again()

        /** A new session on one skill, from the results. */
        fun train(skill: ListeningSkill)
        fun sendMistakes()

        /** Opens the worked example of the current question's type. */
        fun showExample()
        fun playExample(slow: Boolean = false)

        /** Goes on to the question the example stood in front of. */
        fun closeExample()
    }

    /**
     * One question worked through: how its type goes, what is said and why the answer is right.
     * [first] when it is shown because the type is new, so the question behind it hasn't played yet.
     */
    data class WorkedExample(
        val type: ListeningType,
        val questions: List<ExamQuestion>,
        val first: Boolean
    )

    sealed interface ScreenState {

        data object Loading : ScreenState

        /** Nothing to ask, e.g. "What I've studied" before studying anything. */
        data object Empty : ScreenState

        /** One question at a time: listen, answer, then see what was said. */
        data class Asking(
            val config: ListeningConfig,
            val questions: List<ExamQuestion>,
            val current: Int,
            val responses: Map<String, ListeningResponse>,
            /** The question types that have a worked example to open. */
            val exampleTypes: Set<ListeningType> = emptySet(),
            /** Shown in place of the question until it is closed. */
            val example: WorkedExample? = null
        ) : ScreenState {
            val question: ExamQuestion get() = questions[current]
            val hasExample: Boolean get() = ListeningType.of(question.kind)?.let { it in exampleTypes } == true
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
            /** The kanji and words answered wrong: grammar is never reviewed, so it isn't sent back. */
            val wrongSources: List<ExamSource>
                get() = questions.filter { responses[it.id]?.correct != true }.map { it.source }
                    .filter { it is ExamSource.Kanji || it is ExamSource.Word }.distinct()

            /** Right answers out of those asked for each skill the session touched, the weakest first. */
            val bySkill: List<SkillScore>
                get() = questions.groupBy { ListeningSkill.of(it.skill) }
                    .mapNotNull { (skill, asked) ->
                        skill?.let { SkillScore(it, asked.count { question -> responses[question.id]?.correct == true }, asked.size) }
                    }
                    .sortedBy { it.correct * 100 / it.total }
        }

        data class SkillScore(val skill: ListeningSkill, val correct: Int, val total: Int)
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
    private val mistakes: ExamMistakes,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val courseManager: CourseManager
) : ListeningSessionScreenContract.ViewModel {

    private val _state = MutableStateFlow<ListeningSessionScreenContract.ScreenState>(ListeningSessionScreenContract.ScreenState.Loading)
    override val state: StateFlow<ListeningSessionScreenContract.ScreenState> = _state

    override val speaking: StateFlow<SpeakText?> get() = speech.speaking
    override val speakingLine: StateFlow<Int?> get() = speech.speakingLine

    private var config: ListeningConfig? = null
    private var examples: Map<ListeningType, List<ExamQuestion>> = emptyMap()
    private var seen: Set<String> = emptySet()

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

    override fun train(skill: ListeningSkill) {
        val config = config ?: return
        this.config = config.copy(drill = ListeningDrill.JlptMix, skill = skill.key, itemId = null, dayDialogue = false)
        again()
    }

    private fun build(config: ListeningConfig) {
        viewModelScope.launch {
            val questions = builder.build(config)
            if (questions.isEmpty()) {
                _state.value = ListeningSessionScreenContract.ScreenState.Empty
                return@launch
            }
            examples = builder.examples(config.level)
            seen = appPreferences.listeningSeen.get().types
            _state.value = ListeningSessionScreenContract.ScreenState.Asking(
                config = config,
                questions = questions,
                current = 0,
                responses = emptyMap(),
                exampleTypes = examples.keys
            )
            open()
        }
    }

    /**
     * Plays the question now on screen. The first time its type comes up, the type's worked
     * example is shown before it, as each part of the real paper starts with one.
     */
    private fun open() {
        val asking = asking() ?: return
        val type = ListeningType.of(asking.question.kind)
        val example = type?.takeIf { it.key !in seen }?.let { examples[it] }
        if (type == null || example == null) {
            play()
            return
        }
        seen = seen + type.key
        viewModelScope.launch { appPreferences.listeningSeen.set(ListeningSeen(seen)) }
        _state.value = asking.copy(example = ListeningSessionScreenContract.WorkedExample(type, example, first = true))
    }

    override fun showExample() {
        val asking = asking() ?: return
        val type = ListeningType.of(asking.question.kind) ?: return
        val example = examples[type] ?: return
        speech.stop()
        _state.value = asking.copy(example = ListeningSessionScreenContract.WorkedExample(type, example, first = false))
    }

    override fun playExample(slow: Boolean) {
        val asking = asking() ?: return
        val audio = asking.example?.questions?.firstOrNull()?.audio ?: return
        speech.speak(audio.toSpeakText(asking.config.level), if (slow) SpeechRate.Slow else null)
    }

    override fun closeExample() {
        val asking = asking() ?: return
        val example = asking.example ?: return
        speech.stop()
        _state.value = asking.copy(example = null)
        // The question waited behind its type's first example; one opened from a question was already heard.
        if (example.first) play()
    }

    private fun asking() = _state.value as? ListeningSessionScreenContract.ScreenState.Asking

    override fun play(slow: Boolean) {
        val asking = asking() ?: return
        val audio = asking.question.audio ?: return
        // The device's voice reads at the level's test speed.
        speech.speak(audio.toSpeakText(asking.config.level), if (slow) SpeechRate.Slow else null)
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
            // A finished session (the day's dialogue too) counts as a day studied.
            viewModelScope.launch {
                appPreferences.markStudiedToday()
                // Every question was asked, so the items they came from show as done on the level's list.
                courseManager.markListeningDone(asking.questions.mapNotNull { it.itemId }.distinct())
                // The day's dialogue (opened from the course by its id) is done once it is answered through.
                if (asking.config.dayDialogue) courseManager.markDialogueDone()
            }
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
        if (asking.questions[next].audio != asking.question.audio) open()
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
