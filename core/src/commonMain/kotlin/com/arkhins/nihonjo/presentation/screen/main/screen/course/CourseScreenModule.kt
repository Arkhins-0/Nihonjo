package com.arkhins.nihonjo.presentation.screen.main.screen.course

import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list.GrammarListScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_list.GrammarListViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_point.GrammarPointScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_point.GrammarPointViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study.GrammarStudyScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study.GrammarStudyViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.course.home.CourseScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.course.home.CourseViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list.ReadingListScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list.ReadingListViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_passage.ReadingPassageScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_passage.ReadingPassageViewModel

/** The JLPT course tab and the grammar and reading screens it opens. */
val courseScreenModule = module {

    multiplatformViewModel<CourseScreenContract.ViewModel> {
        CourseViewModel(
            viewModelScope = it.component1(),
            courseManager = get(),
            planner = get()
        )
    }

    multiplatformViewModel<GrammarListScreenContract.ViewModel> {
        GrammarListViewModel(
            viewModelScope = it.component1(),
            content = get(),
            grammarReviews = get()
        )
    }

    multiplatformViewModel<GrammarPointScreenContract.ViewModel> {
        GrammarPointViewModel(
            viewModelScope = it.component1(),
            content = get()
        )
    }

    multiplatformViewModel<GrammarStudyScreenContract.ViewModel> {
        GrammarStudyViewModel(
            viewModelScope = it.component1(),
            courseManager = get(),
            grammarReviews = get(),
            notebook = get()
        )
    }

    multiplatformViewModel<ReadingListScreenContract.ViewModel> {
        ReadingListViewModel(
            viewModelScope = it.component1(),
            content = get(),
            readingProgress = get(),
            knownWords = get(),
            courseManager = get()
        )
    }

    multiplatformViewModel<ReadingPassageScreenContract.ViewModel> {
        ReadingPassageViewModel(
            viewModelScope = it.component1(),
            content = get(),
            readingProgress = get()
        )
    }

}
