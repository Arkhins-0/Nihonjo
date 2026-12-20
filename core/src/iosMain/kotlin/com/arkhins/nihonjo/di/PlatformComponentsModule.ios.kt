package com.arkhins.nihonjo.di

import com.arkhins.nihonjo.core.speech.NoPitchRecorder
import com.arkhins.nihonjo.core.speech.NoSpeechListener
import com.arkhins.nihonjo.core.speech.PitchRecorder
import com.arkhins.nihonjo.core.speech.SpeechListener
import com.arkhins.nihonjo.core.content.NoContentFileStore
import com.arkhins.nihonjo.core.content.ContentFileStore
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.darwin.Darwin
import okio.Path.Companion.toPath
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.koin.core.module.Module
import org.koin.dsl.module
import com.arkhins.nihonjo.IosMainBuildConfig
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.IosAppDataDatabaseProvider
import com.arkhins.nihonjo.core.IosUserDataDatabasePlatformHandler
import com.arkhins.nihonjo.core.app_data.AppDataDatabaseProvider
import com.arkhins.nihonjo.core.app_data.DictionaryUpdater
import com.arkhins.nihonjo.core.app_data.NoDictionaryUpdater
import com.arkhins.nihonjo.core.file.IosPlatformFileHandler
import com.arkhins.nihonjo.core.file.PlatformFileHandler
import com.arkhins.nihonjo.core.getPrivateAppDataDirPath
import com.arkhins.nihonjo.core.localFileUriToFilePath
import com.arkhins.nihonjo.core.logger.LoggerConfiguration
import com.arkhins.nihonjo.core.notification.IosReminderScheduler
import com.arkhins.nihonjo.core.speech.IosSpeechEngine
import com.arkhins.nihonjo.core.speech.SpeechEngine
import com.arkhins.nihonjo.core.sync.IosSyncBackupFileProvider
import com.arkhins.nihonjo.core.sync.SyncBackupFileProvider
import com.arkhins.nihonjo.core.tts.KanaVoiceData
import com.arkhins.nihonjo.core.tts.Neural2BKanaVoiceData
import com.arkhins.nihonjo.core.user_data.database.UserDataDatabaseContract
import com.arkhins.nihonjo.core.user_data.preferences.DefaultUserPreferencesMigrationManager
import com.arkhins.nihonjo.presentation.IosAccountScreenContent
import com.arkhins.nihonjo.presentation.addAccountScreenComponents
import com.arkhins.nihonjo.presentation.backupScreenComponents
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.IosReminderSettingListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.settingItemsQualifier

@OptIn(ExperimentalResourceApi::class)
actual val platformComponentsModule: Module = module {

    factory { LoggerConfiguration(true) }

    factory<HttpClientEngineFactory<*>> { Darwin }

    single<AppDataDatabaseProvider> {
        IosAppDataDatabaseProvider()
    }

    // iOS keeps the built-in dictionary for now.
    single<DictionaryUpdater> { NoDictionaryUpdater }
    single<com.arkhins.nihonjo.core.data.DataUpdater> { com.arkhins.nihonjo.core.data.NoDataUpdater }

    single<SpeechEngine> { IosSpeechEngine() }
    single<SpeechListener> { NoSpeechListener }
    single<PitchRecorder> { NoPitchRecorder }

    // iOS keeps the course files built into the app for now.
    single<ContentFileStore> { NoContentFileStore }

    single<SyncBackupFileProvider> {
        IosSyncBackupFileProvider()
    }

    single<DataStore<*>> {
        PreferenceDataStoreFactory.createWithPath(
            migrations = DefaultUserPreferencesMigrationManager.DefaultMigrations,
            produceFile = { (getPrivateAppDataDirPath() + "/preferences.preferences_pb").toPath() }
        )
    }

    single<UserDataDatabaseContract.PlatformHandler> {
        IosUserDataDatabasePlatformHandler(
            migrationProvider = get()
        )
    }

    factory<PlatformFileHandler> {
        IosPlatformFileHandler()
    }

    factory<KanaVoiceData> {
        val voicePath = Res
            .getUri("files/${IosMainBuildConfig.kanaVoiceAssetName}")
            .localFileUriToFilePath()
        Neural2BKanaVoiceData(assetPath = voicePath)
    }

    // Daily study reminder: a repeating local notification, set from You > Preferences.
    single { IosReminderScheduler() }
    factory { IosReminderSettingListItem(appPreferences = get(), scheduler = get()) }
    factory(settingItemsQualifier) {
        listOf(get<IosReminderSettingListItem>())
    }

    single<AccountScreenContract.Content> { IosAccountScreenContent }
    backupScreenComponents()
    addAccountScreenComponents()

}