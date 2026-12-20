object AppVersion {

    const val versionCode = 14

    const val versionName = "1.0.1.10"

    // MSI/DMG packages require exactly 3 numbers, so the desktop build uses 1.A.B for 1.0.A.B
    // (1.0.0.2 was 1.0.2). It has to go up with every release, or Windows won't install it over the last one.
    const val desktopAppVersion = "1.1.10"

}
