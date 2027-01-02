object AppVersion {

    const val versionCode = 21

    const val versionName = "1.1.0.0"

    // MSI/DMG packages require exactly 3 numbers, so the desktop build used 1.A.B for 1.0.A.B
    // (1.0.0.2 was 1.0.2, 1.0.2.5 was 1.2.5). It has to go up with every release, or Windows won't
    // install it over the last one, so 1.1.0.0 is 1.10.0: above every 1.2.x that shipped.
    const val desktopAppVersion = "1.10.0"

}
