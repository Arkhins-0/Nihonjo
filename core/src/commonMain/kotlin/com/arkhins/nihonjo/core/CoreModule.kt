package com.arkhins.nihonjo.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import org.koin.dsl.binds
import org.koin.dsl.module
import com.arkhins.nihonjo.core.analytics.AnalyticsManager
import com.arkhins.nihonjo.core.analytics.PrintAnalyticsManager
import com.arkhins.nihonjo.core.app_data.AppDataDatabaseProvider
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.SqlDelightAppDataRepository
import com.arkhins.nihonjo.core.backup.BackupManager
import com.arkhins.nihonjo.core.course.addCourseDefinitions
import com.arkhins.nihonjo.core.backup.BackupRestoreCompletionNotifier
import com.arkhins.nihonjo.core.backup.BackupRestoreEventsProvider
import com.arkhins.nihonjo.core.backup.BackupRestoreObservable
import com.arkhins.nihonjo.core.backup.DefaultBackupManager
import com.arkhins.nihonjo.core.feedback.DefaultFeedbackManager
import com.arkhins.nihonjo.core.feedback.DefaultFeedbackUserDataProvider
import com.arkhins.nihonjo.core.feedback.FeedbackManager
import com.arkhins.nihonjo.core.feedback.FeedbackUserDataProvider
import com.arkhins.nihonjo.core.japanese.CharacterClassifier
import com.arkhins.nihonjo.core.japanese.DefaultCharacterClassifier
import com.arkhins.nihonjo.core.listening.ListeningRecordings
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.srs.applySrsDefinitions
import com.arkhins.nihonjo.core.sync.addSyncDefinitions
import com.arkhins.nihonjo.core.theme_manager.ThemeManager
import com.arkhins.nihonjo.core.time.DefaultTimeUtils
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.database.addUserDataDatabaseDefinitions
import com.arkhins.nihonjo.core.user_data.preferences.BackupPropertiesHolder
import com.arkhins.nihonjo.core.user_data.preferences.DataStorePreferencesManager
import com.arkhins.nihonjo.core.user_data.preferences.DefaultPreferencesBackupManager
import com.arkhins.nihonjo.core.user_data.preferences.DefaultUserPreferencesMigrationManager
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesBackupManager
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesManager
import com.arkhins.nihonjo.core.user_data.preferences.UserPreferencesMigrationManager

val coreModule = module {

    applySrsDefinitions()
    addNetworkClientsDefinitions()
    addSyncDefinitions()
    addAccountDefinitions()
    addUserDataDatabaseDefinitions()

    single<AnalyticsManager> { PrintAnalyticsManager() }

    single { com.arkhins.nihonjo.presentation.common.haptics.AppHaptics(appPreferences = get()) }

    single {
        ListeningRecordings(
            folder = get(),
            engineFactory = get(),
            scope = CoroutineScope(Dispatchers.Main)
        )
    }

    single {
        JapaneseSpeech(
            engine = get(),
            appPreferences = get(),
            scope = CoroutineScope(Dispatchers.Main),
            recordings = get(),
            clips = get()
        )
    }

    addCourseDefinitions()

    single<AppDataRepository> {
        val deferredDatabase = get<AppDataDatabaseProvider>().provideAsync()
        SqlDelightAppDataRepository(deferredDatabase)
    }

    factory {
        com.arkhins.nihonjo.core.user_data.DeleteLocalDataUseCase(
            databaseManager = get(),
            preferencesBackupManager = get(),
            restoreCompletionNotifier = get()
        )
    }

    factory<PreferencesBackupManager> {
        DefaultPreferencesBackupManager(
            preferencesManager = get(),
            backupPropertiesHolder = get(),
            timeUtils = get()
        )
    }

    single<UserPreferencesMigrationManager> {
        DefaultUserPreferencesMigrationManager(
            dataStore = get()
        )
    }

    single {
        DataStorePreferencesManager(
            dataStore = get(),
            migrationManager = get(),
            timeUtils = get()
        )
    } binds arrayOf(
        PreferencesManager::class,
        BackupPropertiesHolder::class
    )

    single<PreferencesContract.AppPreferences> { get<PreferencesManager>().appPreferences }

    single<PreferencesContract.PracticePreferences> { get<PreferencesManager>().practicePreferences }

    single { BackupRestoreObservable() } binds arrayOf(
        BackupRestoreCompletionNotifier::class,
        BackupRestoreEventsProvider::class
    )

    factory<BackupManager> {
        DefaultBackupManager(
            userDataDatabaseManager = get(),
            preferencesBackupManager = get(),
            archiveHandler = get(),
            restoreCompletionNotifier = get()
        )
    }

    factory<TimeUtils> { DefaultTimeUtils }

    single<ThemeManager> {
        ThemeManager(appPreferences = get())
    }

    single<CharacterClassifier> { DefaultCharacterClassifier(appDataRepository = get()) }

    single<Json> { Json.Default }

    single<NetworkApi> {
        DefaultNetworkApi(
            networkClients = get(),
            json = Json { ignoreUnknownKeys = true }
        )
    }

    factory<FeedbackManager> {
        DefaultFeedbackManager(
            networkApi = get(),
            userDataProvider = get()
        )
    }

    factory<FeedbackUserDataProvider> {
        DefaultFeedbackUserDataProvider()
    }

    single {
        VocabCardResolver(
            vocabPracticeRepository = get(),
            appDataRepository = get()
        )
    }

}