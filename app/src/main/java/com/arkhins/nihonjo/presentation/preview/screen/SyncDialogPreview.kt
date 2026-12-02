package com.arkhins.nihonjo.presentation.preview.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.tooling.preview.Preview
import com.arkhins.nihonjo.core.ApiRequestIssue
import com.arkhins.nihonjo.core.sync.SyncDataDiffType
import com.arkhins.nihonjo.presentation.common.theme.AppTheme
import com.arkhins.nihonjo.presentation.screen.main.SyncDialogState
import com.arkhins.nihonjo.presentation.screen.main.features.SyncDialog

@Preview
@Composable
private fun BasePreview(
    state: SyncDialogState = SyncDialogState.Uploading
) {
    AppTheme(false) {
        SyncDialog(
            state = rememberUpdatedState(state),
            cancelSync = { },
            resolveConflict = {},
            navigateToAccount = {}
        )
    }
}

@Preview
@Composable
private fun DownloadPreview() = BasePreview(
    state = SyncDialogState.Downloading
)

@Preview
@Composable
private fun ErrorPreview(
    issue: ApiRequestIssue = ApiRequestIssue.NotAuthenticated
) = BasePreview(
    state = SyncDialogState.Error.Api(
        issue = issue
    )
)

@Preview
@Composable
private fun AccountErrorPreview() = BasePreview(
    state = SyncDialogState.Error.Api(
        issue = ApiRequestIssue.NotAuthenticated
    )
)

@Preview
@Composable
private fun OtherErrorPreview() = BasePreview(
    state = SyncDialogState.Error.Api(
        issue = ApiRequestIssue.Other(Throwable("Other issue occured"))
    )
)


@Preview
@Composable
private fun ConflictRemotePreview() = BasePreview(
    state = SyncDialogState.Conflict(
        diffType = SyncDataDiffType.RemoteNewer,
        remoteDataTime = null,
        lastSyncTime = null
    )
)

@Preview
@Composable
private fun ConflictLocalPreview() = BasePreview(
    state = SyncDialogState.Conflict(
        diffType = SyncDataDiffType.Incompatible,
        remoteDataTime = null,
        lastSyncTime = null
    )
)

@Preview
@Composable
private fun RemoteUnsupportedPreview() = BasePreview(
    state = SyncDialogState.Error.Unsupported
)

