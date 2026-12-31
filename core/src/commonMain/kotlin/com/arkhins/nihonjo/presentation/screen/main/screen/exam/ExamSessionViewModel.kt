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
import com.arkhins.nihonjo.core.course.ConfusionNotebook
import com.arkhins.nihonjo.core.exam.Exam
import com.arkhins.nihonjo.core.exam.ExamAttempt
import com.arkhins.nihonjo.core.exam.ExamBuilder
import com.arkhins.nihonjo.core.exam.ExamConfig
import com.arkhins.nihonjo.core.exam.ExamDayShape
import com.arkhins.nihonjo.core.exam.ExamHistoryManager
import com.arkhins.nihonjo.core.exam.ExamMistakes
import com.arkhins.nihonjo.core.exam.ExamPool
import com.arkhins.nihonjo.core.exam.ExamQuestion
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.core.exam.ExamSource
import com.arkhins.nihonjo.core.exam.InProgressExam
import com.arkhins.nihonjo.core.exam.MistakesSent
import com.arkhins.nihonjo.core.exam.PassMark
import com.arkhins.nihonjo.core.exam.SavedAnswers
import com.arkhins.nihonjo.core.exam.SectionScore
import com.arkhins.nihonjo.core.listening.toSpeakText
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeakText

interface ExamSessionScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>

        /** What is being said right now, so a listening question can show that it is playing. */
        val speaking: StateFlow<SpeakText?>

        fun start(config: ExamConfig)

        /** Plays the current listening question, if its recording has a play left. */
        fun play()
        fun stopPlaying()
        fun answer(questionId: String, response: List<Int>?)
        fun toggleFlag(questionId: String)
        fun goTo(index: Int)
        fun dismissNotice()

        /** Exam day: ends the part being sat (it can't be gone back to), or ends a break early. */
        fun endPart()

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
            val resumed: Boolean,
            /** How often each recording has been played, by [Exam.audioKey]. */
            val played: Map<String, Int> = emptyMap(),
            /** Exam day: the part being sat, when it started, and the end of the break before it, if on one. */
            val period: Int = 0,
            val periodStartedAt: Long = startedAt,
            val breakUntil: Long? = null,
            /** Milliseconds spent on each question so far, and when the current one was shown. */
            val spent: Map<String, Long> = emptyMap(),
            val shownAt: Long = startedAt
        ) : ScreenState {
            /**
             * The time since [shownAt] added to the current question. Time on a break or a notice
             * isn't a question's, and one stretch counts at most [MaxStretch] (the app left open).
             */
            fun tallied(now: Long): Taking {
                if (breakUntil != null || notice != null) return copy(shownAt = now)
                val id = exam.questions.getOrNull(current)?.id ?: return copy(shownAt = now)
                val stretch = (now - shownAt).coerceIn(0, ExamSessionScreenContract.MaxStretch)
                return copy(spent = spent + (id to (spent[id] ?: 0) + stretch), shownAt = now)
            }

            val answeredCount: Int get() = exam.questions.count { answers[it.id]?.isNotEmpty() == true }

            val examDay: Boolean get() = exam.config.examDay

            /** The questions that can be reached now: the part being sat on exam day, otherwise all. */
            val reachable: IntRange get() = if (examDay) exam.periodRange(period) else exam.questions.indices

            /** Exam day's Listening goes one way, as on the day: no going back to an earlier question. */
            val oneWay: Boolean get() = examDay && exam.questions[current].section == ExamSection.Listening

            val isLastPart: Boolean get() = !examDay || period >= exam.periods.lastIndex

            fun playsLeft(question: ExamQuestion): Int =
                (exam.config.maxPlays - (played[exam.audioKey(question)] ?: 0)).coerceAtLeast(0)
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
            val mistakes: MistakesState,
            /** Milliseconds spent on each question, by id. */
            val spent: Map<String, Long> = emptyMap()
        ) : ScreenState {
            val percent: Int get() = if (total == 0) 0 else correct * 100 / total
            /** The kanji and words answered wrong: grammar is never reviewed, so it isn't sent back. */
            val wrongSources: List<ExamSource>
                get() = exam.questions.filter { !it.isCorrect(answers[it.id]) }.map { it.source }
                    .filter { it is ExamSource.Kanji || it is ExamSource.Word }.distinct()
        }
    }

    companion object {
        /** The most one look at a question counts: longer, the app was most likely left open. */
        const val MaxStretch = 10 * 60_000L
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
    private val mistakes: ExamMistakes,
    private val speech: JapaneseSpeech,
    private val notebook: ConfusionNotebook
) : ExamSessionScreenContract.ViewModel {

    private val _state = MutableStateFlow<ExamSessionScreenContract.ScreenState>(ExamSessionScreenContract.ScreenState.Loading)
    override val state: StateFlow<ExamSessionScreenContract.ScreenState> = _state

    override val speaking: StateFlow<SpeakText?> get() = speech.speaking

    private var timer: Job? = null
    private var saving: Job? = null
    private var autoPlay: Job? = null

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
            val exam = if (config.redo) {
                Exam(config, history.mistakeQuestions(config.levelNumber).mapIndexed { i, q -> q.copy(id = "q$i") })
            } else builder.build(config)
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
            if (config.examDay) {
                updatePart(whileAway = false)
                startPartTimer()
            } else {
                config.minutes?.let { startTimer(it * 60, startedAt) }
            }
            playWhenShown()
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
            resumed = true,
            played = saved.played,
            period = saved.period,
            periodStartedAt = saved.periodStartedAt,
            breakUntil = saved.breakUntil,
            spent = saved.spent,
            // Time away isn't counted against the question.
            shownAt = now()
        )
        when {
            saved.exam.config.examDay -> {
                _state.value = taking
                // Parts and breaks that ended while away are caught up; time ran out if the last one did.
                if (updatePart(whileAway = true)) startPartTimer()
            }
            total == null -> _state.value = taking
            left == 0 -> timeUp(taking, whileAway = true)
            else -> {
                _state.value = taking
                startTimer(total, saved.startedAt)
            }
        }
        playWhenShown()
    }

    // region Listening

    /**
     * A listening question starts by itself the first time it is shown, as the recording does in
     * the real test. It waits a moment first, so passing through on the way to another question
     * doesn't use the play up.
     */
    private fun playWhenShown() {
        stopPlaying()
        val taking = _state.value as? ExamSessionScreenContract.ScreenState.Taking ?: return
        if (taking.notice != null || taking.breakUntil != null) return
        val question = taking.exam.questions[taking.current]
        if (question.audio == null || taking.played[taking.exam.audioKey(question)] != null) return
        autoPlay = viewModelScope.launch {
            delay(AutoPlayDelay)
            play()
        }
    }

    override fun play() {
        val taking = _state.value as? ExamSessionScreenContract.ScreenState.Taking ?: return
        val question = taking.exam.questions[taking.current]
        val audio = question.audio ?: return
        val key = taking.exam.audioKey(question) ?: return
        if (taking.playsLeft(question) == 0) return
        // Counted when it starts: stopping part-way doesn't give the play back.
        updateTaking { it.copy(played = it.played + (key to (it.played[key] ?: 0) + 1)) }
        // The device's voice reads at the level's test speed.
        speech.speak(audio.toSpeakText(taking.exam.config.level))
    }

    override fun stopPlaying() {
        autoPlay?.cancel()
        speech.stop()
    }

    // endregion

    /** The test whose time ran out, kept until the learner sees the result or throws it away. */
    private var timedOut: ExamSessionScreenContract.ScreenState.Taking? = null

    private fun timeUp(taking: ExamSessionScreenContract.ScreenState.Taking, whileAway: Boolean) {
        timer?.cancel()
        stopPlaying()
        timedOut = taking.tallied(now()).copy(secondsLeft = 0)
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
        val taking = (_state.value as? ExamSessionScreenContract.ScreenState.Taking ?: return onSaved()).tallied(now())
        timer?.cancel()
        saving?.cancel()
        stopPlaying()
        viewModelScope.launch {
            history.saveAnswers(
                SavedAnswers(
                    startedAt = taking.startedAt,
                    answers = taking.answers,
                    flagged = taking.flagged,
                    current = taking.current,
                    played = taking.played,
                    period = taking.period,
                    periodStartedAt = taking.periodStartedAt,
                    breakUntil = taking.breakUntil,
                    spent = taking.spent
                )
            )
            onSaved()
        }
    }

    /** Says plainly when a custom test has fewer questions than asked, and which parts are missing and why. */
    private fun shortfallNotice(exam: Exam): String? {
        val config = exam.config
        if (config.mock || config.redo) return null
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
                    current = taking.current,
                    played = taking.played,
                    period = taking.period,
                    periodStartedAt = taking.periodStartedAt,
                    breakUntil = taking.breakUntil,
                    spent = taking.spent
                )
            )
        }
    }

    // region Exam day

    /** Ticks the part's clock every second until time runs out on the last part. */
    private fun startPartTimer() {
        timer?.cancel()
        timer = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                if (!updatePart(whileAway = false)) break
            }
        }
    }

    /**
     * Brings exam day up to the clock: a part whose time is up goes to its break, a break that is
     * over starts the next part, and the last part running out ends the test. Returns false once
     * the test is no longer being taken.
     */
    private fun updatePart(whileAway: Boolean): Boolean {
        while (true) {
            val taking = _state.value as? ExamSessionScreenContract.ScreenState.Taking ?: return false
            val periods = taking.exam.periods
            val now = now()
            val breakUntil = taking.breakUntil
            if (breakUntil != null) {
                if (now >= breakUntil) {
                    _state.value = startPart(taking, taking.period + 1, at = breakUntil)
                    save()
                    playWhenShown()
                    continue
                }
                _state.value = taking.copy(secondsLeft = secondsUntil(breakUntil, now))
                return true
            }
            val minutes = periods.getOrNull(taking.period)?.minutes ?: return true
            val endsAt = taking.periodStartedAt + minutes * 60_000L
            if (now >= endsAt) {
                if (taking.isLastPart) {
                    timeUp(taking, whileAway)
                    return false
                }
                stopPlaying()
                _state.value = taking.tallied(minOf(now, endsAt)).copy(breakUntil = endsAt + ExamDayShape.BreakMinutes * 60_000L)
                save()
                continue
            }
            _state.value = taking.copy(secondsLeft = secondsUntil(endsAt, now))
            return true
        }
    }

    private fun startPart(
        taking: ExamSessionScreenContract.ScreenState.Taking,
        period: Int,
        at: Long
    ): ExamSessionScreenContract.ScreenState.Taking {
        val minutes = taking.exam.periods.getOrNull(period)?.minutes ?: 0
        return taking.copy(
            period = period,
            periodStartedAt = at,
            breakUntil = null,
            shownAt = at,
            current = taking.exam.periodRange(period).first,
            secondsLeft = secondsUntil(at + minutes * 60_000L, now())
        )
    }

    private fun secondsUntil(at: Long, now: Long): Int = ((at - now + 999) / 1000).toInt().coerceAtLeast(0)

    override fun endPart() {
        val taking = _state.value as? ExamSessionScreenContract.ScreenState.Taking ?: return
        if (!taking.examDay) return
        val now = now()
        when {
            taking.breakUntil != null -> {
                _state.value = startPart(taking, taking.period + 1, at = now)
                playWhenShown()
            }
            taking.isLastPart -> return finish()
            else -> {
                stopPlaying()
                _state.value = taking.tallied(now).copy(breakUntil = now + ExamDayShape.BreakMinutes * 60_000L)
                    .let { it.copy(secondsLeft = secondsUntil(it.breakUntil!!, now)) }
            }
        }
        save()
    }

    // endregion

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

    override fun goTo(index: Int) {
        updateTaking {
            val reachable = it.reachable
            var target = index.coerceIn(0, it.exam.questions.lastIndex)
            if (!reachable.isEmpty()) target = target.coerceIn(reachable)
            if (it.oneWay && target < it.current) target = it.current
            if (target == it.current) it else it.tallied(now()).copy(current = target)
        }
        playWhenShown()
    }

    override fun dismissNotice() {
        _state.update { if (it is ExamSessionScreenContract.ScreenState.Taking) it.copy(notice = null, shownAt = now()) else it }
        playWhenShown()
    }

    override fun finish() = finishInternal(timedOut = false)

    override fun abandon() {
        timer?.cancel()
        saving?.cancel()
        stopPlaying()
        viewModelScope.launch { history.clearInProgress() }
    }

    private fun finishInternal(timedOut: Boolean) {
        val taking = (_state.value as? ExamSessionScreenContract.ScreenState.Taking ?: return)
            .let { if (timedOut) it else it.tallied(now()) }
        timer?.cancel()
        saving?.cancel()
        stopPlaying()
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
            mistakes = ExamSessionScreenContract.MistakesState.Idle,
            spent = taking.spent
        )

        viewModelScope.launch {
            history.clearInProgress()
            // Wrong answers wait in "Redo my mistakes"; in a redo, right ones count towards leaving it.
            history.recordMistakes(exam, taking.answers, now())
            // A redo is practice, not a test: it stays out of the history and the pass predictor.
            if (!exam.config.redo) history.save(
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
            // Wrong choices on grammar questions go into the confusion notebook.
            exam.questions.forEach { question ->
                val source = question.source as? ExamSource.Grammar ?: return@forEach
                val picked = taking.answers[question.id]?.singleOrNull() ?: return@forEach
                if (question.isOrdering || question.choices.isEmpty() || picked == question.answer) return@forEach
                notebook.record(
                    pointId = source.pointId,
                    level = exam.config.level,
                    picked = question.choices.getOrNull(picked) ?: return@forEach,
                    answer = question.choices.getOrNull(question.answer) ?: return@forEach,
                    sentence = question.prompt,
                    reason = question.reasons.getOrNull(picked),
                    why = question.reasons.getOrNull(question.answer) ?: question.explanation
                )
            }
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

    private companion object {
        const val AutoPlayDelay = 1200L
    }

}
