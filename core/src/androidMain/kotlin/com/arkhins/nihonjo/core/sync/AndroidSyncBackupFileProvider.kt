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

}