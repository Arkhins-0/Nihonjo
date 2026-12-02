package com.arkhins.nihonjo.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import org.koin.core.module.Module
import com.arkhins.nihonjo.core.analytics.AnalyticsManager
import com.arkhins.nihonjo.core.backup.BackupManager
import com.arkhins.nihonjo.core.file.PlatformFile
import com.arkhins.nihonjo.core.toLocalDateTime
import com.arkhins.nihonjo.core.user_data.db.UserDataDatabase
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.backup.BackupScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.backup.BackupScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.backup.BackupScreenUI
import com.arkhins.nihonjo.presentation.screen.main.screen.backup.FilePickResult
import com.arkhins.nihonjo.presentation.screen.main.screen.backup.getDefaultBackupFileName
import java.io.File
import javax.swing.JFileChooser
import com.arkhins.nihonjo.presentation.screen.main.screen.backup.BackupFileExtension
import javax.swing.JFrame
import javax.swing.filechooser.FileFilter

fun Module.backupScreenComponents() {

    single<BackupScreenContract.Content> { JvmBackupScreenContent }

    multiplatformViewModel {
        JvmBackupScreenViewModel(
            viewModelScope = it.component1(),
            backupManager = get(),
            analyticsManager = get()
        )
    }

}

object JvmBackupScreenContent : BackupScreenContract.Content {

    @Composable
    override fun invoke(navigationState: MainNavigationState) {

        val viewModel = getMultiplatformViewModel<JvmBackupScreenViewModel>()

        val filePicker = rememberBackupFilePicker(
            onFileCreateCallback = {
                if (it is FilePickResult.Picked) viewModel.createBackup(it.file)
            },
            onFileSelectCallback = {
                if (it is FilePickResult.Picked) viewModel.readBackupInfo(it.file)
            }
        )

        BackupScreenUI(
            state = viewModel.state.collectAsState(),
            onUpButtonClick = { navigationState.navigateBack() },
            createBackup = { filePicker.startCreateFileFlow() },
            readBackup = { filePicker.startSelectFileFlow() },
            restoreFromBackup = { viewModel.restoreFromBackup() }
        )

    }

    @Composable
    private fun rememberBackupFilePicker(
        onFileCreateCallback: ((FilePickResult) -> Unit)?,
        onFileSelectCallback: ((FilePickResult) -> Unit)?
    ): SwingBackupFilePicker {
        return remember { SwingBackupFilePicker(onFileCreateCallback, onFileSelectCallback) }
    }

}

class JvmBackupScreenViewModel(
    private val viewModelScope: CoroutineScope,
    private val backupManager: BackupManager,
    private val analyticsManager: AnalyticsManager
) {

    companion object {
        private const val UNKNOWN_ERROR_MESSAGE = "Unknown error"
    }

    private val screenStateFlow = MutableStateFlow<ScreenState>(ScreenState.Idle)
    val state: StateFlow<ScreenState> = screenStateFlow

    fun createBackup(file: PlatformFile) {
        screenStateFlow.value = ScreenState.UninterruptibleLoading

        viewModelScope.launch {

            screenStateFlow.value = runCatching {
                backupManager.backupTo(file)
                analyticsManager.sendEvent("backup_created")
                ScreenState.ActionCompleted
            }.getOrElse {
                analyticsManager.sendEvent("backup_create_failed") {
                    put("message", it.message ?: UNKNOWN_ERROR_MESSAGE)
                }
                ScreenState.Error(it.message)
            }
        }
    }

    fun readBackupInfo(file: PlatformFile) {
        screenStateFlow.value = ScreenState.Loading

        viewModelScope.launch {
            screenStateFlow.value = runCatching {
                val backupInfo = backupManager.readInfoFrom(file)

                val currentDbVersion = UserDataDatabase.Schema.version
                if (backupInfo.databaseVersion > currentDbVersion)
                    throw IllegalStateException("Can't import database with newer schema (${backupInfo.databaseVersion}) than current ($currentDbVersion)")

                ScreenState.RestoreConfirmation(
                    file = file,
                    currentDbVersion = currentDbVersion,
                    backupDbVersion = backupInfo.databaseVersion,
                    backupCreateTimestamp = Instant
                        .fromEpochMilliseconds(backupInfo.backupCreateTimestamp)
                        .toLocalDateTime()
                )
            }.getOrElse {
                ScreenState.Error(it.message)
            }
        }
    }

    fun restoreFromBackup() {
        val currentScreenState = screenStateFlow.value as? ScreenState.RestoreConfirmation
            ?: return

        screenStateFlow.value = ScreenState.UninterruptibleLoading
        viewModelScope.launch {
            screenStateFlow.value = runCatching {
                backupManager.restoreFrom(currentScreenState.file)
                analyticsManager.sendEvent("restore_completed")
                ScreenState.ActionCompleted
            }.getOrElse {
                analyticsManager.sendEvent("restore_failed") {
                    put("message", it.message ?: UNKNOWN_ERROR_MESSAGE)
                }
                ScreenState.Error(it.message)
            }
        }
    }

}

private class SwingBackupFilePicker(
    private val onFileCreateCallback: ((FilePickResult) -> Unit)?,
    private val onFileSelectCallback: ((FilePickResult) -> Unit)?
) {

    fun startCreateFileFlow() {
        val frame = JFrame()
        val fileChooser = JFileChooser()
        fileChooser.fileFilter = SwingBackupFileFilter
        fileChooser.selectedFile = File(getDefaultBackupFileName())
        val resultValue = fileChooser.showSaveDialog(frame)

        val result = if (resultValue == JFileChooser.APPROVE_OPTION) {
            // Keep the .nihonjo extension even when it was typed over.
            val chosen = fileChooser.selectedFile
            val file = if (chosen.name.endsWith(".$BackupFileExtension")) chosen
            else File(chosen.parentFile, "${chosen.name}.$BackupFileExtension")
            FilePickResult.Picked(PlatformFile(file))
        } else FilePickResult.Canceled

        onFileCreateCallback!!.invoke(result)
    }

    fun startSelectFileFlow() {
        val frame = JFrame()
        val fileChooser = JFileChooser()
        fileChooser.fileFilter = SwingBackupFileFilter
        val resultValue = fileChooser.showOpenDialog(frame)

        val result = if (resultValue == JFileChooser.APPROVE_OPTION) {
            FilePickResult.Picked(PlatformFile(fileChooser.selectedFile))
        } else FilePickResult.Canceled

        onFileSelectCallback!!.invoke(result)
    }

}

private object SwingBackupFileFilter : FileFilter() {
    override fun accept(file: File): Boolean {
        return file.isDirectory || file.path.endsWith(".$BackupFileExtension") || file.path.endsWith(".zip")
    }

    override fun getDescription(): String {
        return "Nihonjo progress (.$BackupFileExtension)"
    }
}
