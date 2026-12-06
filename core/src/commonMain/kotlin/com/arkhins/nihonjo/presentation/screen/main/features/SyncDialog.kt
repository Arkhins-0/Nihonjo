package com.arkhins.nihonjo.presentation.screen.main.features

import com.arkhins.nihonjo.presentation.common.editorial.SoftNote
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.ApiRequestIssue
import com.arkhins.nihonjo.core.sync.SyncConflictResolveStrategy
import com.arkhins.nihonjo.core.sync.SyncDataDiffType
import com.arkhins.nihonjo.presentation.common.InvertedButton
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.KanjiTile
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.screen.main.SyncDialogState

/** What the sync sheet shows: a kanji for the situation, a title, a line under it and its actions. */
private class SyncSheetContent(
    val glyph: String,
    val title: String,
    val message: String,
    val loading: Boolean = false,
    val primary: Pair<String, () -> Unit>? = null,
    val secondary: Pair<String, () -> Unit>? = null,
    val closeLabel: String
)

/**
 * Sync progress and problems in a pull-up sheet, like the rest of the app's sheets.
 * Drag it down or tap outside to close it (and cancel the sync), except while uploading
 * or downloading: a transfer can't be stopped halfway, so the sheet stays until it ends.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncDialog(
    state: State<SyncDialogState>,
    cancelSync: () -> Unit,
    resolveConflict: (SyncConflictResolveStrategy) -> Unit,
    navigateToAccount: () -> Unit
) {

    val strings = resolveString { syncDialog }
    val signIn = resolveString { account.signInButton }
    val upload = strings.buttonUpload to { resolveConflict(SyncConflictResolveStrategy.UploadLocal) }
    val download = strings.buttonDownload to { resolveConflict(SyncConflictResolveStrategy.DownloadRemote) }

    // Problems are red; a transfer or a choice is the sync teal.
    val isError = state.value is SyncDialogState.Error
    val tint = if (isError) StudyTint.Kanji else StudyTint.Skill

    val content: SyncSheetContent = when (val current = state.value) {
        SyncDialogState.Hidden -> return

        SyncDialogState.Uploading -> SyncSheetContent(
            glyph = "送",
            title = strings.uploadingMessage.trimEnd('.'),
            message = "Copying your progress to your account. Keep the app open, this takes a moment.",
            loading = true,
            closeLabel = strings.buttonCancel
        )

        SyncDialogState.Downloading -> SyncSheetContent(
            glyph = "受",
            title = strings.downloadingMessage.trimEnd('.'),
            message = "Bringing your progress from your account to this device. Keep the app open, this takes a moment.",
            loading = true,
            closeLabel = strings.buttonCancel
        )

        is SyncDialogState.Conflict -> when (current.diffType) {
            SyncDataDiffType.Incompatible -> SyncSheetContent(
                glyph = "比",
                title = strings.conflictIncompatibleTitle,
                message = strings.conflictIncompatibleMessage,
                primary = download,
                secondary = upload,
                closeLabel = strings.buttonCancel
            )

            else -> SyncSheetContent(
                glyph = "新",
                title = strings.conflictRemoteNewerTitle,
                message = strings.conflictRemoteNewerMessage,
                primary = download,
                closeLabel = strings.buttonCancel
            )
        }

        is SyncDialogState.Error.Api -> when (val issue = current.issue) {
            ApiRequestIssue.NoConnection -> SyncSheetContent(
                glyph = "圏",
                title = strings.errorNoNetworkTitle,
                message = strings.errorNoNetworkMessage,
                closeLabel = "Close"
            )

            // Signed out on the server's side: the session ran out or the account was deleted.
            ApiRequestIssue.NotAuthenticated -> SyncSheetContent(
                glyph = "人",
                title = strings.errorNotAuthenticatedTitle,
                message = strings.errorNotAuthenticatedMessage,
                primary = signIn to navigateToAccount,
                closeLabel = "Not now"
            )

            is ApiRequestIssue.Other -> SyncSheetContent(
                glyph = "誤",
                title = strings.errorUnexpectedErrorTitle,
                message = issue.throwable.message ?: strings.errorUnexpectedErrorMessage,
                closeLabel = "Close"
            )
        }

        is SyncDialogState.Error.Unsupported -> SyncSheetContent(
            glyph = "版",
            title = strings.errorUnsupportedDataTitle,
            message = strings.errorUnsupportedDataMessage,
            primary = upload,
            closeLabel = strings.buttonCancel
        )
    }

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        // A transfer in progress can't be stopped: half a download would leave the data half-replaced.
        confirmValueChange = { it != SheetValue.Hidden || !content.loading }
    )

    ModalBottomSheet(
        onDismissRequest = { if (!content.loading) cancelSync() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary, width = 32.dp, height = 4.dp)
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = EditorialMargin).padding(top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                KanjiTile(content.glyph, TileState.Done, 60)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "SYNC  同期",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = tint.color
                    )
                    Text(
                        text = content.title,
                        fontSize = 24.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            SoftNote(content.message, tint)

            if (content.loading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = tint.color,
                    trackColor = tint.soft,
                    strokeCap = StrokeCap.Round
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content.primary?.let { (label, action) ->
                    InvertedButton(onClick = action, modifier = Modifier.fillMaxWidth()) { Text(label) }
                }
                content.secondary?.let { (label, action) ->
                    OutlinedButton(
                        onClick = action,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = CircleShape
                    ) {
                        Text(label, fontWeight = FontWeight.Bold)
                    }
                }
                if (!content.loading) TextButton(
                    onClick = cancelSync,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = CircleShape
                ) {
                    Text(content.closeLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

}
