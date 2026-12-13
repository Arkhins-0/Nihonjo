package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import com.arkhins.nihonjo.core.content.message
import com.arkhins.nihonjo.core.content.ContentUpdateResult
import com.arkhins.nihonjo.core.content.ContentUpdater
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.OutlinedButton
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsAboutButton
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsFeedbackButton
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsSyncButton
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsAccountButton
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsBackupButton
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsContent
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.ui.FeatureLink
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.ui.FeatureGuideSheet
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.PartRow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.MultiplatformBackHandler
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
import com.arkhins.nihonjo.core.update.appVersionLabel
import com.arkhins.nihonjo.core.update.UpdateCheckResult
import com.arkhins.nihonjo.presentation.common.ui.AppIconMark
import com.arkhins.nihonjo.presentation.common.ui.rememberToast
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import org.jetbrains.compose.resources.painterResource
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.buy_me_a_coffee
import com.arkhins.nihonjo.github_mark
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
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsTextButton
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.studyAndLook

private const val ReleasesUrl = "https://nihonjo.arkhins.com/downloads/"
private const val SponsorUrl = "https://github.com/sponsors/Arkhins-0"
private const val CoffeeUrl = "https://buymeacoffee.com/Arkhins"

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
    val contentUpdater = koinInject<ContentUpdater>()
    val scope = rememberCoroutineScope()
    fun say(message: String) {
        if (toast != null) toast(message) else pageMessage = message
    }
    fun checkForUpdates(fromButton: Boolean = false) {
        // Lessons are checked too; only a download is worth its own message.
        scope.launch {
            val result = contentUpdater.check(force = true)
            if (result is ContentUpdateResult.Updated) say(result.message())
        }
        val checker = AppUpdates.checker
        if (checker == null) {
            // Desktop and iOS don't update themselves: new versions are on the downloads page.
            say("Opening the downloads page for the latest version.")
            uriHandler.openUri(ReleasesUrl)
            return
        }
        say(
            if (fromButton) "Checking for updates… A long press on the app icon at the top checks too."
            else "Checking for updates…"
        )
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

    // The You tab is a short page of groups; each opens as a page of its own inside the tab.
    var page by remember { mutableStateOf<YouPage?>(null) }
    var showGuide by remember { mutableStateOf(false) }
    if (showGuide) {
        FeatureGuideSheet(
            onOpen = { link ->
                showGuide = false
                page = null
                when (link) {
                    is FeatureLink.Tab -> selectTab(link.tab)
                    is FeatureLink.Screen -> mainNavigationState.navigate(link.destination)
                }
            },
            onDismiss = { showGuide = false }
        )
    }
    val settings by viewModel.state.collectAsState()
    val items = (settings as? SettingsScreenContract.ScreenState.Loaded)?.items.orEmpty()

    val open = page
    if (open != null) {
        MultiplatformBackHandler { page = null }
        EditorialPage(title = open.title, glyph = open.glyph, eyebrow = open.eyebrow, onBack = { page = null }) {
            Column(Modifier.padding(horizontal = EditorialMargin - 4.dp)) {
                when (open) {
                    YouPage.Course -> SettingsGroup {
                        SettingsTextButton(
                            title = "Change level or date",
                            subtitle = "Your JLPT goal, the exam date or your own pace"
                        ) {
                            page = null
                            CourseRequests.pending.value = CourseRequest.ChangeSetup
                            selectTab(HomeScreenTab.Study)
                        }
                        SettingsTextButton(
                            title = "Stop course",
                            subtitle = "Your decks and progress stay"
                        ) { confirmStop = true }
                    }

                    YouPage.Study -> SettingsGroup {
                        items.studyAndLook().first.forEach { it.content(mainNavigationState) }
                        SettingsTextButton(
                            title = "Daily limits",
                            subtitle = "New cards and reviews per day for your own decks. The course keeps its own pace."
                        ) { mainNavigationState.navigate(MainDestination.DailyLimit) }
                    }

                    YouPage.Look -> SettingsGroup {
                        items.studyAndLook().second.forEach { it.content(mainNavigationState) }
                    }

                    YouPage.Data -> SettingsGroup {
                        SettingsTextButton(
                            glyph = "歴",
                            title = "Your history",
                            subtitle = "Everything you have studied since your first day, to look back on or share"
                        ) { mainNavigationState.navigate(MainDestination.History) }
                        SettingsBackupButton { mainNavigationState.navigate(MainDestination.Backup) }
                        // Account, sync and feedback stay; they will use Nihonjo's own server once it exists.
                        SettingsAccountButton { mainNavigationState.navigate(MainDestination.Account()) }
                        SettingsSyncButton { mainNavigationState.navigate(MainDestination.Sync) }
                    }

                    YouPage.Help -> SettingsGroup {
                        SettingsTextButton(title = "Tutorial", subtitle = "How studying works") { showTutorial = true }
                        SettingsTextButton(
                            glyph = "全",
                            title = "Everything in Nihonjo",
                            subtitle = "Every feature, with a preview of each"
                        ) { showGuide = true }
                        SettingsFeedbackButton { mainNavigationState.navigate(MainDestination.Feedback(FeedbackTopic.General)) }
                        SettingsAboutButton { mainNavigationState.navigate(MainDestination.About) }
                        SettingsTextButton(title = "Downloads", subtitle = "nihonjo.arkhins.com/downloads") { uriHandler.openUri(ReleasesUrl) }
                        SettingsTextButton(title = "Website", subtitle = "nihonjo.arkhins.com") {
                            uriHandler.openUri("https://nihonjo.arkhins.com/")
                        }
                    }
                }
            }
        }
        return
    }

    SettingsContent {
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
        // Search, as in CTR[L]APS: each result says where it lives, and opens it.
        var query by rememberSaveable { mutableStateOf("") }
        YouSearchField(query) { query = it }
        if (query.isNotBlank()) {
            val found = searchYou(query, hasCourse = course != null)
            if (found.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No settings match", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Try another word, like voice, theme or backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    found.forEach { f ->
                        PartRow(
                            glyph = f.page.glyph,
                            title = f.title,
                            detail = "You › ${f.page.title}",
                            tint = f.page.tint,
                            onClick = {
                                query = ""
                                when (f.action) {
                                    YouAction.Tutorial -> showTutorial = true
                                    YouAction.Guide -> showGuide = true
                                    YouAction.Updates -> checkForUpdates(fromButton = true)
                                    null -> page = f.page
                                }
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            return@SettingsContent
        }
        YouCard(course, syncButton)
        pageMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp)
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            YouPage.entries.forEach { entry ->
                if (entry == YouPage.Course && course == null) return@forEach
                PartRow(
                    glyph = entry.glyph,
                    title = entry.title,
                    detail = entry.detail,
                    tint = entry.tint,
                    onClick = { page = entry }
                )
            }
        }

        // Updates: the button says the app icon's long press does the same.
        OutlinedButton(
            onClick = { checkForUpdates(fromButton = true) },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).heightIn(min = 52.dp)
        ) { Text("Check for updates", fontWeight = FontWeight.Bold) }
        SupportButtons(
            onSponsor = { uriHandler.openUri(SponsorUrl) },
            onCoffee = { uriHandler.openUri(CoffeeUrl) }
        )
        Text(
            text = "Nihonjo ${appVersionLabel()} · nihonjo.arkhins.com",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 24.dp)
        )
    }
}

