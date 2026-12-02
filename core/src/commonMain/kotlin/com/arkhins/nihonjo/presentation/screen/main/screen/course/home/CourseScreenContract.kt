package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate
import com.arkhins.nihonjo.core.course.CourseDashboard
import com.arkhins.nihonjo.core.course.CoursePlan
import com.arkhins.nihonjo.core.course.JlptLevel

interface CourseScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>

        fun selectTarget(level: JlptLevel)
        fun selectExamDate(date: LocalDate)
        fun setKanjiWriting(enabled: Boolean)

        /** Start the course, or save a changed target or date. */
        fun saveSetup()

        fun editSetup()
        fun cancelEdit()
        fun stopCourse()

        /** Today's plan is done: add one more day's worth. */
        fun studyMore()
    }

    sealed interface ScreenState {

        data object Loading : ScreenState

        /** Choosing a level and exam date: the first time, or when changing the plan. */
        data class Setup(
            val target: JlptLevel,
            val examDate: LocalDate,
            val examDates: List<LocalDate>,
            val kanjiWriting: Boolean,
            /** Null while it is being counted. */
            val plan: CoursePlan?,
            val isEditing: Boolean,
            val isSaving: Boolean
        ) : ScreenState

        data class Started(
            val dashboard: CourseDashboard
        ) : ScreenState

    }

}
