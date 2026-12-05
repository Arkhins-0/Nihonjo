package com.arkhins.nihonjo.core.course

import org.koin.core.module.Module

fun Module.addCourseDefinitions() {

    single { CourseContentRepository() }

    single { CourseChanges() }

    factory { KnownKanji(appPreferences = get(), srsCardRepository = get(), appDataRepository = get()) }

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
