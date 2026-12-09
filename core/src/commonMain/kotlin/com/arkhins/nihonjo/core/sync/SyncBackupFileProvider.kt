package com.arkhins.nihonjo.core.sync

import com.arkhins.nihonjo.core.file.PlatformFile

interface SyncBackupFileProvider {
    operator fun invoke(): PlatformFile

    /** This device's data, kept while "Keep both" merges it into the account's copy. */
    fun mergeSafetyCopy(): PlatformFile
}