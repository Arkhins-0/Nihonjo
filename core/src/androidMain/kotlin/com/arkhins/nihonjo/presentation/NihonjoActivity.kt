package com.arkhins.nihonjo.presentation

import android.content.Intent
import android.graphics.Color
import com.arkhins.nihonjo.core.sync.DailySyncWorker
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import org.koin.android.ext.android.inject
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.theme_manager.ThemeManager
import com.arkhins.nihonjo.presentation.screen.main.features.DeepLinkHandler

open class NihonjoActivity : AppCompatActivity() {

    private val deepLinkHandler by inject<DeepLinkHandler>()
    private val themeManager by inject<ThemeManager>()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        themeManager.invalidate()
        DailySyncWorker.schedule(applicationContext)

        Logger.d("intentData[${intent.dataString}]")
        intent.dataString?.let { deepLinkHandler.notifyDeepLink(it) }

        setContent {
            // The theme changes without restarting the screen (configChanges in the manifest),
            // so the status and navigation bar icons follow the app's theme here.
            val dark = themeManager.isDarkTheme
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LightScrim, DarkScrim) { dark }
                )
            }
            NihonjoApp(
                windowSizeClass = calculateWindowSizeClass(this),
                deepLinkHandler = deepLinkHandler,
                overlay = { AppOverlay() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Logger.d("intentData[${intent.dataString}]")
        intent.dataString?.let { deepLinkHandler.notifyDeepLink(it) }
    }

    /** Drawn above the app inside its theme; flavors use it for app-wide dialogs. */
    @Composable
    protected open fun AppOverlay() = Unit

    private companion object {
        // The scrims enableEdgeToEdge uses by default behind three-button navigation.
        val LightScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }

}