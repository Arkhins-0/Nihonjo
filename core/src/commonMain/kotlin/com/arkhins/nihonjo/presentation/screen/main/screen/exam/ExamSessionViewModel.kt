package com.arkhins.nihonjo.presentation.screen.main.screen.exam

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import com.arkhins.nihonjo.core.exam.Exam
import com.arkhins.nihonjo.core.exam.ExamAttempt
import com.arkhins.nihonjo.core.exam.ExamBuilder
import com.arkhins.nihonjo.core.exam.ExamConfig
import com.arkhins.nihonjo.core.exam.ExamHistoryManager
import com.arkhins.nihonjo.core.exam.ExamMistakes
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.core.exam.ExamSource
import com.arkhins.nihonjo.core.exam.MistakesSent
import com.arkhins.nihonjo.core.exam.PassMark
import com.arkhins.nihonjo.core.exam.SectionScore
import kotlin.time.TimeSource

interface ExamSessionScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>
        fun start(config: ExamConfig)
        fun answer(questionId: String, response: List<Int>?)
        fun toggleFlag(questionId: String)
        fun goTo(index: Int)
        fun finish()
        fun sendMistakes()
    }

    sealed interface ScreenState {

        data object Loading : ScreenState

        /** The pool had nothing to ask, e.g. "What I've studied" before studying anything. */
        data object Empty : ScreenState

        data class Taking(
            val exam: Exam,
            val current: Int,
            val answers: Map<String, List<Int>>,
            val flagged: Set<String>,
            val secondsLeft: Int?
        ) : ScreenState {
            val answeredCount: Int get() = exam.questions.count { answers[it.id]?.isNotEmpty() == true }
        }

        data class Finished(
            val exam: Exam,
            val answers: Map<String, List<Int>>,
            val sections: List<SectionScore>,
            val correct: Int,
            val total: Int,
            val passed: Boolean,
            val seconds: Long,
            val timedOut: Boolean,
            val mistakes: MistakesState
        ) : ScreenState {
            val percent: Int get() = if (total == 0) 0 else correct * 100 / total
            val wrongSources: List<ExamSource>
                get() = exam.questions.filter { !it.isCorrect(answers[it.id]) }.map { it.source }
                    .filter { it != ExamSource.None }.distinct()
        }
    }

    sealed interface MistakesState {
        data object Idle : MistakesState
        data object Sending : MistakesState
        data class Sent(val result: MistakesSent) : MistakesState
    }

}

class ExamSessionViewModel(
    private val viewModelScope: CoroutineScope,
    private val builder: ExamBuilder,
    private val history: ExamHistoryManager,
    private val mistakes: ExamMistakes
) : ExamSessionScreenContract.ViewModel {

    private val _state = MutableStateFlow<ExamSessionScreenContract.ScreenState>(ExamSessionScreenContract.ScreenState.Loading)
    override val state: StateFlow<ExamSessionScreenContract.ScreenState> = _state

    private var startMark: TimeSource.Monotonic.ValueTimeMark? = null
    private var timer: Job? = null

    override fun start(config: ExamConfig) {
        // Returning to the screen keeps the test going instead of building a new one.
        if (_state.value != ExamSessionScreenContract.ScreenState.Loading) return
        viewModelScope.launch {
            val exam = builder.build(config)
            if (exam.questions.isEmpty()) {
                _state.value = ExamSessionScreenContract.ScreenState.Empty
                return@launch
            }
            startMark = TimeSource.Monotonic.markNow()
            _state.value = ExamSessionScreenContract.ScreenState.Taking(
                exam = exam,
                current = 0,
                answers = emptyMap(),
                flagged = emptySet(),
                secondsLeft = config.minutes?.let { it * 60 }
            )
            config.minutes?.let { startTimer(it * 60) }
        }
    }

    private fun startTimer(totalSeconds: Int) {
        timer?.cancel()
        timer = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                val elapsed = startMark?.elapsedNow()?.inWholeSeconds?.toInt() ?: 0
                val left = (totalSeconds - elapsed).coerceAtLeast(0)
                var taking = false
                _state.update {
                    if (it is ExamSessionScreenContract.ScreenState.Taking) {
                        taking = true
                        it.copy(secondsLeft = left)
                    } else it
                }
                if (!taking) break
                if (left == 0) {
                    finishInternal(timedOut = true)
                    break
                }
            }
        }
    }

    private fun updateTaking(block: (ExamSessionScreenContract.ScreenState.Taking) -> ExamSessionScreenContract.ScreenState.Taking) {
        _state.update { if (it is ExamSessionScreenContract.ScreenState.Taking) block(it) else it }
    }

    override fun answer(questionId: String, response: List<Int>?) = updateTaking {
        it.copy(answers = if (response.isNullOrEmpty()) it.answers - questionId else it.answers + (questionId to response))
    }

    override fun toggleFlag(questionId: String) = updateTaking {
        it.copy(flagged = if (questionId in it.flagged) it.flagged - questionId else it.flagged + questionId)
    }

    override fun goTo(index: Int) = updateTaking {
        it.copy(current = index.coerceIn(0, it.exam.questions.lastIndex))
    }

    override fun finish() = finishInternal(timedOut = false)

    private fun finishInternal(timedOut: Boolean) {
        val taking = _state.value as? ExamSessionScreenContract.ScreenState.Taking ?: return
        timer?.cancel()
        val exam = taking.exam
        val sections = ExamSection.entries.mapNotNull { section ->
            val questions = exam.questions.filter { it.section == section }
            if (questions.isEmpty()) null
            else SectionScore(section, questions.count { it.isCorrect(taking.answers[it.id]) }, questions.size)
        }
        val correct = sections.sumOf { it.correct }
        val total = sections.sumOf { it.total }
        val passed = PassMark.passed(exam.config.level, exam.config.mock, sections)
        val seconds = startMark?.elapsedNow()?.inWholeSeconds ?: 0

        _state.value = ExamSessionScreenContract.ScreenState.Finished(
            exam = exam,
            answers = taking.answers,
            sections = sections,
            correct = correct,
            total = total,
            passed = passed,
            seconds = seconds,
            timedOut = timedOut,
            mistakes = ExamSessionScreenContract.MistakesState.Idle
        )

        viewModelScope.launch {
            history.save(
                ExamAttempt(
                    finishedAt = Clock.System.now().toEpochMilliseconds(),
                    title = exam.config.title,
                    levelNumber = exam.config.levelNumber,
                    mock = exam.config.mock,
                    correct = correct,
                    total = total,
                    passed = passed,
                    sections = sections,
                    seconds = seconds
                )
            )
        }
    }

    override fun sendMistakes() {
        val finished = _state.value as? ExamSessionScreenContract.ScreenState.Finished ?: return
        if (finished.mistakes != ExamSessionScreenContract.MistakesState.Idle) return
        _state.value = finished.copy(mistakes = ExamSessionScreenContract.MistakesState.Sending)
        viewModelScope.launch {
            val result = mistakes.sendToReview(finished.wrongSources)
            _state.update {
                if (it is ExamSessionScreenContract.ScreenState.Finished) {
                    it.copy(mistakes = ExamSessionScreenContract.MistakesState.Sent(result))
                } else it
            }
        }
    }

}
