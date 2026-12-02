package com.arkhins.nihonjo.presentation.screen.main.screen.backup

import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import com.arkhins.nihonjo.core.file.PlatformFile


sealed interface FilePickResult {
    data class Picked(val file: PlatformFile) : FilePickResult
    object Canceled : FilePickResult
}

/** Progress files are zip archives saved with Nihonjo's own extension. */
const val BackupFileExtension = "nihonjo"

/** Saved as plain binary so the system keeps the .nihonjo name instead of adding .zip. */
const val BackupMimeType = "application/octet-stream"

/** Import accepts any file: phones rarely know the .nihonjo type, and older .zip backups still work. */
val BackupImportMimeTypes = arrayOf("*/*")

fun getDefaultBackupFileName(): String {
    val currentTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        .run { "$year-${monthNumber.toString().padStart(2, '0')}-${dayOfMonth.toString().padStart(2, '0')}" }
    return "nihonjo-progress-$currentTime.$BackupFileExtension"
}
