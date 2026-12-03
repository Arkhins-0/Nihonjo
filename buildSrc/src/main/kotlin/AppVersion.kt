object AppVersion {

    const val versionCode = 2

    const val versionName = "1.0.0.1"

    // MSI/DMG packages require exactly 3 numbers, so the desktop build uses 1.0.N for 1.0.0.N.
    // It has to go up with every release, or Windows won't install it over the last one.
    const val desktopAppVersion = "1.0.1"

}
