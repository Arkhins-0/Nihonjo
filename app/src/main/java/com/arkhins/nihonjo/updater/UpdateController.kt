package com.arkhins.nihonjo.updater

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.update.AppUpdateChecker
import com.arkhins.nihonjo.core.update.UpdateCheckResult
import java.io.File
import java.io.IOException

sealed interface UpdateStage {
    data object Idle : UpdateStage
    /** [fraction] from 0f to 1f, or below 0 when the size is unknown. */
    data class Downloading(val fraction: Float) : UpdateStage
    data object NeedsPermission : UpdateStage
    data object Installing : UpdateStage
    data class Failed(val message: String) : UpdateStage
}

/**
 * The update flow behind [UpdateDialog]: check GitHub, download, ask for
 * the install permission when needed, install. Lives as long as the
 * activity, whose [scope] it runs in.
 */
class UpdateController(
    context: Context,
    private val scope: CoroutineScope
) : AppUpdateChecker {

    private val updater = AppUpdater(context.applicationContext)
    private var downloaded: File? = null

    /** The newer release on offer, or null when there is nothing to show. */
    var info: UpdateInfo? by mutableStateOf(null)
        private set

    var stage: UpdateStage by mutableStateOf(UpdateStage.Idle)
        private set

    /** Hidden while a download carries on in the background; it installs when done. */
    var hidden: Boolean by mutableStateOf(false)
        private set

    init {
        scope.launch {
            UpdateInstallReceiver.failure.filterNotNull().collect { message ->
                if (info != null) {
                    stage = UpdateStage.Failed(message)
                    hidden = false
                }
                UpdateInstallReceiver.failure.value = null
            }
        }
    }

    fun check() {
        if (!updater.isEnabled) return
        scope.launch {
            val latest = try {
                GitHubReleases.latest()
            } catch (e: IOException) {
                Logger.d("update check failed: ${e.message}")
                null
            } ?: return@launch
            if (!isNewerVersion(latest.version, updater.currentVersion)) return@launch
            if (latest.version == updater.skipped) return@launch
            info = latest
        }
    }

    /**
     * A check the user asked for (long press on the app icon in You): unlike [check] it
     * also offers a version that was skipped, and reports when there is nothing new.
     */
    override fun checkNow(onResult: (UpdateCheckResult) -> Unit) {
        if (!updater.isEnabled) return onResult(UpdateCheckResult.Disabled)
        scope.launch {
            val latest = try {
                GitHubReleases.latest()
            } catch (e: IOException) {
                Logger.d("update check failed: ${e.message}")
                return@launch onResult(UpdateCheckResult.Failed)
            }
            if (latest == null || !isNewerVersion(latest.version, updater.currentVersion)) {
                return@launch onResult(UpdateCheckResult.UpToDate)
            }
            info = latest
            hidden = false
            onResult(UpdateCheckResult.UpdateAvailable)
        }
    }

    fun update() {
        val release = info ?: return
        val url = release.apkFor(Build.SUPPORTED_ABIS) ?: return
        if (stage is UpdateStage.Downloading) return
        stage = UpdateStage.Downloading(0f)
        scope.launch {
            try {
                downloaded = updater.download(url, release.sha256[url]) {
                    stage = UpdateStage.Downloading(it)
                }
                install()
            } catch (e: IOException) {
                stage = UpdateStage.Failed(e.message ?: "The update could not be downloaded.")
                hidden = false
            }
        }
    }

    fun install() {
        val file = downloaded ?: return update()
        if (!updater.canInstall()) {
            stage = UpdateStage.NeedsPermission
            hidden = false
            return
        }
        stage = UpdateStage.Installing
        scope.launch {
            runCatching { updater.install(file) }
                .onFailure { stage = UpdateStage.Failed(it.message ?: "The installer could not be opened.") }
        }
    }

    fun openInstallSettings() = updater.openInstallSettings()

    /** Back from the settings screen: carry on once the permission was granted. */
    fun onResume() {
        if (stage == UpdateStage.NeedsPermission && updater.canInstall()) install()
    }

    fun skip() {
        info?.let { updater.skipped = it.version }
        close()
    }

    fun dismiss() {
        if (stage is UpdateStage.Downloading) hidden = true else close()
    }

    private fun close() {
        info = null
        stage = UpdateStage.Idle
        hidden = false
    }

}
