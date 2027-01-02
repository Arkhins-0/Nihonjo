package com.arkhins.nihonjo.presentation.screen.main.screen.sync

import com.arkhins.nihonjo.presentation.common.editorial.PartCard
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.tintCard
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.PartRow
import com.arkhins.nihonjo.presentation.common.PullUpAlert
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import com.arkhins.nihonjo.presentation.common.editorial.EditorialBackBar
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.datetime.Instant
import kotlinx.datetime.format
import com.arkhins.nihonjo.core.ApiRequestIssue
import com.arkhins.nihonjo.core.format
import com.arkhins.nihonjo.core.sync.SyncState
import com.arkhins.nihonjo.core.toLocalDateTime
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesSyncDataInfo
import com.arkhins.nihonjo.presentation.common.CommonDateTimeFormat
import com.arkhins.nihonjo.presentation.common.InvertedButton
import com.arkhins.nihonjo.presentation.common.ScrollableScreenContainer
import com.arkhins.nihonjo.presentation.common.clickable
import com.arkhins.nihonjo.presentation.common.copyCentered
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.errorColors
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.theme.snapToBiggerContainerCrossfadeTransitionSpec
import com.arkhins.nihonjo.presentation.common.ui.FancyLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.IndicatorCircle
import com.arkhins.nihonjo.presentation.screen.main.screen.sync.SyncScreenContract.ScreenState

@Composable
fun SyncScreenUI(
    state: State<ScreenState>,
    onUpClick: () -> Unit,
    navigateToAccountScreen: () -> Unit,
    sync: () -> Unit,
    deleteState: State<SyncScreenContract.DeleteState>,
    deleteCloudBackup: () -> Unit,
    deleteLocalData: () -> Unit,
    dismissDeleteResult: () -> Unit,
) {

    val strings = resolveString { this.sync }

    ScreenContainer(
        state = state,
        onUpClick = onUpClick,
        loading = { FancyLoading(Modifier.fillMaxSize().wrapContentSize()) },
        guide = { screenState ->

            ScrollableScreenContainer {

                HeroBlock(
                    color = StudyTint.Skill.block,
                    art = "同",
                    modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
                ) {
                    Text(
                        text = strings.guideTitle,
                        fontSize = 26.sp,
                        lineHeight = 31.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = Color.White
                    )
                    Text(
                        text = strings.guideMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                EditorialSection("Two steps", "手順")

                ListGroup {
                    GuideListItem(
                        position = 1,
                        headerText = strings.guideStepAccountTitle,
                        supportText = strings.guideStepAccountMessage,
                        isCompleted = screenState.isSignedIn,
                        onClick = navigateToAccountScreen
                    )
                }

                DeleteDataSection(
                    cloudAvailable = false,
                    deleteState = deleteState.value,
                    deleteCloudBackup = deleteCloudBackup,
                    deleteLocalData = deleteLocalData,
                    dismissResult = dismissDeleteResult
                )

            }

        },
        syncEnabled = { screenState ->
            ScrollableScreenContainer {

                val syncState = screenState.syncState.collectAsState().value
                SyncStatusListItem(syncState, sync)

                if (syncState is SyncState.Error.Api) {
                    SyncErrorListItem(
                        issue = syncState.issue,
                        navigateToAccountScreen = navigateToAccountScreen
                    )
                }

                LocalSyncDataListItem(
                    localData = screenState.localDataState.collectAsState().value
                )

                DeleteDataSection(
                    cloudAvailable = true,
                    deleteState = deleteState.value,
                    deleteCloudBackup = deleteCloudBackup,
                    deleteLocalData = deleteLocalData,
                    dismissResult = dismissDeleteResult
                )

            }
        },
        accountError = {
            ScrollableScreenContainer {
                SyncNote(title = strings.accountErrorMessage, message = null)
            }
        }
    )

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScreenContainer(
    state: State<ScreenState>,
    onUpClick: () -> Unit,
    loading: @Composable () -> Unit,
    guide: @Composable (screenState: ScreenState.Guide) -> Unit,
    syncEnabled: @Composable (screenState: ScreenState.SyncEnabled) -> Unit,
    accountError: @Composable () -> Unit
) {

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().navigationBarsPadding()
    ) {
        EditorialBackBar(onUpClick)
        EditorialHeader(
            title = resolveString { sync.title },
            glyph = "同",
            eyebrow = "Your progress on every device",
            topPadding = 0.dp
        )

        AnimatedContent(
            targetState = state.value,
            modifier = Modifier.weight(1f),
            transitionSpec = snapToBiggerContainerCrossfadeTransitionSpec()
        ) { screenState ->

            when (screenState) {
                ScreenState.Loading -> loading()
                is ScreenState.Guide -> guide(screenState)
                is ScreenState.SyncEnabled -> syncEnabled(screenState)
                ScreenState.AccountError -> accountError()
            }

        }

    }

}

@Composable
private fun GuideListItem(
    position: Int,
    isCompleted: Boolean,
    headerText: String,
    supportText: String,
    onClick: () -> Unit,
) {
    ListRow(
        glyph = if (position == 1) "一" else "二",
        title = headerText,
        detail = supportText.takeIf { it != headerText },
        color = StudyTint.Skill.block,
        state = if (isCompleted) TileState.Done else TileState.Open,
        onClick = onClick
    )
}

/** A problem on the page: a faint red card, flat, with an arrow when tapping it helps. */
@Composable
private fun SyncNote(
    title: String,
    message: String?,
    trailingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 6.dp)
            .tintCard(StudyTint.Kanji.color, RoundedCornerShape(26.dp))
            .then(if (onClick != null) Modifier.clickable(onClick) else Modifier)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlyphTile("注", StudyTint.Kanji.block, 44.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (message != null) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailingIcon != null) Icon(trailingIcon, null, tint = StudyTint.Kanji.color)
    }
}

