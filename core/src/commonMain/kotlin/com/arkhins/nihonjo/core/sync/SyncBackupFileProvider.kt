package com.arkhins.nihonjo.core.sync

import com.arkhins.nihonjo.core.file.PlatformFile

interface SyncBackupFileProvider {
    operator fun invoke(): PlatformFile
}