/** What a search result does when it isn't just opening its page. */
private enum class YouAction { Tutorial, Guide, Updates }

/** A setting a search can find: its page, other words for it, and what it does. */
private class YouFindable(val title: String, val page: YouPage, val words: String = "", val action: YouAction? = null)

private val YouFindables = listOf(
    YouFindable("Change level or date", YouPage.Course, "jlpt goal exam date pace n5 n4 n3 n2 n1 level"),
    YouFindable("Stop course", YouPage.Course, "end quit course"),
    YouFindable("Voice", YouPage.Study, "speech tts read aloud female male audio sound"),
    YouFindable("Writing hints", YouPage.Study, "strokes handwriting draw writing"),
    YouFindable("Vibration", YouPage.Study, "haptics vibrate buzz touch feedback"),
    YouFindable("Reminders", YouPage.Study, "notification reminder alarm daily time"),
    YouFindable("Daily limits", YouPage.Study, "new cards reviews per day limit"),
    YouFindable("Theme", YouPage.Look, "dark light mode colour color appearance black"),
    YouFindable("When the day starts", YouPage.Look, "day start reset time midnight"),
    YouFindable("Font", YouPage.Look, "system font text typeface"),
    YouFindable("First tab", YouPage.Look, "home tab start opening"),
    YouFindable("Your history", YouPage.Data, "history archive all time stats records milestones activity share"),
    YouFindable("Backup", YouPage.Data, "backup restore export import file save"),
    YouFindable("Account", YouPage.Data, "sign in login account"),
    YouFindable("Sync", YouPage.Data, "sync devices cloud"),
    YouFindable("Tutorial", YouPage.Help, "how help guide start", YouAction.Tutorial),
    YouFindable("Everything in Nihonjo", YouPage.Help, "features guide all tour preview", YouAction.Guide),
    YouFindable("Feedback", YouPage.Help, "bug report idea contact"),
    YouFindable("About", YouPage.Help, "version licences libraries"),
    YouFindable("Check for updates", YouPage.Help, "update new version download", YouAction.Updates),
    YouFindable("Downloads", YouPage.Help, "github releases apk"),
    YouFindable("Website", YouPage.Help, "site web link"),
)

