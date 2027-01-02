package com.arkhins.nihonjo.presentation.screen.main.screen.account

import org.jetbrains.compose.resources.decodeToImageBitmap
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.PartCard
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseTonalButton
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.tintCard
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

        HeroBlock(
            color = accentBlockColor(),
            art = "人",
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
        ) {
            BlockEyebrow("Account")
            Text(
                text = "Signed out",
                fontSize = 34.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
                color = Color.White,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = resolveString { account.loggedOutMessage },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer(Modifier.weight(1f))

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
    extraContent: @Composable (ColumnScope.() -> Unit)? = null,
    profile: AccountProfile? = null,
    setName: ((String) -> Unit)? = null,
    setPhoto: ((ByteArray) -> Unit)? = null,
    removePhoto: (() -> Unit)? = null,
    message: String? = null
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

        var showOptions by remember { mutableStateOf(false) }
        var editName by remember { mutableStateOf(false) }
        val pickPhoto = setPhoto?.let { upload ->
            rememberProfilePhotoPicker { jpeg -> if (jpeg != null) upload(jpeg) }
        }
        val current = profile ?: AccountProfile()

        ProfileCard(
            email = email,
            profile = current,
            onOptions = { showOptions = true }
        )
        val shownMessage = message
            ?: if (!current.canEdit) "Confirm your email to change your name and photo: open the link we sent you, then tap Refresh." else null
        if (shownMessage != null) {
            Text(
                text = shownMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 10.dp)
            )
        }

        if (showOptions) {
            AccountOptionsSheet(
                email = email,
                onDismiss = { showOptions = false },
                openWeb = { openAccountWeb(uriHandler) },
                signOut = signOut,
                deleteAccount = { deleteAccount(uriHandler) },
                changeName = if (setName != null && current.canEdit) ({ editName = true }) else null,
                changePhoto = pickPhoto?.takeIf { current.canEdit },
                removePhoto = if (current.ownPhoto && current.canEdit) removePhoto else null
            )
        }
        if (editName && setName != null) {
            NameSheet(
                current = current.name,
                onDismiss = { editName = false },
                onSave = { editName = false; setName(it) }
            )
        }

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
    deleteAccount: () -> Unit,
    changeName: (() -> Unit)? = null,
    changePhoto: (() -> Unit)? = null,
    removePhoto: (() -> Unit)? = null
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
            ListGroup {
            if (changeName != null) AccountOptionRow(
                glyph = "名",
                title = "Change name",
                detail = "The name shown on your account and in the league",
                onClick = { closeThen(changeName) }
            )
            if (changePhoto != null) AccountOptionRow(
                glyph = "顔",
                title = "Change photo",
                detail = "Pick a photo from this device",
                onClick = { closeThen(changePhoto) }
            )
            if (removePhoto != null) AccountOptionRow(
                glyph = "消",
                title = "Remove photo",
                detail = "Go back to no photo, or your Google photo",
                onClick = { closeThen(removePhoto) }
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
}

/** What the account page shows about the person: from the website's user/info. */
data class AccountProfile(
    val name: String = "",
    val photo: String? = null,
    val providers: List<String> = emptyList(),
    val emailVerified: Boolean = true
) {
    /** An email-only account opens its name and photo once the email is confirmed (the website checks too). */
    val canEdit: Boolean get() = hasGoogle || !hasPassword || emailVerified
    val hasPassword: Boolean get() = "password" in providers
    val hasGoogle: Boolean get() = "google.com" in providers
    /** A photo uploaded here or on the website (not the Google one), so it can be removed. */
    val ownPhoto: Boolean get() = photo?.startsWith("https://nihonjo.arkhins.com/api/") == true
}

/** The photo or first letter, the name, the email and how the account signs in. */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
@Composable
private fun ProfileCard(email: String, profile: AccountProfile, onOptions: () -> Unit) {
    val shown = profile.name.ifBlank { email.substringBefore("@") }
    val league = org.koin.compose.koinInject<com.arkhins.nihonjo.core.league.LeagueManager>()
    val photo by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, profile.photo) {
        value = profile.photo?.let { url ->
            league.loadPhoto(url)?.let { bytes ->
                runCatching { bytes.decodeToImageBitmap() }.getOrNull()
            }
        }
    }
    val soft = Color.White.copy(alpha = 0.82f)
    HeroBlock(
        color = accentBlockColor(),
        art = "人",
        modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val avatar = Modifier.size(64.dp).clip(androidx.compose.foundation.shape.CircleShape)
            val image = photo
            if (image != null) {
                androidx.compose.foundation.Image(
                    bitmap = image,
                    contentDescription = "Your photo",
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = avatar
                )
            } else {
                androidx.compose.foundation.layout.Box(
                    avatar.background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = shown.take(1).uppercase(),
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                BlockEyebrow("Signed in")
                Text(
                    shown, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp, color = Color.White, maxLines = 1
                )
            }
            IconButton(onClick = onOptions) {
                Icon(Icons.Outlined.MoreVert, "Account options", tint = Color.White)
            }
        }
        Text(email, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = soft, maxLines = 1,
            modifier = Modifier.padding(top = 14.dp))
        val how = when {
            profile.hasGoogle && profile.hasPassword -> "Google + Email"
            profile.hasGoogle -> "Google"
            profile.hasPassword -> "Email"
            else -> null
        }
        if (how != null) Text(
            text = how,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(top = 10.dp).clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f))
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

/** A pull-up with the name field: 2 to 24 letters, numbers, spaces, _ - or . (the website checks too). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NameSheet(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(current) }
    val trimmed = text.trim()
    val valid = trimmed.isEmpty() || (trimmed.length in 2..24 && trimmed.all { it.isLetterOrDigit() || it in " _-." })
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = EditorialMargin).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Change name", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            androidx.compose.material3.OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(24) },
                singleLine = true,
                label = { Text("Name") },
                supportingText = {
                    Text(if (valid) "Shown on your account and in the league. Leave empty to use your Google name, if any."
                    else "2 to 24 letters or numbers; spaces, _ - and . are fine too")
                },
                isError = !valid,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
            InvertedButton(
                onClick = { if (valid) onSave(trimmed) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save") }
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
    ListRow(
        glyph = glyph,
        title = title,
        detail = detail,
        color = if (danger) StudyTint.Kanji.block else StudyTint.Skill.block,
        onClick = onClick
    )
}

/** A problem or a stop: a faint red card with its glyph 注, the words, and an action mark if it has one. */
@Composable
private fun IssueCard(
    title: String,
    message: String,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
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
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailing?.invoke()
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

/**
 * Sign-out stopped because this device couldn't sync first: still signed in, with [message]
 * saying why, Sync one tap away and the sign-out ready to try again.
 */
@Composable
fun AccountScreenSignOutBlocked(
    message: String,
    openSync: () -> Unit,
    tryAgain: () -> Unit
) {

    ScrollableScreenContainer(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        IssueCard(title = "Couldn't sign out", message = message)

        Spacer(modifier = Modifier.weight(1f))

        CourseTonalButton(
            text = "Open Sync",
            onClick = openSync,
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin)
        )

        InvertedButton(
            onClick = tryAgain,
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin)
        ) {
            Icon(Icons.Outlined.Refresh, null)
            Text(text = "Try again")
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

    // A problem with the account: a faint red card, and the sign-in arrow when that fixes it,
    // white on a solid red circle.
    IssueCard(
        title = title,
        message = message,
        onClick = action,
        trailing = if (trailingIcon == null) null else {
            {
                val icon: ImageVector = trailingIcon
                androidx.compose.foundation.layout.Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(32.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(StudyTint.Kanji.block)
                ) {
                    Icon(icon, null, Modifier.size(18.dp), androidx.compose.ui.graphics.Color.White)
                }
            }
        }
    )

}
