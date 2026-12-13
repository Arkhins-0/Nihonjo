package com.arkhins.nihonjo.desktopApp

import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.jetbrains.compose.resources.painterResource
import org.koin.core.context.loadKoinModules
import org.koin.core.context.startKoin
import com.arkhins.nihonjo.di.appModules
import com.arkhins.nihonjo.presentation.NihonjoApp
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
fun main(args: Array<String>) = application {

    val koinModuleList = appModules
    startKoin { loadKoinModules(koinModuleList) }

    // Phone-shaped, like the Android app; the user can resize from there.
    val windowState = rememberWindowState(
        size = DpSize(440.dp, 840.dp),
        position = WindowPosition(Alignment.Center)
    )

    Window(
        onCloseRequest = { exitApplication() },
        state = windowState,
        title = resolveString { appName },
        icon = painterResource(Res.drawable.windowIcon)
    ) {

        // Below this the pages stop fitting even in their phone layout.
        window.minimumSize = java.awt.Dimension(360, 560)

        // The same look as the Android app: its phone layout, however wide the window gets.
        NihonjoApp(
            windowSizeClass = calculateWindowSizeClass(),
            phoneWidth = 480.dp
        )

    }

}
