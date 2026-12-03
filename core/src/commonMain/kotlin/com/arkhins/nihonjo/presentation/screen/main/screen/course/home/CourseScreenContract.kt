package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate
import com.arkhins.nihonjo.core.course.CourseDashboard
import com.arkhins.nihonjo.core.course.CoursePace
import com.arkhins.nihonjo.core.course.CoursePlan
import com.arkhins.nihonjo.core.course.JlptLevel

interface CourseScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>

        fun selectTarget(level: JlptLevel)

        /** The level to begin at, for a learner who has already done the easier ones. */
        fun selectStartLevel(level: JlptLevel)
        fun selectExamDate(date: LocalDate)

        /** Study without an exam date, at this pace. */
        fun selectOwnPace(pace: CoursePace)
        fun setKanjiWriting(enabled: Boolean)
        fun setReviewDays(days: Int)

        /** Whether the learner can already read hiragana and katakana. */
        fun setKnowsKana(knows: Boolean)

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
            /** The level the course begins at; N5 unless easier levels are skipped. */
            val startLevel: JlptLevel,
            val examDate: LocalDate,
            val examDates: List<LocalDate>,
            /** Set when there is no exam date: the amount studied each day instead. */
            val pace: CoursePace?,
            val kanjiWriting: Boolean,
            /** Days kept free before the exam for review. */
            val reviewDays: Int,
            /** Can the learner read kana? Null until answered; the course can't start before that. */
            val knowsKana: Boolean?,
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
