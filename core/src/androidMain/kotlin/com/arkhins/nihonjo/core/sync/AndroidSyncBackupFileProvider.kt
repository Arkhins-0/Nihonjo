package com.arkhins.nihonjo.core.sync

import android.content.Context
import androidx.core.net.toUri
import com.arkhins.nihonjo.core.file.PlatformFile
import java.io.File

class AndroidSyncBackupFileProvider(
    private val context: Context
) : SyncBackupFileProvider {

    override fun invoke(): PlatformFile = PlatformFile(
        File(context.cacheDir, "sync_backup.zip").toUri()
    )

    // In the files folder, not the cache: Android may empty the cache at any time.
    override fun mergeSafetyCopy(): PlatformFile = PlatformFile(
        File(context.filesDir, "sync_merge_safety.zip").toUri()
    )

}