package com.arkhins.nihonjo.presentation.common.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** The channel comes from the package name: com.arkhins.nihonjo, .beta or .alpha (see app/build.gradle.kts). */
@Composable
actual fun currentAppIconChannel(): AppIconChannel {
    val packageName = LocalContext.current.packageName
    return remember(packageName) {
        when {
            packageName.endsWith(".alpha") -> AppIconChannel.Alpha
            packageName.endsWith(".beta") -> AppIconChannel.Beta
            else -> AppIconChannel.Stable
        }
    }
}
