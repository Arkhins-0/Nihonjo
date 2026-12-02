package com.arkhins.nihonjo.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleInitializer
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.startup.Initializer
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.logger.Logger

/**
 * Redraws the home-screen widget each time the app goes to the background, so what was
 * just studied is already crossed off. Besides this the widget refreshes itself hourly.
 *
 * Runs from the core library's manifest through AndroidX Startup, so the app module needs
 * no changes. Only the observer is set up here; the widget reads its data later, after the
 * Application has started Koin.
 */
class TodayWidgetInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        val appContext = context.applicationContext
        val owner = ProcessLifecycleOwner.get()
        owner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                owner.lifecycleScope.launch {
                    runCatching { TodayWidget().updateAll(appContext) }
                        .onFailure { Logger.d("Today widget refresh failed: $it") }
                }
            }
        })
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(ProcessLifecycleInitializer::class.java)

}
