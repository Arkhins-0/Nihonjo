package com.arkhins.nihonjo.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableStateFlow
import com.arkhins.nihonjo.core.logger.Logger

/**
 * What the package installer says about the update [AppUpdater] committed.
 * Not exported: only the PendingIntent the session was committed with can
 * reach it.
 *
 * Android may need the user to confirm (it hands over the screen to show),
 * the install may have gone through (this process is about to be replaced),
 * or it failed, and the reason goes to the update dialog through [failure].
 */
class UpdateInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        Logger.d("install status $status: $message")

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    ?: return
                runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { failure.value = "The install screen could not be opened." }
            }

            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> failure.value = failureMessage(status, message)
        }
    }

    private fun failureMessage(status: Int, message: String?): String = when (status) {
        PackageInstaller.STATUS_FAILURE_ABORTED -> "The install was cancelled."
        PackageInstaller.STATUS_FAILURE_BLOCKED -> "Android blocked the install" + (message?.let { ": $it" } ?: ".")
        PackageInstaller.STATUS_FAILURE_STORAGE -> "There is not enough space to install the update."
        PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "This update does not fit this phone."
        PackageInstaller.STATUS_FAILURE_CONFLICT -> "The update is signed with a different key than the installed app."
        else -> message?.takeIf { it.isNotBlank() } ?: "The update could not be installed."
    }

    companion object {
        const val ACTION = "com.arkhins.nihonjo.UPDATE_INSTALL_STATUS"

        /** The latest install failure, waiting for the update dialog to show it. */
        val failure = MutableStateFlow<String?>(null)
    }

}
