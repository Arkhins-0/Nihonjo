package com.arkhins.nihonjo.core.user_data.database

import org.koin.core.module.Module
import com.arkhins.nihonjo.core.user_data.database.migration.UserDataDatabaseMigrationProvider
import com.arkhins.nihonjo.core.user_data.database.sqldelight.SqlDelightFsrsCardRepository
import com.arkhins.nihonjo.core.user_data.database.sqldelight.SqlDelightLetterPracticeRepository
import com.arkhins.nihonjo.core.user_data.database.sqldelight.SqlDelightReviewHistoryRepository
import com.arkhins.nihonjo.core.user_data.database.sqldelight.SqlDelightVocabPracticeRepository
import com.arkhins.nihonjo.core.user_data.database.use_case.DefaultUpdateLocalDataTimestampUseCase
import com.arkhins.nihonjo.core.user_data.database.use_case.UpdateLocalDataTimestampUseCase

fun Module.addUserDataDatabaseDefinitions() {

    single<UserDataDatabaseContract.Manager> {
        DefaultUserDataDatabaseManager(
            databasePlatformHandler = get(),
            updateLocalDataTimestampUseCase = get()
        )
    }

    single<UserDataDatabaseContract.MigrationProvider> {
        UserDataDatabaseMigrationProvider(
            preferences = get(),
            appDataRepository = get(),
            observable = get()
        )
    }

    single<UserDataDatabaseContract.MigrationObservable> {
        DefaultMigrationObservable()
    }

    single<LetterPracticeRepository> {
        SqlDelightLetterPracticeRepository(
            databaseManager = get()
        )
    }

    single<VocabPracticeRepository> {
        SqlDelightVocabPracticeRepository(
            databaseManager = get()
        )
    }

    factory<UpdateLocalDataTimestampUseCase> {
        DefaultUpdateLocalDataTimestampUseCase(
            appPreferences = get(),
            timeUtils = get()
        )
    }

    single<FsrsCardRepository> {
        SqlDelightFsrsCardRepository(
            userDataDatabaseManager = get()
        )
    }

    single { com.arkhins.nihonjo.core.data.DataFixRepository(databaseManager = get()) }

    single<ReviewHistoryRepository> {
        SqlDelightReviewHistoryRepository(
            userDataDatabaseManager = get()
        )
    }

}