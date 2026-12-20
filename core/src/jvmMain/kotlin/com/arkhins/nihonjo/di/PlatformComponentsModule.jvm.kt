package com.arkhins.nihonjo.di

import com.arkhins.nihonjo.core.speech.NoPitchRecorder
import com.arkhins.nihonjo.core.speech.NoSpeechListener
import com.arkhins.nihonjo.core.speech.PitchRecorder
import com.arkhins.nihonjo.core.speech.SpeechListener
import com.arkhins.nihonjo.core.getUserDataDirectory
import com.arkhins.nihonjo.core.content.FileContentFileStore
import com.arkhins.nihonjo.core.content.ContentFileStore
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import org.koin.core.module.Module
import org.koin.dsl.module
import com.arkhins.nihonjo.JvmMainBuildConfig
import com.arkhins.nihonjo.core.app_data.AppDataDatabaseProvider
import com.arkhins.nihonjo.core.app_data.JvmAppDataDatabaseProvider
import com.arkhins.nihonjo.core.app_data.DictionaryUpdater
import com.arkhins.nihonjo.core.app_data.NoDictionaryUpdater
import com.arkhins.nihonjo.core.backup.BackupArchiveHandler
import com.arkhins.nihonjo.core.backup.JvmBackupArchiveHandler
import com.arkhins.nihonjo.core.file.JvmPlatformFileHandler
import com.arkhins.nihonjo.core.file.PlatformFileHandler
import com.arkhins.nihonjo.core.getUserPreferencesFile
import com.arkhins.nihonjo.core.logger.LoggerConfiguration
import com.arkhins.nihonjo.core.speech.NoSpeechEngine
import com.arkhins.nihonjo.core.speech.SpeechEngine
import com.arkhins.nihonjo.core.sync.JvmSyncBackupFileProvider
import com.arkhins.nihonjo.core.sync.SyncBackupFileProvider
import com.arkhins.nihonjo.core.tts.JavaKanaTtsManager
import com.arkhins.nihonjo.core.tts.KanaTtsManager
import com.arkhins.nihonjo.core.tts.Neural2BKanaVoiceData
import com.arkhins.nihonjo.core.user_data.JvmUserDataDatabasePlatformHandler
import com.arkhins.nihonjo.core.user_data.database.UserDataDatabaseContract
import com.arkhins.nihonjo.core.user_data.preferences.DefaultUserPreferencesMigrationManager
import com.arkhins.nihonjo.presentation.backupScreenComponents
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.account.JvmAccountScreenContent
import com.arkhins.nihonjo.presentation.screen.main.screen.account.JvmAccountScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.account.JvmAccountScreenViewModel


actual val platformComponentsModule: Module = module {

    factory { LoggerConfiguration(true) }

    factory<KanaTtsManager> {
        JavaKanaTtsManager(
            voiceData = Neural2BKanaVoiceData(
                assetPath = "files/${JvmMainBuildConfig.kanaVoiceAssetName}"
            )
        )
    }

    single<AppDataDatabaseProvider> {
        JvmAppDataDatabaseProvider()
    }

    // Desktop keeps the built-in dictionary.
    single<DictionaryUpdater> { NoDictionaryUpdater }
    single<com.arkhins.nihonjo.core.data.DataUpdater> { com.arkhins.nihonjo.core.data.NoDataUpdater }

    // Desktop has no Japanese voice in this release: play buttons stay hidden, and so does Listening.
    single<SpeechEngine> { NoSpeechEngine }
    single<SpeechListener> { NoSpeechListener }
    single<PitchRecorder> { NoPitchRecorder }

    single<ContentFileStore> { FileContentFileStore(java.io.File(getUserDataDirectory(), "content")) }

    single<SyncBackupFileProvider> {
        JvmSyncBackupFileProvider()
    }

    single<DataStore<*>> {
        PreferenceDataStoreFactory.create(
            migrations = DefaultUserPreferencesMigrationManager.DefaultMigrations,
            produceFile = { getUserPreferencesFile() }
        )
    }

    single<UserDataDatabaseContract.PlatformHandler> {
        JvmUserDataDatabasePlatformHandler(
            migrationProvider = get()
        )
    }

    factory<PlatformFileHandler> {
        JvmPlatformFileHandler()
    }

    factory<BackupArchiveHandler> { JvmBackupArchiveHandler() }

    backupScreenComponents()
    single<AccountScreenContract.Content> { JvmAccountScreenContent }
    multiplatformViewModel<JvmAccountScreenContract.ViewModel> {
        JvmAccountScreenViewModel(
            coroutineScope = it.component1(),
            accountManager = get()
        )
    }

}