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
import com.arkhins.nihonjo.core.exam.ExamPool
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.core.exam.ExamSource
import com.arkhins.nihonjo.core.exam.InProgressExam
import com.arkhins.nihonjo.core.exam.MistakesSent
import com.arkhins.nihonjo.core.exam.PassMark
import com.arkhins.nihonjo.core.exam.SavedAnswers
import com.arkhins.nihonjo.core.exam.SectionScore

interface ExamSessionScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>
        fun start(config: ExamConfig)
        fun answer(questionId: String, response: List<Int>?)
        fun toggleFlag(questionId: String)
        fun goTo(index: Int)
        fun dismissNotice()

        /** Another test was unfinished: throw it away and start this one. */
        fun discardAndStart()
        fun finish()

        /** Leaving without finishing: the saved test is thrown away. */
        fun abandon()

        /** Leaving to finish later: the answers are written, then [onSaved] runs. */
        fun saveAndLeave(onSaved: () -> Unit)

        /** Time ran out: mark the test and save it to the history. */
        fun seeTimedOutResult()
        fun sendMistakes()
    }

    sealed interface ScreenState {

        data object Loading : ScreenState

        /** The pool had nothing to ask, e.g. "What I've studied" before studying anything. */
        data object Empty : ScreenState

        /** A different test is still unfinished; starting this one would throw it away, so ask first. */
        data class OtherTestUnfinished(
            val savedTitle: String,
            val answered: Int,
            val total: Int
        ) : ScreenState

        data class Taking(
            val exam: Exam,
            val current: Int,
            val answers: Map<String, List<Int>>,
            val flagged: Set<String>,
            val secondsLeft: Int?,
            val startedAt: Long,
            /** Shown once before the first question when the test came out smaller than asked. */
            val notice: String?,
            val resumed: Boolean
        ) : ScreenState {
            val answeredCount: Int get() = exam.questions.count { answers[it.id]?.isNotEmpty() == true }
        }

        /**
         * The time ran out. Nothing is saved to the history until the learner chooses to see the
         * result, so a test left open and forgotten doesn't turn into a fail on its own.
         */
        data class TimeUp(
            val title: String,
            val answered: Int,
            val total: Int,
            val whileAway: Boolean
        ) : ScreenState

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

    private var timer: Job? = null
    private var saving: Job? = null

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()

    private var config: ExamConfig? = null

    override fun start(config: ExamConfig) {
        // Returning to the screen keeps the test going instead of building a new one.
        if (_state.value != ExamSessionScreenContract.ScreenState.Loading) return
        this.config = config
        viewModelScope.launch {
            // A test left by Android closing the app (or by leaving the screen) carries on where it was.
            val saved = history.inProgress()
            when {
                saved == null -> build(config)
                saved.exam.config == config -> resume(saved)
                else -> _state.value = ExamSessionScreenContract.ScreenState.OtherTestUnfinished(
                    savedTitle = saved.exam.config.title,
                    answered = saved.answeredCount,
                    total = saved.exam.questions.size
                )
            }
        }
    }

    override fun discardAndStart() {
        val config = config ?: return
        if (_state.value !is ExamSessionScreenContract.ScreenState.OtherTestUnfinished) return
        _state.value = ExamSessionScreenContract.ScreenState.Loading
        viewModelScope.launch {
            history.clearInProgress()
            build(config)
        }
    }

    private suspend fun build(config: ExamConfig) {
        run {
            val exam = builder.build(config)
            if (exam.questions.isEmpty()) {
                _state.value = ExamSessionScreenContract.ScreenState.Empty
                return
            }
            val startedAt = now()
            _state.value = ExamSessionScreenContract.ScreenState.Taking(
                exam = exam,
                current = 0,
                answers = emptyMap(),
                flagged = emptySet(),
                secondsLeft = config.minutes?.let { it * 60 },
                startedAt = startedAt,
                notice = shortfallNotice(exam),
                resumed = false
            )
            // The questions are written once; each tap after that only writes the small answers record.
            history.startInProgress(exam, startedAt)
            config.minutes?.let { startTimer(it * 60, startedAt) }
        }
    }

    private fun resume(saved: InProgressExam) {
        val total = saved.exam.config.minutes?.let { it * 60 }
        val left = total?.let { (it - ((now() - saved.startedAt) / 1000).toInt()).coerceAtLeast(0) }
        val taking = ExamSessionScreenContract.ScreenState.Taking(
            exam = saved.exam,
            current = saved.current.coerceIn(0, saved.exam.questions.lastIndex),
            answers = saved.answers,
            flagged = saved.flagged,
            secondsLeft = left,
            startedAt = saved.startedAt,
            notice = null,
            resumed = true
        )
        when {
            total == null -> _state.value = taking
            left == 0 -> timeUp(taking, whileAway = true)
            else -> {
                _state.value = taking
                startTimer(total, saved.startedAt)
            }
        }
    }

    /** The test whose time ran out, kept until the learner sees the result or throws it away. */
    private var timedOut: ExamSessionScreenContract.ScreenState.Taking? = null

    private fun timeUp(taking: ExamSessionScreenContract.ScreenState.Taking, whileAway: Boolean) {
        timer?.cancel()
        timedOut = taking.copy(secondsLeft = 0)
        _state.value = ExamSessionScreenContract.ScreenState.TimeUp(
            title = taking.exam.config.title,
            answered = taking.answeredCount,
            total = taking.exam.questions.size,
            whileAway = whileAway
        )
    }

    override fun seeTimedOutResult() {
        val taking = timedOut ?: return
        timedOut = null
        _state.value = taking
        finishInternal(timedOut = true)
    }

    override fun saveAndLeave(onSaved: () -> Unit) {
        val taking = _state.value as? ExamSessionScreenContract.ScreenState.Taking ?: return onSaved()
        timer?.cancel()
        saving?.cancel()
        viewModelScope.launch {
            history.saveAnswers(
                SavedAnswers(
                    startedAt = taking.startedAt,
                    answers = taking.answers,
                    flagged = taking.flagged,
                    current = taking.current
                )
            )
            onSaved()
        }
    }

    /** Says plainly when a custom test has fewer questions than asked, and which parts are missing and why. */
    private fun shortfallNotice(exam: Exam): String? {
        val config = exam.config
        if (config.mock) return null
        val present = exam.questions.map { it.section }.toSet()
        val missing = config.sections.filter { it !in present }
        val short = exam.questions.size < config.questionCount
        if (!short && missing.isEmpty()) return null
        return buildString {
            if (short) append("You asked for ${config.questionCount} questions; there are ${exam.questions.size} to ask from this pool. ")
            missing.forEach { section ->
                append(
                    when {
                        config.pool == ExamPool.Studied && section == ExamSection.Reading ->
                            "Reading is left out: you haven't read any ${config.level.label} passages yet. "

                        config.pool == ExamPool.Studied ->
                            "${section.label} is left out: nothing from ${config.level.label} studied yet. "

                        else -> "${section.label} is left out: nothing to ask for ${config.level.label}. "
                    }
                )
            }
            if (config.pool == ExamPool.Studied) append("Choose \"JLPT syllabus\" to test the whole level.")
        }.trim()
    }

    private fun startTimer(totalSeconds: Int, startedAt: Long) {
        timer?.cancel()
        timer = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                val left = (totalSeconds - ((now() - startedAt) / 1000).toInt()).coerceAtLeast(0)
                var taking: ExamSessionScreenContract.ScreenState.Taking? = null
                _state.update {
                    if (it is ExamSessionScreenContract.ScreenState.Taking) {
                        it.copy(secondsLeft = left).also { updated -> taking = updated }
                    } else it
                }
                val current = taking ?: break
                if (left == 0) {
                    // The app may be in the background; ask before saving anything to the history.
                    timeUp(current, whileAway = false)
                    break
                }
            }
        }
    }

    /** Saves the answers after every change (not the questions), keeping only the latest save in flight. */
    private fun save() {
        val taking = _state.value as? ExamSessionScreenContract.ScreenState.Taking ?: return
        saving?.cancel()
        saving = viewModelScope.launch {
            history.saveAnswers(
                SavedAnswers(
                    startedAt = taking.startedAt,
                    answers = taking.answers,
                    flagged = taking.flagged,
                    current = taking.current
                )
            )
        }
    }

    private fun updateTaking(block: (ExamSessionScreenContract.ScreenState.Taking) -> ExamSessionScreenContract.ScreenState.Taking) {
        var changed = false
        _state.update {
            if (it is ExamSessionScreenContract.ScreenState.Taking) {
                changed = true
                block(it)
            } else it
        }
        if (changed) save()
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

    override fun dismissNotice() {
        _state.update { if (it is ExamSessionScreenContract.ScreenState.Taking) it.copy(notice = null) else it }
    }

    override fun finish() = finishInternal(timedOut = false)

    override fun abandon() {
        timer?.cancel()
        saving?.cancel()
        viewModelScope.launch { history.clearInProgress() }
    }

    private fun finishInternal(timedOut: Boolean) {
        val taking = _state.value as? ExamSessionScreenContract.ScreenState.Taking ?: return
        timer?.cancel()
        saving?.cancel()
        val exam = taking.exam
        val sections = ExamSection.entries.mapNotNull { section ->
            val questions = exam.questions.filter { it.section == section }
            if (questions.isEmpty()) null
            else SectionScore(section, questions.count { it.isCorrect(taking.answers[it.id]) }, questions.size)
        }
        val correct = sections.sumOf { it.correct }
        val total = sections.sumOf { it.total }
        val passed = PassMark.passed(exam.config.level, exam.config.mock, sections)
        // A timed test that ran out while the app was away counts its full time, not the time away.
        val elapsed = (now() - taking.startedAt) / 1000
        val seconds = exam.config.minutes?.let { minOf(elapsed, it * 60L) } ?: elapsed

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
            history.clearInProgress()
            history.save(
                ExamAttempt(
                    finishedAt = now(),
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
