package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.arkhins.nihonjo.core.course.TodayCards
import com.arkhins.nihonjo.core.exam.ExamPool
import com.arkhins.nihonjo.core.listening.ListeningConfig
import com.arkhins.nihonjo.core.listening.ListeningDrill
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration

/** Home tab of the JLPT course: setup the first time, then today's plan and progress. */
@Composable
fun CourseScreen(
    mainNavigationState: MainNavigationState,
    viewModel: CourseScreenContract.ViewModel = getMultiplatformViewModel()
) {

    val state = viewModel.state.collectAsState()

    // "Change level or date" and "Stop course" live on the You tab, which sends them here.
    val request by CourseRequests.pending.collectAsState()
    val started = state.value is CourseScreenContract.ScreenState.Started
    LaunchedEffect(request, started) {
        when (request) {
            CourseRequest.ChangeSetup -> if (started) {
                CourseRequests.pending.value = null
                viewModel.editSetup()
            }

            CourseRequest.Stop -> {
                CourseRequests.pending.value = null
                viewModel.stopCourse()
            }

            null -> Unit
        }
    }

    CourseScreenUI(
        state = state,
        onTargetSelected = { viewModel.selectTarget(it) },
        onStartLevelSelected = { viewModel.selectStartLevel(it) },
        onExamDateSelected = { viewModel.selectExamDate(it) },
        onOwnDeadlineSelected = { viewModel.selectOwnDeadline(it) },
        onDailyMostChanged = { viewModel.setDailyMost(it) },
        onOwnPaceSelected = { viewModel.selectOwnPace(it) },
        onKanjiWritingChanged = { viewModel.setKanjiWriting(it) },
        onReviewDaysSelected = { viewModel.setReviewDays(it) },
        onKnowsKanaSelected = { viewModel.setKnowsKana(it) },
        onSaveSetup = { viewModel.saveSetup() },
        onEditSetup = { viewModel.editSetup() },
        onCancelEdit = { viewModel.cancelEdit() },
        onStopCourse = { viewModel.stopCourse() },
        onStudyMore = { viewModel.studyMore() },
        onStudyKanji = { cards ->
            mainNavigationState.navigate(letterPractice(cards, ScreenLetterPracticeType.Reading))
        },
        onStudyKanjiWriting = { cards ->
            mainNavigationState.navigate(letterPractice(cards, ScreenLetterPracticeType.Writing))
        },
        onStudyVocab = { cards ->
            val configuration = VocabPracticeScreenConfiguration(
                cards = cards.all.map { (id, deck) -> VocabPracticeScreenConfiguration.Card(id, deck) },
                practiceType = ScreenVocabPracticeType.Flashcard,
                startAtOnce = true
            )
            mainNavigationState.navigate(MainDestination.VocabPractice(configuration))
        },
        onStudyVocabReview = { cards ->
            val configuration = VocabPracticeScreenConfiguration(
                cards = cards.all.map { (id, deck) -> VocabPracticeScreenConfiguration.Card(id, deck) },
                practiceType = ScreenVocabPracticeType.ReadingPicker,
                startAtOnce = true
            )
            mainNavigationState.navigate(MainDestination.VocabPractice(configuration))
        },
        onStudyGrammar = { mainNavigationState.navigate(MainDestination.GrammarStudy()) },
        onOpenReading = { passageId -> mainNavigationState.navigate(MainDestination.ReadingPassage(passageId)) },
        onOpenGrammarList = { level -> mainNavigationState.navigate(MainDestination.GrammarList(level.number)) },
        onOpenReadingList = { level -> mainNavigationState.navigate(MainDestination.ReadingList(level.number)) },
        onOpenExam = { mainNavigationState.navigate(MainDestination.Exam) },
        onOpenListening = { mainNavigationState.navigate(MainDestination.Listening) },
        onOpenDialogue = { dialogue ->
            mainNavigationState.navigate(
                MainDestination.ListeningSession(
                    ListeningConfig(
                        drill = ListeningDrill.Point,
                        levelNumber = dialogue.level.number,
                        questionCount = 1,
                        pool = ExamPool.Studied,
                        itemId = dialogue.itemId,
                        dayDialogue = true
                    )
                )
            )
        }
    )

}

private fun letterPractice(
    cards: TodayCards<String>,
    type: ScreenLetterPracticeType
): MainDestination = MainDestination.LetterPractice(
    LetterPracticeScreenConfiguration(
        practiceType = type,
        cards = cards.all.map { (letter, deck) -> LetterPracticeScreenConfiguration.Card(letter, deck) },
        startAtOnce = true
    )
)
