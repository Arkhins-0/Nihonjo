package com.arkhins.nihonjo.presentation.screen.main.screen.exam

import org.koin.dsl.module
import com.arkhins.nihonjo.core.exam.ExamBuilder
import com.arkhins.nihonjo.core.exam.ExamHistoryManager
import com.arkhins.nihonjo.core.exam.ExamMistakes
import com.arkhins.nihonjo.core.exam.ExamPools
import com.arkhins.nihonjo.presentation.multiplatformViewModel

/** The Exam section: building tests, their history, sending mistakes to review, and its two screens. */
val examModule = module {

    factory {
        ExamPools(
            appData = get(),
            content = get(),
            srsCards = get(),
            grammarReviews = get(),
            readingProgress = get()
        )
    }

    factory { ExamBuilder(pools = get(), listening = get()) }

    single { ExamHistoryManager(appPreferences = get()) }

    factory {
        ExamMistakes(
            srsCards = get(),
            srsScheduler = get(),
            grammarReviews = get(),
            timeUtils = get()
        )
    }

    multiplatformViewModel<ExamHomeScreenContract.ViewModel> {
        ExamHomeViewModel(
            viewModelScope = it.component1(),
            historyManager = get()
        )
    }

    multiplatformViewModel<ExamSessionScreenContract.ViewModel> {
        ExamSessionViewModel(
            viewModelScope = it.component1(),
            builder = get(),
            history = get(),
            mistakes = get(),
            speech = get(),
            notebook = get()
        )
    }

}
