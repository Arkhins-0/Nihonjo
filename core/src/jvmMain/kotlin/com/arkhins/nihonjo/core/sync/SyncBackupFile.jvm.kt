package com.arkhins.nihonjo.core.sync

import com.arkhins.nihonjo.core.file.PlatformFile
import com.arkhins.nihonjo.core.getUserDataDirectory
import java.io.File

class JvmSyncBackupFileProvider : SyncBackupFileProvider {
    override fun invoke() = PlatformFile(
        javaFile = File(getUserDataDirectory(), "sync_backup.zip")
    )

    override fun mergeSafetyCopy() = PlatformFile(
        javaFile = File(getUserDataDirectory(), "sync_merge_safety.zip")
    )
}