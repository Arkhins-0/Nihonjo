package com.arkhins.nihonjo.updater

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.arkhins.nihonjo.core.logger.Logger
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Updates the app without leaving it: download the release APK and install
 * it through [PackageInstaller], the way an app store does.
 *
 * The user must first allow this app to install others ([canInstall],
 * [openInstallSettings]). The first self-update still shows Android's
 * confirmation screen, since the browser that installed the app is the
 * installer of record; from then on, on Android 12+, updates install
 * without it. Android refuses any APK not signed with the same key as the
 * installed app, and the download is checked against the release's
 * SHA256SUMS when it has one. What the installer says arrives at
 * [UpdateInstallReceiver].
 */
class AppUpdater(private val context: Context) {

    private val prefs = context.getSharedPreferences("app_updates", Context.MODE_PRIVATE)

    val currentVersion: String
        get() = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    /** The installed build number (versionCode), so a re-release of the same version name is still offered. */
    val currentVersionCode: Long
        get() {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
            else @Suppress("DEPRECATION") info.versionCode.toLong()
        }

    /**
     * The stable and beta apps update themselves; alpha (debug) builds don't check.
     * Each is its own package, so each follows its own releases (see [isBeta]).
     */
    val isEnabled: Boolean
        get() = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0

    /** The beta app (.beta) follows the beta pre-releases, not the stable releases. */
    val isBeta: Boolean
        get() = context.packageName.endsWith(".beta")

    /** One file, replaced by each download. The path is mirrored in res/xml/update_file_paths.xml. */
    private fun target(): File = File(File(context.cacheDir, "updates").apply { mkdirs() }, "update.apk")

    /**
     * Download [url], reporting progress from 0f to 1f, or -1f when the
     * server doesn't say how long the file is. With [expectedSha256] a
     * damaged download is thrown away instead of handed to the installer.
     */
    suspend fun download(
        url: String,
        expectedSha256: String?,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val connection = try {
            (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 120_000
                setRequestProperty("User-Agent", "Nihonjo-Android")
            }.also { it.connect() }
        } catch (e: IOException) {
            throw IOException("No connection. Please try again.", e)
        }

        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("The update could not be downloaded ($code).")

            val file = target()
            val total = connection.contentLengthLong
            var reported = -1
            // Hashed as it streams in, so checking costs no second read of the file.
            val digest = MessageDigest.getInstance("SHA-256")
            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        written += read
                        // Whole percents only, so the progress bar isn't recomposed every 64 KB.
                        if (total > 0) {
                            val percent = (written * 100 / total).toInt()
                            if (percent != reported) {
                                reported = percent
                                onProgress(percent / 100f)
                            }
                        } else if (reported == -1) {
                            reported = 0
                            onProgress(-1f)
                        }
                    }
                }
            }

            if (file.length() == 0L) throw IOException("The update came back empty.")
            if (expectedSha256 != null) {
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(expectedSha256, ignoreCase = true)) {
                    Logger.d("update APK checksum mismatch: expected $expectedSha256, got $actual")
                    file.delete()
                    throw IOException("The download was damaged. Try again.")
                }
            }
            file
        } finally {
            connection.disconnect()
        }
    }

    /** Whether Android will let this app start an install at all. */
    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    /** The system screen that grants that permission. */
    fun openInstallSettings() {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /**
     * Hand the downloaded APK to Android. If a [PackageInstaller] session
     * can't even be started, the system's own install screen is used instead.
     */
    suspend fun install(file: File) = withContext(Dispatchers.IO) {
        try {
            installWithSession(file)
        } catch (e: Exception) {
            Logger.d("package installer session failed, opening the system installer: $e")
            installWithSystemScreen(file)
        }
    }

    private fun installWithSession(file: File) {
        val installer = context.packageManager.packageInstaller
        // A session left over from an earlier try would linger for days, and open sessions are capped.
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }

        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Skip the confirmation where Android allows it: an update of an app this installer installed.
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                // Become the app's updater of record, so the next update from here is the quiet kind.
                setRequestUpdateOwnership(true)
            }
        }

        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                session.openWrite("update.apk", 0, file.length()).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                session.commit(resultIntent().intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(sessionId) }
            throw e
        }
    }

    /** Mutable on Android 12+ since the installer fills in the status; the receiver is not exported. */
    private fun resultIntent(): PendingIntent {
        val intent = Intent(context, UpdateInstallReceiver::class.java)
            .setAction(UpdateInstallReceiver.ACTION)
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags = flags or PendingIntent.FLAG_MUTABLE
        return PendingIntent.getBroadcast(context, 0, intent, flags)
    }

    private fun installWithSystemScreen(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

}
