package com.arkhins.nihonjo.core.course

import com.arkhins.nihonjo.core.content.ContentUpdater
import org.koin.core.module.Module

fun Module.addCourseDefinitions() {

    single { CourseContentRepository(store = get()) }

    single { ContentUpdater(store = get(), repository = get(), networkClients = get(), courseChanges = get()) }

    single { CourseChanges() }

    factory { KnownKanji(appPreferences = get(), srsCardRepository = get(), appDataRepository = get()) }

    factory { CourseWordForms(appPreferences = get(), knownKanji = get(), vocabRepository = get()) }

    factory {
        WaitingWords(
            courseWordForms = get(),
            courseManager = get(),
            vocabRepository = get(),
            srsCardRepository = get(),
            letterSrsManager = get(),
            appDataRepository = get(),
            appPreferences = get()
        )
    }

    single { KnownWords(appPreferences = get(), srsCardRepository = get(), appDataRepository = get()) }

    factory { CoursePlanner(timeUtils = get()) }

    factory { PlacementCheck(appDataRepository = get()) }

    single { ConfusionNotebook(appPreferences = get()) }

    factory { StudyWeeksLoader(reviewHistory = get(), appPreferences = get(), timeUtils = get()) }

    single {
        GrammarReviewManager(
            appPreferences = get(),
            srsCardRepository = get(),
            srsScheduler = get(),
            reviewHistoryRepository = get(),
            timeUtils = get(),
            changes = get()
        )
    }

    single {
        ReadingProgressManager(
            appPreferences = get(),
            content = get(),
            timeUtils = get(),
            changes = get()
        )
    }

    single {
        CourseManager(
            appPreferences = get(),
            appDataRepository = get(),
            letterRepository = get(),
            vocabRepository = get(),
            letterSrsManager = get(),
            vocabSrsManager = get(),
            dailyLimitManager = get(),
            content = get(),
            planner = get(),
            grammarReviews = get(),
            readingProgress = get(),
            courseChanges = get(),
            timeUtils = get(),
            reviewHistory = get(),
            srsScheduler = get(),
            knownKanji = get(),
            knownWords = get()
        )
    }

}
