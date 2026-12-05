package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import com.arkhins.nihonjo.presentation.common.PullUpAlert
import com.arkhins.nihonjo.presentation.screen.main.screen.course.home.CourseRequest
import com.arkhins.nihonjo.presentation.screen.main.screen.course.home.CourseRequests
import com.arkhins.nihonjo.presentation.screen.main.screen.home.HomeScreenTab
import com.arkhins.nihonjo.presentation.screen.main.screen.home.LocalHomeTabSelect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.onStart
import kotlin.time.Duration.Companion.seconds
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.course.CourseDashboard
import com.arkhins.nihonjo.core.course.CourseManager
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
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.courseFormat
import com.arkhins.nihonjo.presentation.screen.main.screen.feedback.FeedbackTopic
import com.arkhins.nihonjo.presentation.screen.main.screen.home.LocalHomeSyncButton
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.ui.TutorialDialog
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsGroup
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenUI
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsTextButton
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.studyAndLook

private const val ReleasesUrl = "https://github.com/Arkhins-0/Nihonjo/releases"

/** The You card: Nihonjo red into a deep red. */
private val YouCardGradient = Brush.linearGradient(listOf(Color(0xFFE8304F), Color(0xFF8A0E2E)))

/** Settings, the account and everything about the app. */
@Composable
fun YouScreen(
    mainNavigationState: MainNavigationState,
    viewModel: SettingsScreenContract.ViewModel = getMultiplatformViewModel()
) {
    val uriHandler = LocalUriHandler.current
    var showTutorial by remember { mutableStateOf(false) }

    // The course, for the plan line on the card; recounted after every practice.
    val courseManager = koinInject<CourseManager>()
    val course by produceState<CourseDashboard?>(null) {
        courseManager.changes.onStart { emit(Unit) }.collect { value = courseManager.dashboard() }
    }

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

    // The course's level, date and stop live here; the Study tab carries them out.
    val selectTab = LocalHomeTabSelect.current
    var confirmStop by remember { mutableStateOf(false) }
    if (confirmStop) {
        PullUpAlert(
            title = "Stop the course?",
            message = "Your decks and progress stay. You can start again any time.",
            confirmLabel = "Stop the course",
            onConfirm = {
                confirmStop = false
                CourseRequests.pending.value = CourseRequest.Stop
                selectTab(HomeScreenTab.Study)
            },
            dismissLabel = "Keep going",
            onDismiss = { confirmStop = false },
            destructive = true
        )
    }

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
                    AppIconMark(
                        size = 80.dp,
                        onClick = { say("Long press to check for updates.") },
                        onLongClick = { checkForUpdates() }
                    )
                }
            )
            YouCard(course, syncButton)
            pageMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp)
                )
            }
        },
        dataSectionTitle = { EditorialSection("Data and account", "記録", margin = 4.dp) },
        helpSectionTitle = { EditorialSection("Help and links", "案内", margin = 4.dp) },
        loadedContent = { screenState ->
            val (study, look) = screenState.items.studyAndLook()
            if (course != null) {
                EditorialSection("Course", "講座", margin = 4.dp)
                SettingsGroup {
                    SettingsTextButton(
                        title = "Change level or date",
                        subtitle = "Your JLPT goal, the exam date or your own pace"
                    ) {
                        CourseRequests.pending.value = CourseRequest.ChangeSetup
                        selectTab(HomeScreenTab.Study)
                    }
                    SettingsTextButton(
                        title = "Stop course",
                        subtitle = "Your decks and progress stay"
                    ) { confirmStop = true }
                }
            }
            EditorialSection("Study", "設定", margin = 4.dp)
            SettingsGroup {
                study.forEach { it.content(mainNavigationState) }
                SettingsTextButton(
                    title = "Daily limits",
                    subtitle = "New cards and reviews per day for your own decks. The course keeps its own pace."
                ) { mainNavigationState.navigate(MainDestination.DailyLimit) }
            }
            EditorialSection("Look", "表示", margin = 4.dp)
            SettingsGroup {
                look.forEach { it.content(mainNavigationState) }
            }
        },
        helpLinks = {
            SettingsTextButton(title = "Tutorial", subtitle = "How studying works") { showTutorial = true }
            SettingsTextButton(title = "Downloads", subtitle = "Nihonjo on GitHub") { uriHandler.openUri(ReleasesUrl) }
            SettingsTextButton(title = "Website", subtitle = "nihonjo.arkhins.com") {
                uriHandler.openUri("https://nihonjo.arkhins.com/")
            }
        }
    )
}

/**
 * The red card at the top of You: a round 日 for the learner, the study plan, a line about
 * the streak and exam, and the sync button in white.
 */
@Composable
private fun YouCard(course: CourseDashboard?, syncButton: @Composable () -> Unit) {
    val plan = when {
        course == null -> "Nihonjo"
        course.currentLevel != course.target -> "Studying ${course.currentLevel.label} → ${course.target.label}"
        else -> "Studying ${course.target.label}"
    }
    val detail = if (course == null) {
        "Sync keeps your study on every device"
    } else {
        listOfNotNull(
            course.streak.takeIf { it > 0 }?.let { "$it-day streak" },
            if (course.plan.ownPace) "your own pace" else "exam ${course.examDate.courseFormat()}"
        ).joinToString(" · ").replaceFirstChar { it.uppercase() }
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(YouCardGradient)
            .padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(54.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "日",
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = Color.White
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = plan,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        // The sync button keeps its own state dot; its icon turns white on the red.
        CompositionLocalProvider(LocalContentColor provides Color.White) { syncButton() }
    }
}
