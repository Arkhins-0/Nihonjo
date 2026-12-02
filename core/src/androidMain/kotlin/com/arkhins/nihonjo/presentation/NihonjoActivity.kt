package com.arkhins.nihonjo.presentation

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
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

        Logger.d("intentData[${intent.dataString}]")
        intent.dataString?.let { deepLinkHandler.notifyDeepLink(it) }

        setContent {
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

}