@Composable
private fun SyncStatusListItem(syncState: SyncState, onSync: () -> Unit) {

    val strings = resolveString { sync }
    val statusMessage: String
    val statusIndicator: @Composable () -> Unit

    when (syncState) {
        SyncState.Refreshing -> {
            statusMessage = strings.statusMessageLoading
            statusIndicator = {}
        }

        is SyncState.Conflict -> {
            statusMessage = strings.statusMessageDataDiffer
            statusIndicator = {}
        }

        is SyncState.TrackingChanges -> {
            val uploadAvailable = syncState.uploadAvailable.collectAsState().value
            when {
                uploadAvailable -> {
                    statusMessage = strings.statusMessageLocalNewer
                    statusIndicator = {
                        IndicatorCircle(
                            MaterialTheme.extraColorScheme.due,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                else -> {
                    statusMessage = strings.statusMessageUpToDate
                    statusIndicator = {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier
                                .size(24.dp)
                                .background(
                                    color = MaterialTheme.extraColorScheme.success,
                                    shape = MaterialTheme.shapes.small
                                ),
                            tint = MaterialTheme.colorScheme.surface
                        )
                    }
                }
            }
        }

        is SyncState.Error.Api -> {
            statusMessage = strings.statusMessageError
            statusIndicator = { IndicatorCircle(MaterialTheme.colorScheme.error) }
        }

        SyncState.Uploading -> {
            statusMessage = strings.statusMessageUploading
            statusIndicator = {}
        }

        SyncState.Downloading -> {
            statusMessage = strings.statusMessageDownloading
            statusIndicator = {}
        }

        SyncState.Merging -> {
            statusMessage = "Joining both copies"
            statusIndicator = {}
        }

        SyncState.Canceled -> {
            statusMessage = strings.statusMessageCanceled
            statusIndicator = { Icon(Icons.Outlined.Stop, null) }
        }
    }

    // The state as the hero of the page, with its action on it.
    HeroBlock(
        color = StudyTint.Skill.block,
        art = "雲",
        modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { BlockEyebrow(strings.statusTitle) }
            CompositionLocalProvider(LocalContentColor provides Color.White) { statusIndicator() }
        }
        Text(
            text = statusMessage,
            fontSize = 28.sp,
            lineHeight = 33.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            color = Color.White,
            modifier = Modifier.padding(top = 8.dp, bottom = 18.dp)
        )
        HeroPill(strings.syncButton, onClick = onSync)
    }
}


@Composable
private fun SyncErrorListItem(
    issue: ApiRequestIssue,
    navigateToAccountScreen: () -> Unit
) {
    val strings = resolveString { sync }

    val title: String
    val message: String
    val trailingIcon: ImageVector?
    val onClick: (() -> Unit)?

    when (issue) {
        ApiRequestIssue.NoConnection -> {
            title = strings.errorNoConnectionTitle
            message = strings.errorNoConnectionMessage
            trailingIcon = null
            onClick = null
        }

        ApiRequestIssue.NotAuthenticated -> {
            title = strings.errorSessionExpiredTitle
            message = strings.errorSessionExpiredMessage
            trailingIcon = Icons.AutoMirrored.Default.KeyboardArrowRight
            onClick = navigateToAccountScreen
        }

        is ApiRequestIssue.Other -> {
            title = strings.errorOtherTitle
            message = issue.throwable.message ?: strings.errorOtherMessageFallback
            trailingIcon = null
            onClick = null
        }
    }

    SyncNote(title = title, message = message, trailingIcon = trailingIcon, onClick = onClick)

}

@Composable
private fun LocalSyncDataListItem(
    localData: PreferencesSyncDataInfo
) {

    val strings = resolveString { sync }

    val formattedTimestamp = localData.dataTimestamp
        ?.let { Instant.fromEpochMilliseconds(it) }
        ?.toLocalDateTime()
        ?.format(CommonDateTimeFormat)
        ?: "-"

    // The full id is long; the first part is enough to tell two copies apart.
    ListGroup(Modifier.padding(vertical = 6.dp)) {
        ListRow(
            glyph = "端",
            title = strings.localDataTitle,
            detail = strings.localDataTimestampTemplate.format(formattedTimestamp) + "\n" +
                    strings.localDataIdTemplate.format(localData.dataId.toString().take(8)),
            color = StudyTint.Neutral.block
        )
    }
}


/**
 * Delete data: the cloud backup (when signed in) and everything on this device, each behind a
 * confirmation that says exactly what goes and what stays.
 */
@Composable
private fun DeleteDataSection(
    cloudAvailable: Boolean,
    deleteState: SyncScreenContract.DeleteState,
    deleteCloudBackup: () -> Unit,
    deleteLocalData: () -> Unit,
    dismissResult: () -> Unit
) {
    var confirm by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    val working = deleteState == SyncScreenContract.DeleteState.Working

    EditorialSection("Delete data", "削除")

    ListGroup {
        if (cloudAvailable) {
            ListRow(
                glyph = "雲",
                color = StudyTint.Kanji.block,
                title = "Delete cloud backup",
                detail = "Removes the backup stored with your account. This device keeps its data.",
                onClick = if (working) null else ({ confirm = "cloud" })
            )
        }
        ListRow(
            glyph = "消",
            color = StudyTint.Kanji.block,
            title = "Delete data on this device",
            detail = if (cloudAvailable) "Starts this device fresh. Your cloud backup and sign-in stay."
            else "Starts this device fresh: progress, decks and course settings.",
            onClick = if (working) null else ({ confirm = "local" })
        )
    }

    when (deleteState) {
        is SyncScreenContract.DeleteState.Done -> DeleteResult(deleteState.message, isError = false, dismissResult)
        is SyncScreenContract.DeleteState.Failed -> DeleteResult(deleteState.message, isError = true, dismissResult)
        SyncScreenContract.DeleteState.Working -> Text(
            text = "Deleting…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 8.dp)
        )
        SyncScreenContract.DeleteState.Idle -> Unit
    }

    when (confirm) {
        "cloud" -> PullUpAlert(
            title = "Delete cloud backup?",
            message = "The backup stored with your account is deleted for good. Your account and the data " +
                    "on this device stay. Pressing Sync later uploads this device's data again.",
            confirmLabel = "Delete backup",
            onConfirm = { confirm = null; deleteCloudBackup() },
            dismissLabel = "Cancel",
            onDismiss = { confirm = null },
            destructive = true
        )

        "local" -> PullUpAlert(
            title = "Delete data on this device?",
            message = "All progress, reviews, your own decks and course settings on this device are deleted, " +
                    "as if Nihonjo was just installed. " +
                    (if (cloudAvailable) "Your sign-in and cloud backup are not touched, so you can download it again. "
                    else "Export your progress first (You > Export and import) if you may want it back. ") +
                    "This can't be undone.",
            confirmLabel = "Delete everything",
            onConfirm = { confirm = null; deleteLocalData() },
            dismissLabel = "Cancel",
            onDismiss = { confirm = null },
            destructive = true
        )
    }
}

@Composable
private fun DeleteResult(message: String, isError: Boolean, dismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 8.dp)
            .then(if (isError) Modifier.tintCard(StudyTint.Kanji.color, RoundedCornerShape(22.dp)) else Modifier.plainCard(RoundedCornerShape(22.dp)))
            .padding(start = 18.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        androidx.compose.material3.TextButton(onClick = dismiss) { Text("OK", fontWeight = FontWeight.Bold) }
    }
}
