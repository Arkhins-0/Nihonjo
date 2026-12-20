package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import com.arkhins.nihonjo.core.course.CourseDashboard
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.CoursePace
import com.arkhins.nihonjo.core.course.CoursePlanner
import com.arkhins.nihonjo.core.course.DefaultReviewDays
import com.arkhins.nihonjo.core.course.DailyMost
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.LearnByWritingDefault
import com.arkhins.nihonjo.presentation.LifecycleAwareViewModel
import com.arkhins.nihonjo.presentation.LifecycleState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.home.CourseScreenContract.ScreenState

class CourseViewModel(
    private val viewModelScope: CoroutineScope,
    private val courseManager: CourseManager,
    private val planner: CoursePlanner
) : CourseScreenContract.ViewModel, LifecycleAwareViewModel {

    override val lifecycleState = MutableStateFlow(LifecycleState.Hidden)

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)
    override val state: StateFlow<ScreenState> = _state

    private var previewJob: Job? = null

    init {
        // Recount whenever the tab is on screen and something it shows has changed.
        viewModelScope.launch {
            @OptIn(ExperimentalCoroutinesApi::class)
            lifecycleState
                .flatMapLatest { lifecycle ->
                    if (lifecycle == LifecycleState.Visible) courseManager.changes.onStart { emit(Unit) }
                    else emptyFlow()
                }
                .collectLatest { refresh() }
        }
    }

    private suspend fun refresh() {
        val current = _state.value
        // Leave a setup in progress alone; saving it reloads when done.
        if (current is ScreenState.Setup && (current.isEditing || current.isSaving)) return

        val dashboard = courseManager.dashboard()
        // A setup opened while the dashboard loaded (Change level or date, from You) stays.
        val now = _state.value
        if (now is ScreenState.Setup && (now.isEditing || now.isSaving)) return
        if (dashboard == null) {
            if (_state.value !is ScreenState.Setup) showSetup(existing = null)
            return
        }
        _state.value = ScreenState.Started(dashboard)
    }

    private fun showSetup(existing: CourseDashboard?) {
        val upcoming = planner.upcomingExamDates()
        val ownDeadline = existing?.settings?.ownDeadline == true
        // An own date isn't a JLPT day: it has its own chip.
        val dates = (upcoming + listOfNotNull(existing?.examDate?.takeUnless { ownDeadline })).distinct().sorted()
        _state.value = ScreenState.Setup(
            // A first course starts at the first level; someone aiming higher picks it.
            target = existing?.target ?: JlptLevel.N5,
            startLevel = existing?.settings?.start ?: JlptLevel.N5,
            examDate = existing?.examDate ?: planner.suggestedExamDate(upcoming),
            examDates = dates,
            pace = existing?.settings?.pace,
            kanjiWriting = existing?.settings?.writes ?: LearnByWritingDefault,
            reviewDays = existing?.settings?.reviewDaysOrDefault ?: DefaultReviewDays,
            ownDeadline = ownDeadline,
            dailyMost = existing?.settings?.dailyMost ?: DailyMost(),
            // Asked once, when the course is first set up; editing keeps the earlier answer.
            knowsKana = existing?.settings?.let { !it.kanaFirst },
            plan = null,
            isEditing = existing != null,
            isSaving = false
        )
        updatePlanPreview()
    }

    private fun updateSetup(update: (ScreenState.Setup) -> ScreenState.Setup) {
        val current = _state.value as? ScreenState.Setup ?: return
        _state.value = update(current)
    }

    private fun updatePlanPreview() {
        val setup = _state.value as? ScreenState.Setup ?: return
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            val plan = courseManager.preview(
                setup.target, setup.examDate, setup.reviewDays, setup.startLevel, setup.pace, setup.dailyMost
            )
            updateSetup {
                if (it.target == setup.target && it.examDate == setup.examDate &&
                    it.reviewDays == setup.reviewDays && it.startLevel == setup.startLevel && it.pace == setup.pace &&
                    it.dailyMost == setup.dailyMost
                ) {
                    it.copy(plan = plan)
                } else it
            }
        }
    }

    override fun selectTarget(level: JlptLevel) {
        // The start can't be harder than the level being sat.
        updateSetup {
            it.copy(target = level, startLevel = if (it.startLevel.number < level.number) level else it.startLevel, plan = null)
        }
        updatePlanPreview()
    }

    override fun selectStartLevel(level: JlptLevel) {
        updateSetup { if (level.number >= it.target.number) it.copy(startLevel = level, plan = null) else it }
        updatePlanPreview()
    }

    override fun selectExamDate(date: LocalDate) {
        // Picking a date goes back to a course paced to the exam.
        updateSetup {
            // Back from an own date, whose course ran right up to it: keep the usual review time again.
            val reviewDays = if (it.ownDeadline && it.reviewDays == 0) DefaultReviewDays else it.reviewDays
            it.copy(examDate = date, pace = null, ownDeadline = false, reviewDays = reviewDays, plan = null)
        }
        updatePlanPreview()
    }

    override fun selectOwnDeadline(date: LocalDate) {
        // The learner's own date is the finish line: no review days are kept before it unless chosen.
        updateSetup { it.copy(examDate = date, pace = null, ownDeadline = true, reviewDays = 0, plan = null) }
        updatePlanPreview()
    }

    override fun setDailyMost(most: DailyMost) {
        updateSetup { it.copy(dailyMost = most, plan = null) }
        updatePlanPreview()
    }

    override fun selectOwnPace(pace: CoursePace) {
        updateSetup { it.copy(pace = pace, plan = null) }
        updatePlanPreview()
    }

    override fun setKanjiWriting(enabled: Boolean) {
        updateSetup { it.copy(kanjiWriting = enabled) }
    }

    override fun setReviewDays(days: Int) {
        updateSetup { it.copy(reviewDays = days, plan = null) }
        updatePlanPreview()
    }

    override fun setKnowsKana(knows: Boolean) {
        updateSetup { it.copy(knowsKana = knows) }
    }

    override fun saveSetup() {
        val setup = _state.value as? ScreenState.Setup ?: return
        if (setup.isSaving) return
        val knowsKana = setup.knowsKana ?: return
        _state.value = setup.copy(isSaving = true)
        viewModelScope.launch {
            courseManager.start(
                target = setup.target,
                examDate = setup.examDate,
                kanjiWriting = setup.kanjiWriting,
                reviewDays = setup.reviewDays,
                kanaFirst = !knowsKana,
                startLevel = setup.startLevel,
                pace = setup.pace,
                ownDeadline = setup.ownDeadline,
                most = setup.dailyMost
            )
            _state.value = ScreenState.Loading
            refresh()
        }
    }

    override fun editSetup() {
        val started = _state.value as? ScreenState.Started ?: return
        showSetup(existing = started.dashboard)
    }

    override fun cancelEdit() {
        val setup = _state.value as? ScreenState.Setup ?: return
        if (!setup.isEditing) return
        _state.value = ScreenState.Loading
        viewModelScope.launch { refresh() }
    }

    override fun studyMore() {
        // The dashboard refreshes itself through courseManager.changes.
        viewModelScope.launch { courseManager.studyMore() }
    }

    override fun stopCourse() {
        viewModelScope.launch {
            courseManager.stop()
            if (_state.value !is ScreenState.Setup) showSetup(existing = null)
        }
    }

}
