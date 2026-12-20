package com.arkhins.nihonjo.di

import com.arkhins.nihonjo.core.speech.AndroidPitchRecorder
import com.arkhins.nihonjo.core.speech.AndroidSpeechListener
import com.arkhins.nihonjo.core.speech.PitchRecorder
import com.arkhins.nihonjo.core.speech.SpeechListener
import com.arkhins.nihonjo.core.content.FileContentFileStore
import com.arkhins.nihonjo.core.content.ContentFileStore
import android.app.ActivityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.media3.exoplayer.ExoPlayer
import androidx.work.WorkManager
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module
import com.arkhins.nihonjo.AndroidMainBuildConfig
import com.arkhins.nihonjo.core.AndroidThemeManager
import com.arkhins.nihonjo.core.BuildConfig
import com.arkhins.nihonjo.core.app_data.AppDataDatabaseProvider
import com.arkhins.nihonjo.core.app_data.AndroidAppDataDatabaseProvider
import com.arkhins.nihonjo.core.app_data.AndroidDictionaryUpdater
import com.arkhins.nihonjo.core.app_data.DictionaryUpdater
import com.arkhins.nihonjo.core.data.AndroidDataUpdater
import com.arkhins.nihonjo.core.data.DataUpdater
import com.arkhins.nihonjo.core.backup.AndroidBackupArchiveHandler
import com.arkhins.nihonjo.core.backup.BackupArchiveHandler
import com.arkhins.nihonjo.core.file.AndroidPlatformFileHandler
import com.arkhins.nihonjo.core.file.PlatformFileHandler
import com.arkhins.nihonjo.core.logger.LoggerConfiguration
import com.arkhins.nihonjo.core.notification.ReminderNotificationContract
import com.arkhins.nihonjo.core.notification.ReminderNotificationHandleScheduledActionUseCase
import com.arkhins.nihonjo.core.notification.ReminderNotificationManager
import com.arkhins.nihonjo.core.notification.ReminderNotificationScheduler
import com.arkhins.nihonjo.core.speech.AndroidSpeechEngine
import com.arkhins.nihonjo.core.speech.SpeechEngine
import com.arkhins.nihonjo.core.sync.AndroidSyncBackupFileProvider
import com.arkhins.nihonjo.core.sync.SyncBackupFileProvider
import com.arkhins.nihonjo.core.theme_manager.ThemeManager
import com.arkhins.nihonjo.core.tts.AndroidKanaTtsManager
import com.arkhins.nihonjo.core.tts.KanaTtsManager
import com.arkhins.nihonjo.core.tts.Neural2BKanaVoiceData
import com.arkhins.nihonjo.core.user_data.AndroidUserDataDatabasePlatformHandler
import com.arkhins.nihonjo.core.user_data.database.UserDataDatabaseContract
import com.arkhins.nihonjo.core.user_data.preferences.DefaultUserPreferencesMigrationManager
import com.arkhins.nihonjo.presentation.backupScreenComponents
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.AndroidReminderSettingListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.settingItemsQualifier

actual val platformComponentsModule: Module = module {

    factory { LoggerConfiguration(isEnabled = BuildConfig.DEBUG) }

    factory { ExoPlayer.Builder(androidContext()).build() }

    factory<SyncBackupFileProvider> {
        AndroidSyncBackupFileProvider(
            context = androidContext()
        )
    }

    factory<KanaTtsManager> {
        AndroidKanaTtsManager(
            player = get(),
            voiceData = Neural2BKanaVoiceData(
                assetPath = "files/${AndroidMainBuildConfig.kanaVoiceAssetName}"
            )
        )
    }

    single<SpeechEngine> { AndroidSpeechEngine(context = androidContext()) }
    single<SpeechListener> { AndroidSpeechListener(androidContext()) }
    single<PitchRecorder> { AndroidPitchRecorder(androidContext(), get()) }

    single<ContentFileStore> { FileContentFileStore(java.io.File(androidContext().filesDir, "content")) }

    single<AppDataDatabaseProvider> {
        AndroidAppDataDatabaseProvider(
            context = androidContext()
        )
    }

    // Dictionary updates from the dict-vN releases, switched to at the next start.
    single<DictionaryUpdater> { AndroidDictionaryUpdater(context = androidContext()) }

    // Study data (data-vN releases): asked for at the start when a newer release is out.
    single<DataUpdater> { AndroidDataUpdater(context = androidContext(), courseContent = get()) }

    single<UserDataDatabaseContract.PlatformHandler> {
        AndroidUserDataDatabasePlatformHandler(
            context = androidContext(),
            migrationProvider = get()
        )
    }

    factory<PlatformFileHandler> {
        AndroidPlatformFileHandler(
            contentResolver = androidContext().contentResolver
        )
    }

    factory<BackupArchiveHandler> {
        AndroidBackupArchiveHandler(
            contentResolver = androidContext().contentResolver
        )
    }

    single<DataStore<*>> {
        PreferenceDataStoreFactory.create(
            migrations = DefaultUserPreferencesMigrationManager.DefaultMigrations,
            produceFile = { androidContext().preferencesDataStoreFile("preferences") }
        )
    }

    single<ThemeManager> {
        AndroidThemeManager(appPreferences = get())
    }

    factory<WorkManager> { WorkManager.getInstance(androidContext()) }
    factory<NotificationManagerCompat> { NotificationManagerCompat.from(androidContext()) }
    factory<ActivityManager> { androidContext().getSystemService<ActivityManager>()!! }

    factory<ReminderNotificationContract.Scheduler> {
        ReminderNotificationScheduler(
            workManger = get(),
            timeUtils = get()
        )
    }

    factory<ReminderNotificationContract.Manager> {
        ReminderNotificationManager(
            context = androidContext(),
            notificationManager = get()
        )
    }

    factory<ReminderNotificationContract.HandleScheduledActionUseCase> {
        ReminderNotificationHandleScheduledActionUseCase(
            activityManager = get(),
            courseManager = get(),
            letterSrsManager = get(),
            vocabSrsManager = get(),
            notificationManager = get(),
            appPreferences = get(),
            scheduler = get(),
            analyticsManager = get()
        )
    }

    factory {
        AndroidReminderSettingListItem(
            appPreferences = get(),
            reminderScheduler = get(),
            analyticsManager = get()
        )
    }

    factory(settingItemsQualifier) {
        listOf(
            get<AndroidReminderSettingListItem>()
        )
    }

    backupScreenComponents()

}