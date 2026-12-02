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
import com.arkhins.nihonjo.core.course.CoursePlanner
import com.arkhins.nihonjo.core.course.JlptLevel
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
        if (dashboard == null) {
            if (_state.value !is ScreenState.Setup) showSetup(existing = null)
            return
        }
        _state.value = ScreenState.Started(dashboard)
        // Keeps the pace current as days pass.
        courseManager.applyDailyLimits(dashboard.settings, dashboard.plan)
    }

    private fun showSetup(existing: CourseDashboard?) {
        val upcoming = planner.upcomingExamDates()
        val dates = (upcoming + listOfNotNull(existing?.examDate)).distinct().sorted()
        _state.value = ScreenState.Setup(
            target = existing?.target ?: JlptLevel.N2,
            examDate = existing?.examDate ?: planner.suggestedExamDate(upcoming),
            examDates = dates,
            kanjiWriting = existing?.settings?.kanjiWriting ?: false,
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
            val plan = courseManager.preview(setup.target, setup.examDate)
            updateSetup { if (it.target == setup.target && it.examDate == setup.examDate) it.copy(plan = plan) else it }
        }
    }

    override fun selectTarget(level: JlptLevel) {
        updateSetup { it.copy(target = level, plan = null) }
        updatePlanPreview()
    }

    override fun selectExamDate(date: LocalDate) {
        updateSetup { it.copy(examDate = date, plan = null) }
        updatePlanPreview()
    }

    override fun setKanjiWriting(enabled: Boolean) {
        updateSetup { it.copy(kanjiWriting = enabled) }
    }

    override fun saveSetup() {
        val setup = _state.value as? ScreenState.Setup ?: return
        if (setup.isSaving) return
        _state.value = setup.copy(isSaving = true)
        viewModelScope.launch {
            courseManager.start(setup.target, setup.examDate, setup.kanjiWriting)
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
