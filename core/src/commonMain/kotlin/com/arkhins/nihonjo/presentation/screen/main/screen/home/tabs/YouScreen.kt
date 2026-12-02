package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds
import com.arkhins.nihonjo.core.update.AppUpdates
import com.arkhins.nihonjo.core.update.UpdateCheckResult
import com.arkhins.nihonjo.presentation.common.ui.AppIconMark
import com.arkhins.nihonjo.presentation.common.ui.rememberToast
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.feedback.FeedbackTopic
import com.arkhins.nihonjo.presentation.screen.main.screen.home.LocalHomeSyncButton
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.ui.TutorialDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenUI
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsTextButton

private const val ReleasesUrl = "https://github.com/Arkhins-0/Nihonjo/releases"

/** Settings, the account and everything about the app. */
@Composable
fun YouScreen(
    mainNavigationState: MainNavigationState,
    viewModel: SettingsScreenContract.ViewModel = getMultiplatformViewModel()
) {
    val uriHandler = LocalUriHandler.current
    var showTutorial by remember { mutableStateOf(false) }

    // Messages from the app icon: a system toast on Android, a line under the title elsewhere.
    val toast = rememberToast()
    var pageMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pageMessage) {
        if (pageMessage != null) { delay(4.seconds); pageMessage = null }
    }
    fun say(message: String) {
        if (toast != null) toast(message) else pageMessage = message
    }
    fun checkForUpdates() {
        val checker = AppUpdates.checker
        if (checker == null) {
            // Desktop and iOS don't update themselves: new versions are on the downloads page.
            say("Opening the downloads page for the latest version.")
            uriHandler.openUri(ReleasesUrl)
            return
        }
        say("Checking for updates…")
        checker.checkNow { result ->
            when (result) {
                UpdateCheckResult.UpdateAvailable -> Unit // the update sheet opens by itself
                UpdateCheckResult.UpToDate -> say("You have the latest version of Nihonjo.")
                UpdateCheckResult.Failed -> say("Couldn't check for updates. Check your connection and try again.")
                UpdateCheckResult.Disabled -> say("This is a test build, so it doesn't check for updates.")
            }
        }
    }
    if (showTutorial) TutorialDialog { showTutorial = false }

    SettingsScreenUI(
        state = viewModel.state.collectAsState(),
        onBackupButtonClick = { mainNavigationState.navigate(MainDestination.Backup) },
        // Account, sync and feedback stay; they will use Nihonjo's own server once it exists.
        onAccountButtonClick = { mainNavigationState.navigate(MainDestination.Account()) },
        onSyncButtonClick = { mainNavigationState.navigate(MainDestination.Sync) },
        onFeedbackButtonClick = { mainNavigationState.navigate(MainDestination.Feedback(FeedbackTopic.General)) },
        onAboutButtonClick = { mainNavigationState.navigate(MainDestination.About) },
        pageHeader = {
            val syncButton = LocalHomeSyncButton.current
            // Like Arkhime's settings page: the big title, and the app's own icon at the top right.
            // Tap replays its strokes; a long press checks for updates.
            EditorialHeader(
                title = "You",
                glyph = "",
                eyebrow = "Settings and account",
                margin = 4.dp,
                trailing = {
                    syncButton()
                    Spacer(Modifier.width(8.dp))
                    AppIconMark(
                        size = 96.dp,
                        onClick = { say("Long press to check for updates. Updates are required to keep using Nihonjo.") },
                        onLongClick = { checkForUpdates() }
                    )
                }
            )
            pageMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp)
                )
            }
        },
        headerContent = { EditorialSection("Preferences", "設定", margin = 4.dp) },
        dataSectionTitle = { EditorialSection("Data and account", "記録", margin = 4.dp) },
        loadedContent = { screenState ->
            screenState.items.forEach { it.content(mainNavigationState) }
            SettingsTextButton(
                title = "Daily limits",
                subtitle = "New cards and reviews per day. The course sets these to its pace."
            ) { mainNavigationState.navigate(MainDestination.DailyLimit) }
        },
        footerContent = {
            EditorialSection("Help and links", "案内", margin = 4.dp)
            SettingsTextButton(title = "Tutorial", subtitle = "How studying works") { showTutorial = true }
            SettingsTextButton(title = "Downloads", subtitle = "Nihonjo on GitHub") { uriHandler.openUri(ReleasesUrl) }
            SettingsTextButton(title = "Website", subtitle = "nihonjo.arkhins.com") {
                uriHandler.openUri("https://nihonjo.arkhins.com/")
            }
        }
    )
}
