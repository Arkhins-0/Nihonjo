package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import kotlinx.datetime.LocalDate
import com.arkhins.nihonjo.core.course.CoursePace
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.TodayCards
import com.arkhins.nihonjo.core.course.DayDialogue
import com.arkhins.nihonjo.presentation.common.MultiplatformBackHandler
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.course.home.CourseScreenContract.ScreenState

@Composable
fun CourseScreenUI(
    state: State<ScreenState>,
    onTargetSelected: (JlptLevel) -> Unit,
    onStartLevelSelected: (JlptLevel) -> Unit,
    onExamDateSelected: (LocalDate) -> Unit,
    onOwnDeadlineSelected: (LocalDate) -> Unit,
    onDailyMostChanged: (com.arkhins.nihonjo.core.course.DailyMost) -> Unit,
    onOwnPaceSelected: (CoursePace) -> Unit,
    onKanjiWritingChanged: (Boolean) -> Unit,
    onReviewDaysSelected: (Int) -> Unit,
    onKnowsKanaSelected: (Boolean) -> Unit,
    onSaveSetup: () -> Unit,
    onEditSetup: () -> Unit,
    onCancelEdit: () -> Unit,
    onStopCourse: () -> Unit,
    onStudyMore: () -> Unit,
    onStudyKanji: (TodayCards<String>) -> Unit,
    onStudyKanjiWriting: (TodayCards<String>) -> Unit,
    onStudyVocab: (TodayCards<Long>) -> Unit,
    onStudyVocabReview: (TodayCards<Long>) -> Unit,
    onStudyGrammar: () -> Unit,
    onOpenReading: (passageId: String) -> Unit,
    onOpenGrammarList: (JlptLevel) -> Unit,
    onOpenReadingList: (JlptLevel) -> Unit,
    onOpenExam: () -> Unit = {},
    onOpenListening: () -> Unit = {},
    onOpenDialogue: (DayDialogue) -> Unit = {}
) {

    when (val current = state.value) {
        ScreenState.Loading -> CourseLoading()

        // The first start is the intro, one question a screen; changing the plan later is one page.
        is ScreenState.Setup -> if (!current.isEditing) CourseIntroUI(
            state = current,
            onTargetSelected = onTargetSelected,
            onStartLevelSelected = onStartLevelSelected,
            onExamDateSelected = onExamDateSelected,
            onOwnPaceSelected = onOwnPaceSelected,
            onKanjiWritingChanged = onKanjiWritingChanged,
            onKnowsKanaSelected = onKnowsKanaSelected,
            onSave = onSaveSetup
        ) else {
            // Back leaves the plan as it was, like Cancel.
            MultiplatformBackHandler(onCancelEdit)
            CourseSetupUI(
                state = current,
                onTargetSelected = onTargetSelected,
                onStartLevelSelected = onStartLevelSelected,
                onExamDateSelected = onExamDateSelected,
                onOwnDeadlineSelected = onOwnDeadlineSelected,
                onDailyMostChanged = onDailyMostChanged,
                onOwnPaceSelected = onOwnPaceSelected,
                onKanjiWritingChanged = onKanjiWritingChanged,
                onReviewDaysSelected = onReviewDaysSelected,
                onKnowsKanaSelected = onKnowsKanaSelected,
                onSave = onSaveSetup,
                onCancel = onCancelEdit
            )
        }

        is ScreenState.Started -> CourseDashboardUI(
            dashboard = current.dashboard,
            onEdit = onEditSetup,
            onStop = onStopCourse,
            onStudyMore = onStudyMore,
            onStudyKanji = onStudyKanji,
            onStudyKanjiWriting = onStudyKanjiWriting,
            onStudyVocab = onStudyVocab,
            onStudyVocabReview = onStudyVocabReview,
            onStudyGrammar = onStudyGrammar,
            onOpenReading = onOpenReading,
            onOpenGrammarList = onOpenGrammarList,
            onOpenReadingList = onOpenReadingList,
            onOpenExam = onOpenExam,
            onOpenListening = onOpenListening,
            onOpenDialogue = onOpenDialogue
        )
    }

}