/** Settings matching [query], best first: the title, then its page, then other words. */
private fun searchYou(query: String, hasCourse: Boolean): List<YouFindable> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    val words = q.split(" ").filter { it.isNotEmpty() }
    return YouFindables.filter { hasCourse || it.page != YouPage.Course }.mapNotNull { f ->
        val title = f.title.lowercase()
        val hay = "$title ${f.page.title.lowercase()} ${f.words}"
        if (!words.all { it in hay }) return@mapNotNull null
        val score = when {
            title == q -> 100
            title.startsWith(q) -> 75
            q in title -> 50
            else -> 0
        } + (if (q in f.page.title.lowercase()) 15 else 0) + words.count { it in hay } * 10
        f to score
    }.sortedByDescending { it.second }.map { it.first }
}

/** The search box, in the dictionary's look: a rounded field with a quiet hint and a clear button. */
/**
 * Ways to support Nihonjo, side by side under "Check for updates": GitHub Sponsors in the
 * Nihonjo red, like the coloured rows, and Buy Me a Coffee's own yellow button.
 */
@Composable
private fun SupportButtons(onSponsor: () -> Unit, onCoffee: () -> Unit) {
    val red = StudyTint.Kanji.color
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(StudyTint.Kanji.soft)
                .border(1.5.dp, red.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                .clickable(onClickLabel = "Sponsor Nihonjo on GitHub", onClick = onSponsor)
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(Res.drawable.github_mark),
                contentDescription = null,
                tint = red,
                modifier = Modifier.size(18.dp)
            )
            // The font sits a little low in its line; lift the word so it centres on the logo.
            Text(
                text = "Sponsor",
                color = red,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.offset(y = (-1).dp)
            )
        }
        Image(
            painter = painterResource(Res.drawable.buy_me_a_coffee),
            contentDescription = "Buy me a coffee",
            modifier = Modifier
                .height(48.dp)
                .width(171.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onCoffee)
        )
    }
}

@Composable
private fun YouSearchField(query: String, onChange: (String) -> Unit) {
    val focusManager = LocalFocusManager.current
    val textColor = MaterialTheme.colorScheme.onSurface
    val quiet = MaterialTheme.colorScheme.outline
    val shape = CircleShape
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .height(52.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(start = 16.dp, end = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = quiet, modifier = Modifier.size(20.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            BasicTextField(
                value = query,
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                cursorBrush = SolidColor(textColor),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = textColor, fontWeight = FontWeight.SemiBold),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() })
            )
            if (query.isEmpty()) {
                Text("Search settings", style = MaterialTheme.typography.bodyLarge, color = quiet, maxLines = 1)
            }
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onChange("") }, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Default.Close, "Clear", tint = quiet)
            }
        }
    }
}

/** The groups of the You tab, each a page of its own. */
private enum class YouPage(
    val glyph: String,
    val title: String,
    val eyebrow: String,
    val detail: String,
    val tint: StudyTint
) {
    Course("講", "Course", "Your JLPT course", "Your JLPT goal, the exam date, or stopping", StudyTint.Kanji),
    Study("設", "Study", "How studying works for you", "Voice, writing, vibration, reminders and daily limits", StudyTint.Words),
    Look("表", "Look", "How Nihonjo looks", "Theme, when the day starts, font and the first tab", StudyTint.Dialogue),
    Data("記", "Data and account", "Your data", "Your history, backup, account and sync", StudyTint.Sentences),
    Help("案", "Help and links", "Help, feedback and links", "Tutorial, everything in Nihonjo, feedback and links", StudyTint.Grammar)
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
