package com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab

import org.koin.dsl.module
import com.arkhins.nihonjo.core.reader.ReaderSentences
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeFlashcardDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeQueueDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeReadingDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeSummaryItemUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeWritingDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeFlashcardDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeQueueDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeReadingDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeSummaryItemUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeWritingDataUseCase

val vocabPracticeScreenModule = module {

    factory<GetVocabPracticeFlashcardDataUseCase> {
        DefaultGetVocabPracticeFlashcardDataUseCase(
            vocabCardResolver = get(),
            appDataRepository = get(),
            courseWordForms = get(),
            readerSentences = get()
        )
    }

    // Sentences words were saved from in Read anything, shown as their cards' examples.
    factory { ReaderSentences(appPreferences = get(), dataStore = get()) }

    factory<GetVocabPracticeQueueDataUseCase> {
        DefaultGetVocabPracticeQueueDataUseCase(
            srsCardRepository = get(),
            vocabCardResolver = get(),
            courseWordForms = get()
        )
    }

    factory<GetVocabPracticeSummaryItemUseCase> { DefaultGetVocabPracticeSummaryItemUseCase() }

    factory<GetVocabPracticeReadingDataUseCase> {
        DefaultGetVocabPracticeReadingDataUseCase(
            vocabCardResolver = get(),
            appDataRepository = get(),
            courseWordForms = get(),
            speech = get()
        )
    }

    factory<GetVocabPracticeWritingDataUseCase> {
        DefaultGetVocabPracticeWritingDataUseCase(
            vocabCardResolver = get(),
            appDataRepository = get(),
            courseWordForms = get()
        )
    }


    factory<VocabPracticeQueue> {
        DefaultVocabPracticeQueue(
            coroutineScope = it.component1(),
            timeUtils = get(),
            srsCardRepository = get(),
            srsScheduler = get(),
            getFlashcardReviewStateUseCase = get(),
            getReadingReviewStateUseCase = get(),
            getWritingReviewStateUseCase = get(),
            getSummaryItemUseCase = get(),
            reviewHistoryRepository = get(),
            analyticsManager = get(),
            vocabCardResolver = get(),
            courseWordForms = get()
        )
    }

    multiplatformViewModel<VocabPracticeScreenContract.ViewModel> {
        VocabPracticeViewModel(
            viewModelScope = it.component1(),
            practicePreferences = get(),
            getQueueDataUseCase = get(),
            practiceQueue = get { it },
            analyticsManager = get()
        )
    }
}