package com.arkhins.nihonjo.core.srs

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import org.koin.core.module.Module
import com.arkhins.nihonjo.core.srs.fsrs.DefaultFsrsScheduler
import com.arkhins.nihonjo.core.srs.fsrs.Fsrs5
import com.arkhins.nihonjo.core.srs.fsrs.FsrsScheduler
import com.arkhins.nihonjo.core.srs.use_case.DefaultGetSrsStatusUseCase
import com.arkhins.nihonjo.core.srs.use_case.GetSrsStatusUseCase

fun Module.applySrsDefinitions() {

    single<DailyLimitManager> {
        DefaultDailyLimitManager(
            appPreferences = get()
        )
    }

    single<LetterSrsManager> {
        DefaultLetterSrsManager(
            dailyLimitManager = get(),
            practiceRepository = get(),
            srsCardRepository = get(),
            reviewHistoryRepository = get(),
            timeUtils = get(),
            appPreferences = get(),
            coroutineScope = CoroutineScope(Dispatchers.IO)
        )
    }

    factory<GetSrsStatusUseCase> {
        DefaultGetSrsStatusUseCase(timeUtils = get())
    }

    factory { ReviewSpreader(appPreferences = get(), comingUp = get()) }

    factory {
        ComingUp(
            srsCardRepository = get(),
            appPreferences = get(),
            courseWordForms = get(),
            vocabSrsManager = get(),
            timeUtils = get()
        )
    }

    single<SrsCardRepository> {
        DefaultSrsCardRepository(fsrsCardRepository = get())
    }

    factory {
        StudyMemory(
            srsCardRepository = get(),
            letterSrsManager = get(),
            vocabRepository = get(),
            reviewHistory = get(),
            appPreferences = get(),
            timeUtils = get(),
            appDataRepository = get(),
            courseWordForms = get(),
            comingUp = get()
        )
    }

    factory {
        ProgressArchive(
            reviewHistory = get(),
            appPreferences = get(),
            timeUtils = get()
        )
    }

    factory {
        ProgressCharts(
            studyMemory = get(),
            srsCardRepository = get(),
            reviewHistory = get(),
            appPreferences = get(),
            timeUtils = get(),
            comingUp = get()
        )
    }

    factory<SrsScheduler> { DefaultSrsScheduler(fsrsScheduler = get()) }
    factory<FsrsScheduler> { DefaultFsrsScheduler(Fsrs5()) }

    single<VocabSrsManager> {
        DefaultVocabSrsManager(
            practiceRepository = get(),
            srsCardRepository = get(),
            dailyLimitManager = get(),
            timeUtils = get(),
            appPreferences = get(),
            reviewHistoryRepository = get(),
            coroutineScope = CoroutineScope(Dispatchers.IO)
        )
    }

}