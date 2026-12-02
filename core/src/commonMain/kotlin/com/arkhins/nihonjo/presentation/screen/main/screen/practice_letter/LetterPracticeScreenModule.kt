package com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter

import org.koin.core.qualifier.named
import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case.DefaultGetLetterPracticeConfigurationUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case.DefaultGetLetterPracticeQueueDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case.DefaultGetLetterPracticeQueueItemDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case.DefaultGetLetterPracticeReviewStateUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case.DefaultUpdateLetterPracticeConfigurationUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case.GetLetterPracticeConfigurationUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case.GetLetterPracticeQueueDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case.GetLetterPracticeQueueItemDataUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case.GetLetterPracticeReviewStateUseCase
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.use_case.UpdateLetterPracticeConfigurationUseCase

val letterPracticeScreenModule = module {

    factory<GetLetterPracticeConfigurationUseCase> {
        DefaultGetLetterPracticeConfigurationUseCase(
            practicePreferences = get(),
            srsCardRepository = get()
        )
    }

    factory<UpdateLetterPracticeConfigurationUseCase> {
        DefaultUpdateLetterPracticeConfigurationUseCase(
            practicePreferences = get()
        )
    }

    factory<GetLetterPracticeQueueDataUseCase> {
        DefaultGetLetterPracticeQueueDataUseCase(
            practicePreferences = get(),
            srsCardRepository = get(),
            configurationUpdateScope = it.component1()
        )
    }

    factory<GetLetterPracticeQueueItemDataUseCase> {
        DefaultGetLetterPracticeQueueItemDataUseCase(
            appDataRepository = get()
        )
    }

    factory<GetLetterPracticeReviewStateUseCase> {
        DefaultGetLetterPracticeReviewStateUseCase(
            characterWriterCoroutineScope = it.component1()
        )
    }

    factory<LetterPracticeQueue>(named<LetterPracticeScreenContract>()) {
        DefaultLetterPracticeQueue(
            coroutineScope = it.component1(),
            timeUtils = get(),
            srsCardRepository = get(),
            srsScheduler = get(),
            getQueueItemDataUseCase = get(),
            reviewHistoryRepository = get(),
            analyticsManager = get()
        )
    }

    multiplatformViewModel<LetterPracticeScreenContract.ViewModel> {
        LetterPracticeViewModel(
            viewModelScope = it.component1(),
            getConfigurationUseCase = get(),
            updateConfigurationUseCase = get(),
            getQueueDataUseCase = get { it },
            practiceQueue = get(named<LetterPracticeScreenContract>()) { it },
            getReviewStateUseCase = get { it },
            analyticsManager = get(),
            kanaTtsManager = get()
        )
    }

    single<LetterPracticeScreenContract.Content> { DefaultLetterPracticeScreenContent }

}