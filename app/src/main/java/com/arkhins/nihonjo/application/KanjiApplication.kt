package com.arkhins.nihonjo.application

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.loadKoinModules
import org.koin.core.context.startKoin
import com.arkhins.nihonjo.di.appComponentsModule
import com.arkhins.nihonjo.di.appModules
import com.arkhins.nihonjo.androidModule
import com.arkhins.nihonjo.core.update.AppChannel
import java.io.File

class KanjiApplication : Application() {

    companion object {
        private val modules = appModules + androidModule + appComponentsModule
    }

    override fun onCreate() {
        super.onCreate()
        // The alpha and the beta show a mark after their version (1.0.1.2-α, 1.0.1.2-β).
        AppChannel.current = AppChannel.fromPackageName(packageName)
        startKoin {
            androidContext(this@KanjiApplication)
            loadKoinModules(modules)
        }
        deleteListeningPacks()
    }

    /**
     * Frees the space of the recorded VOICEVOX packs earlier versions downloaded, 17 to 40 MB a
     * level, now that listening uses the phone's own voices. They were kept in the "listening"
     * folder of the app's no-backup files. Done off the main thread; once the folder is gone,
     * each start only finds it missing.
     */
    private fun deleteListeningPacks() {
        val folder = File(noBackupFilesDir, "listening")
        Thread {
            if (folder.exists()) runCatching { folder.deleteRecursively() }
        }.start()
    }

}