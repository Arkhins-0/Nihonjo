package com.arkhins.nihonjo.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.theme_manager.ThemeManager
import com.arkhins.nihonjo.presentation.common.theme.AppTheme
import com.arkhins.nihonjo.presentation.common.ui.Orientation
import com.arkhins.nihonjo.presentation.screen.main.MainScreen
import com.arkhins.nihonjo.presentation.screen.main.features.DeepLinkHandler

@Composable
fun NihonjoApp(
    windowSizeClass: WindowSizeClass,
    deepLinkHandler: DeepLinkHandler = koinInject(),
    themeManager: ThemeManager = koinInject(),
    /**
     * Set on desktop: the app keeps the phone layout (bottom tabs, one column) at most this wide,
     * centred in the window, so it looks the same as on Android however wide the window is.
     */
    phoneWidth: Dp? = null,
    overlay: @Composable () -> Unit = {}
) {

    val orientation = when {
        phoneWidth != null -> Orientation.Portrait
        windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded -> Orientation.Landscape
        else -> Orientation.Portrait
    }

    AppTheme(
        useDarkTheme = themeManager.isDarkTheme,
        useAmoledTheme = themeManager.isAmoledTheme,
        orientation = orientation,
        useSystemFont = themeManager.useSystemFont.value,
        accent = themeManager.accent.value
    ) {
        Surface {
            if (phoneWidth != null) {
                Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = phoneWidth).fillMaxHeight()) {
                        MainScreen(deepLinkHandler)
                        overlay()
                    }
                }
            } else {
                Box(
                    modifier = Modifier.safeDrawingPadding()
                ) {
                    MainScreen(deepLinkHandler)
                    overlay()
                }
            }
        }
    }

}
