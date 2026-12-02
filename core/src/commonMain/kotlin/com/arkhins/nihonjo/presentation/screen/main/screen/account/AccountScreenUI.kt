package com.arkhins.nihonjo.presentation.screen.main.screen.account

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.ChevronRight
import com.arkhins.nihonjo.presentation.common.editorial.KanjiTile
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.common.editorial.EditorialRow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arkhins.nihonjo.presentation.common.editorial.EditorialBackBar
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.dp
import kotlinx.datetime.format
import org.jetbrains.compose.resources.stringResource
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.account_delete
import com.arkhins.nihonjo.account_visit_website
import com.arkhins.nihonjo.core.ApiRequestIssue
import com.arkhins.nihonjo.core.format
import com.arkhins.nihonjo.presentation.common.AppDropdownMenu
import com.arkhins.nihonjo.presentation.common.AppDropdownMenuItem
import com.arkhins.nihonjo.presentation.common.AppListItem
import com.arkhins.nihonjo.presentation.common.CommonDateTimeFormat
import com.arkhins.nihonjo.presentation.common.InvertedButton
import com.arkhins.nihonjo.presentation.common.ScrollableScreenContainer
import com.arkhins.nihonjo.presentation.common.clickable
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.errorColors
import com.arkhins.nihonjo.presentation.common.theme.snapToBiggerContainerCrossfadeTransitionSpec
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenContract.Companion.ACCOUNT_DELETE_URL
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenContract.Companion.ACCOUNT_WEB_PAGE_URL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> AccountScreenContainer(
    state: State<T>,
    onUpClick: () -> Unit,
    content: @Composable (T) -> Unit
) {

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().navigationBarsPadding()
    ) {
        EditorialBackBar(onUpClick)
        EditorialHeader(
            title = resolveString { account.title },
            glyph = "人",
            eyebrow = "Sign-in and sync",
            topPadding = 0.dp
        )
        AnimatedContent(
            targetState = state.value,
            transitionSpec = snapToBiggerContainerCrossfadeTransitionSpec(),
            modifier = Modifier.weight(1f)
        ) { screenState ->
            content(screenState)
        }
    }

}

@Composable
fun AccountScreenSignedOut(
    startSignIn: () -> Unit
) {

    ScrollableScreenContainer(
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {

        Text(
            text = resolveString { account.loggedOutMessage },
            modifier = Modifier.weight(1f).fillMaxWidth().wrapContentSize()
        )

        InvertedButton(
            onClick = startSignIn,
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin),
        ) {
            Text(text = resolveString { account.signInButton })
        }

    }

}

@Composable
fun AccountScreenLoading() {
    CircularProgressIndicator(Modifier.fillMaxSize().wrapContentSize())
}

@Composable
fun AccountScreenSignedIn(
    email: String,
    issue: ApiRequestIssue?,
    refresh: () -> Unit,
    signOut: () -> Unit,
    signIn: () -> Unit,
    openAccountWeb: (uriHandler: UriHandler) -> Unit = { it.openUri(ACCOUNT_WEB_PAGE_URL) },
    deleteAccount: (uriHandler: UriHandler) -> Unit = { it.openUri(ACCOUNT_DELETE_URL) },
    extraContent: @Composable (ColumnScope.() -> Unit)? = null
) {

    ScrollableScreenContainer(
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {

        if (issue != null) {
            IssueListItem(
                issue = issue,
                signIn = signIn,
                refresh = refresh
            )
        }

        val uriHandler = LocalUriHandler.current

        EditorialRow(
            glyph = "郵",
            title = resolveString { account.emailTitle },
            detail = email,
            trailing = {
                var showOptions by remember { mutableStateOf(false) }
                if (showOptions) {
                    AccountOptionsSheet(
                        email = email,
                        onDismiss = { showOptions = false },
                        openWeb = { openAccountWeb(uriHandler) },
                        signOut = signOut,
                        deleteAccount = { deleteAccount(uriHandler) }
                    )
                }

                IconButton(
                    onClick = { showOptions = true }
                ) {
                    Icon(Icons.Outlined.MoreVert, "Account options", tint = MaterialTheme.colorScheme.outline)
                }
            }
        )

        extraContent?.invoke(this)

        Spacer(Modifier.weight(1f))

        InvertedButton(
            onClick = refresh,
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin)
        ) {
            Icon(Icons.Outlined.Refresh, null)
            Text(text = "Refresh")
        }

    }

}

/** The account's options in a pull-up sheet, like Arkhime's: big rows instead of a small pop-up menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountOptionsSheet(
    email: String,
    onDismiss: () -> Unit,
    openWeb: () -> Unit,
    signOut: () -> Unit,
    deleteAccount: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    // Slide the sheet away first, then run the action.
    val closeThen: (() -> Unit) -> Unit = { action ->
        coroutineScope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            action()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            EditorialHeader(
                title = "Your account",
                glyph = "人",
                eyebrow = email,
                topPadding = 0.dp
            )
            AccountOptionRow(
                glyph = "網",
                title = stringResource(Res.string.account_visit_website),
                detail = "Manage your account on nihonjo.arkhins.com",
                onClick = { closeThen(openWeb) }
            )
            AccountOptionRow(
                glyph = "出",
                title = resolveString { account.signOutButton },
                detail = "Sign out on this device",
                onClick = { closeThen(signOut) }
            )
            AccountOptionRow(
                glyph = "消",
                title = stringResource(Res.string.account_delete),
                detail = "Opens the website to delete your account and its synced data",
                danger = true,
                onClick = { closeThen(deleteAccount) }
            )
        }
    }
}

@Composable
private fun AccountOptionRow(
    glyph: String,
    title: String,
    detail: String,
    onClick: () -> Unit,
    danger: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick)
            .padding(horizontal = EditorialMargin, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        KanjiTile(glyph, if (danger) TileState.Locked else TileState.Open)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(22.dp), MaterialTheme.colorScheme.outline)
    }
}

@Composable
fun AccountScreenError(
    issue: ApiRequestIssue,
    startSignIn: () -> Unit
) {

    ScrollableScreenContainer {

        IssueListItem(
            issue = issue,
            signIn = startSignIn,
            refresh = startSignIn
        )

        Spacer(modifier = Modifier.weight(1f))

        InvertedButton(
            onClick = startSignIn,
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin)
        ) {
            Text(resolveString { account.signInButton })
        }

    }

}

@Composable
private fun IssueListItem(
    issue: ApiRequestIssue,
    signIn: () -> Unit,
    refresh: () -> Unit
) {

    val title: String
    val message: String
    val trailingIcon: ImageVector?
    val action: (() -> Unit)?

    when (issue) {
        ApiRequestIssue.NoConnection -> {
            title = resolveString { account.issueNoConnectionTitle }
            message = resolveString { account.issueNoConnectionMessage }
            trailingIcon = null
            action = null
        }

        ApiRequestIssue.NotAuthenticated -> {
            title = resolveString { account.issueSessionExpiredTitle }
            message = resolveString { account.issueSessionExpiredMessage }
            trailingIcon = Icons.AutoMirrored.Filled.Login
            action = signIn
        }

        is ApiRequestIssue.Other -> {
            title = resolveString { account.issueOtherTitle }
            message = issue.throwable.message ?: resolveString { account.issueOtherMessageFallback }
            trailingIcon = null
            action = null
        }
    }

    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(message) },
        leadingContent = { Icon(Icons.Default.Error, null) },
        trailingContent = trailingIcon?.let { { Icon(it, null) } },
        colors = ListItemDefaults.errorColors(),
        modifier = Modifier
            .padding(horizontal = EditorialMargin, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(action)
    )

}
