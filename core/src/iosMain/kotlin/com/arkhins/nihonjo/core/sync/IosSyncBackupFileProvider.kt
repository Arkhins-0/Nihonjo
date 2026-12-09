package com.arkhins.nihonjo.core.sync

import com.arkhins.nihonjo.core.file.PlatformFile
import com.arkhins.nihonjo.core.getPrivateAppDataDirPath

class IosSyncBackupFileProvider : SyncBackupFileProvider {
    override fun invoke(): PlatformFile = PlatformFile(
        getPrivateAppDataDirPath() + "sync_backup.zip"
    )

    override fun mergeSafetyCopy(): PlatformFile = PlatformFile(
        getPrivateAppDataDirPath() + "sync_merge_safety.zip"
    )
}