package com.arkhins.nihonjo.ios

import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.context.startKoin
import org.koin.dsl.module
import com.arkhins.nihonjo.PlatformFeature
import com.arkhins.nihonjo.core.backup.BackupArchiveHandler
import com.arkhins.nihonjo.core.japanese.JapaneseUtils
import com.arkhins.nihonjo.core.logger.NativeLogger
import com.arkhins.nihonjo.core.tts.KanaTtsManager
import com.arkhins.nihonjo.core.tts.KanaVoiceData
import com.arkhins.nihonjo.di.appModules
import com.arkhins.nihonjo.presentation.screen.main.features.DeepLinkHandler
import kotlin.experimental.ExperimentalNativeApi

@OptIn(ExperimentalResourceApi::class, ExperimentalNativeApi::class)
class IosKotlinApplication(
    logger: NativeLogger,
    japaneseUtils: JapaneseUtils,
    kanaTtsManagerProvider: (KanaVoiceData) -> KanaTtsManager,
    backupArchiveHandlerProvider: () -> BaseIosBackupArchiveHandler
) : KoinComponent {

    private val deepLinkHandler: DeepLinkHandler by inject()

    init {

        NativeLogger.instance = logger
        setUnhandledExceptionHook {
            logger.logError(it.message ?: it.stackTraceToString())
            terminateWithUnhandledException(it)
        }

        PlatformFeature.disableSupport()

        JapaneseUtils.init(japaneseUtils)

        val swiftComponentsModule = module {
            single<KanaTtsManager> { kanaTtsManagerProvider(get()) }
            single<BackupArchiveHandler> { backupArchiveHandlerProvider() }
        }

        val koinModules = appModules
            .plus(swiftComponentsModule)

        startKoin { modules(koinModules) }

    }

    fun notifyDeepLink(url: String) {
        deepLinkHandler.notifyDeepLink(url)
    }

}