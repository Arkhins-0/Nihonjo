package com.arkhins.nihonjo.core.update

import com.arkhins.nihonjo.BuildConfig

/**
 * Which app this is: the stable app, the beta or the alpha (test builds from the PC). They sit side by
 * side on a phone, so the version shown in the app carries a mark for the test ones: 1.0.1.2-β, 1.0.1.2-α.
 * The Android app sets it at start from its package name; desktop and iOS are always stable.
 */
enum class AppChannel(val mark: String) {
    Stable(""),
    Beta("-β"),
    Alpha("-α");

    companion object {
        var current: AppChannel = Stable

        /** From the Android package name: com.arkhins.nihonjo(.beta|.alpha). */
        fun fromPackageName(packageName: String): AppChannel = when {
            packageName.endsWith(".alpha") -> Alpha
            packageName.endsWith(".beta") -> Beta
            else -> Stable
        }
    }
}

/** The version as the app shows it: "1.0.1.2", "1.0.1.2-β" or "1.0.1.2-α". */
fun appVersionLabel(): String = BuildConfig.versionName + AppChannel.current.mark
