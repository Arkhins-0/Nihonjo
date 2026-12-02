package com.arkhins.nihonjo.application

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.loadKoinModules
import org.koin.core.context.startKoin
import com.arkhins.nihonjo.di.appComponentsModule
import com.arkhins.nihonjo.di.appModules
import com.arkhins.nihonjo.androidModule

class KanjiApplication : Application() {

    companion object {
        private val modules = appModules + androidModule + appComponentsModule
    }

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@KanjiApplication)
            loadKoinModules(modules)
        }
    }

}