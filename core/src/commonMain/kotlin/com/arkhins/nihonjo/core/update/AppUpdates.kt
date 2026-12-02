package com.arkhins.nihonjo.core.update

/** What a check the user asked for found. */
enum class UpdateCheckResult {
    /** A newer version is out; the platform's update sheet opens. */
    UpdateAvailable,
    UpToDate,
    Failed,
    /** This build doesn't update itself (test builds). */
    Disabled
}

/** Checks for a newer release now, at the user's request. */
interface AppUpdateChecker {
    fun checkNow(onResult: (UpdateCheckResult) -> Unit)
}

/**
 * The checker of the running app, if it has one. The Android activity that owns the
 * in-app updater sets it; desktop and iOS have none, and send people to the downloads page.
 */
object AppUpdates {
    var checker: AppUpdateChecker? = null
}
