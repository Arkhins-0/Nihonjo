package com.arkhins.nihonjo.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
    overlay: @Composable () -> Unit = {}
) {

    val orientation = when (windowSizeClass.widthSizeClass) {
        WindowWidthSizeClass.Expanded -> Orientation.Landscape
        else -> Orientation.Portrait
    }

    AppTheme(
        useDarkTheme = themeManager.isDarkTheme,
        useAmoledTheme = themeManager.isAmoledTheme,
        orientation = orientation,
        useSystemFont = themeManager.useSystemFont.value
    ) {
        Surface {
            Box(
                modifier = Modifier.safeDrawingPadding()
            ) {
                MainScreen(deepLinkHandler)
                overlay()
            }
        }
    }

}
