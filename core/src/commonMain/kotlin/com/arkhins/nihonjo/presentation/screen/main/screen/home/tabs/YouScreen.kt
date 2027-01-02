package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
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
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.forYou
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.VoiceSettingItem

private const val ReleasesUrl = "https://nihonjo.arkhins.com/downloads/"
private const val SponsorUrl = "https://github.com/sponsors/Arkhins-0"
private const val CoffeeUrl = "https://buymeacoffee.com/Arkhins"

/** The You card: Nihonjo red into a deep red. */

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
    val dataUpdater = koinInject<com.arkhins.nihonjo.core.data.DataUpdater>()
    val scope = rememberCoroutineScope()
    fun say(message: String) {
        if (toast != null) toast(message) else pageMessage = message
    }
    fun checkForUpdates(fromButton: Boolean = false) {
        // Study data is checked too: a newer release opens its own sheet.
        scope.launch { dataUpdater.check() }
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
    val grouped = items.forYou()

    val open = page
    if (open != null) {
        MultiplatformBackHandler { page = null }
        EditorialPage(title = open.title, glyph = open.glyph, eyebrow = open.eyebrow, onBack = { page = null }) {
            Column {
                when (open) {
                    // The level and exam date first, then the limits and the day's start; stopping is last.
                    // Without a course only the limits and the day's start show: they work for your own decks too.
                    YouPage.Course -> {
                        val current = course
                        SettingsGroup {
                            if (current != null) {
                                SettingsTextButton(
                                    title = "Level and exam date",
                                    subtitle = courseLine(current),
                                    glyph = "級"
                                ) {
                                    page = null
                                    CourseRequests.pending.value = CourseRequest.ChangeSetup
                                    selectTab(HomeScreenTab.Study)
                                }
                            }
                            SettingsTextButton(
                                title = "Daily limits",
                                subtitle = "Caps new cards and reviews in your own decks. The course keeps its own pace.",
                                glyph = "日"
                            ) { mainNavigationState.navigate(MainDestination.DailyLimit) }
                            grouped.dayStart.forEach { it.content(mainNavigationState) }
                            if (current != null) {
                                SettingsTextButton(
                                    title = "Stop course",
                                    subtitle = "Ends the plan. Your decks and progress stay.",
                                    glyph = "止"
                                ) { confirmStop = true }
                            }
                        }
                    }

                    // What changes how a lesson or a review behaves.
                    YouPage.Lessons -> SettingsGroup {
                        grouped.lessons.forEach { it.content(mainNavigationState) }
                    }

                    // The voice has its own card when the device has one; vibration and reminders follow.
                    YouPage.Sound -> Column {
                        val voiceItem = grouped.voice.firstOrNull() as? VoiceSettingItem
                        val hasVoice = voiceItem?.hasRows() == true
                        if (voiceItem != null && hasVoice) {
                            EditorialSection("Voice", "声")
                            SettingsGroup { voiceItem.content(mainNavigationState) }
                            EditorialSection("Vibration and reminders", "振")
                        }
                        SettingsGroup {
                            grouped.alerts.forEach { it.content(mainNavigationState) }
                        }
                    }

                    YouPage.Look -> SettingsGroup {
                        grouped.look.forEach { it.content(mainNavigationState) }
                    }

                    // Who you are and where the data goes first, the copy you keep next, the record to look back on last.
                    YouPage.Data -> SettingsGroup {
                        // Account, sync and feedback stay; they will use Nihonjo's own server once it exists.
                        SettingsAccountButton { mainNavigationState.navigate(MainDestination.Account()) }
                        SettingsSyncButton { mainNavigationState.navigate(MainDestination.Sync) }
                        SettingsBackupButton { mainNavigationState.navigate(MainDestination.Backup) }
                        SettingsTextButton(
                            glyph = "歴",
                            title = "Your history",
                            subtitle = "Everything you've studied, to look back on or share"
                        ) { mainNavigationState.navigate(MainDestination.History) }
                        grouped.data.forEach { it.content(mainNavigationState) }
                    }

                    YouPage.Help -> Column {
                      SettingsGroup {
                        SettingsTextButton(title = "Tutorial", subtitle = "A short tour of how studying works") { showTutorial = true }
                        SettingsTextButton(
                            glyph = "全",
                            title = "Everything in Nihonjo",
                            subtitle = "Every feature, with a preview of each"
                        ) { showGuide = true }
                        SettingsFeedbackButton { mainNavigationState.navigate(MainDestination.Feedback(FeedbackTopic.General)) }
                        SettingsAboutButton { mainNavigationState.navigate(MainDestination.About) }
                      }
                      EditorialSection("Links", "網")
                      SettingsGroup {
                        SettingsTextButton(title = "Downloads", subtitle = "nihonjo.arkhins.com/downloads") { uriHandler.openUri(ReleasesUrl) }
                        SettingsTextButton(title = "Website", subtitle = "nihonjo.arkhins.com") {
                            uriHandler.openUri("https://nihonjo.arkhins.com/")
                        }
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
                Column(Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No settings match", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Try another word, like voice, theme or backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                ListGroup(Modifier.padding(vertical = 8.dp)) {
                    found.forEach { f ->
                        ListRow(
                            glyph = f.page.glyph,
                            title = f.title,
                            detail = "You › ${f.page.title}",
                            color = f.page.tint.block,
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
                modifier = Modifier.padding(start = EditorialMargin, end = EditorialMargin, top = 8.dp)
            )
        }

        EditorialSection("Settings", "設定")
        ListGroup {
            YouPage.entries.forEach { entry ->
                ListRow(
                    glyph = entry.glyph,
                    title = entry.title,
                    detail = if (entry == YouPage.Course && course == null) "Daily limits and when the day starts" else entry.detail,
                    color = entry.tint.block,
                    onClick = { page = entry }
                )
            }
        }

        // Updates: the button says the app icon's long press does the same.
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp)
                .heightIn(min = 54.dp)
                .clip(CircleShape)
                .background(plainCardColor())
                .clickable { checkForUpdates(fromButton = true) },
            contentAlignment = Alignment.Center
        ) { Text("Check for updates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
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
private class YouFindable(
    val title: String,
    val page: YouPage,
    val words: String = "",
    val action: YouAction? = null,
    /** Only there while a course runs. */
    val needsCourse: Boolean = false
)

private val YouFindables = listOf(
    YouFindable("Level and exam date", YouPage.Course, "jlpt goal target change exam date pace own pace n5 n4 n3 n2 n1 level", needsCourse = true),
    YouFindable("Daily limits", YouPage.Course, "new cards reviews per day limit cap own decks"),
    YouFindable("When the day starts", YouPage.Course, "day start reset time midnight new day streak"),
    YouFindable("Stop course", YouPage.Course, "end quit stop course", needsCourse = true),
    YouFindable("Readings over kanji", YouPage.Lessons, "furigana ruby reading hiragana kana always never"),
    YouFindable("Writing hint", YouPage.Lessons, "strokes handwriting draw trace writing memory"),
    YouFindable("Pitch line", YouPage.Lessons, "pitch accent line kana voice high low"),
    YouFindable("Japanese voice", YouPage.Sound, "speech tts read aloud audio sound install hear"),
    YouFindable("Speak slowly", YouPage.Sound, "slow speed rate speech"),
    YouFindable("Play words in practice", YouPage.Sound, "autoplay audio say word aloud practice"),
    YouFindable("Women's voice", YouPage.Sound, "female woman voice hana yui"),
    YouFindable("Men's voice", YouPage.Sound, "male man voice ren sota"),
    YouFindable("Anime style", YouPage.Sound, "anime women voice higher quicker"),
    YouFindable("Online voices", YouPage.Sound, "google online internet voices offline"),
    YouFindable("Vibration", YouPage.Sound, "haptics vibrate buzz touch feedback strength"),
    YouFindable("Daily reminder", YouPage.Sound, "notification reminder alarm daily time"),
    YouFindable("Theme", YouPage.Look, "dark light mode colour color appearance black amoled"),
    YouFindable("Accent colour", YouPage.Look, "accent colour color rose blue green purple pink gold theme tint"),
    YouFindable("Device font", YouPage.Look, "system font text typeface"),
    YouFindable("First tab", YouPage.Look, "home tab start opening"),
    YouFindable("Account", YouPage.Data, "sign in login account name photo"),
    YouFindable("Sync", YouPage.Data, "sync devices cloud"),
    YouFindable("Backup", YouPage.Data, "backup restore export import file save progress"),
    YouFindable("Your history", YouPage.Data, "history archive all time stats records milestones activity share"),
    YouFindable("Dictionary on mobile data", YouPage.Data, "dictionary download wifi wi-fi mobile data cellular update"),
    YouFindable("Tutorial", YouPage.Help, "how help guide start", YouAction.Tutorial),
    YouFindable("Everything in Nihonjo", YouPage.Help, "features guide all tour preview", YouAction.Guide),
    YouFindable("Feedback", YouPage.Help, "bug report idea contact problem"),
    YouFindable("About", YouPage.Help, "version licences libraries credits what's new"),
    YouFindable("Check for updates", YouPage.Help, "update new version download", YouAction.Updates),
    YouFindable("Downloads", YouPage.Help, "github releases apk"),
    YouFindable("Website", YouPage.Help, "site web link"),
)

/** Settings matching [query], best first: the title, then its page, then other words. */
private fun searchYou(query: String, hasCourse: Boolean): List<YouFindable> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    val words = q.split(" ").filter { it.isNotEmpty() }
    return YouFindables.filter { hasCourse || !it.needsCourse }.mapNotNull { f ->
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
                .background(StudyTint.Kanji.block)
                .clickable(onClickLabel = "Sponsor Nihonjo on GitHub", onClick = onSponsor)
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(Res.drawable.github_mark),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            // The font sits a little low in its line; lift the word so it centres on the logo.
            Text(
                text = "Sponsor",
                color = Color.White,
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
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 8.dp)
            .height(52.dp)
            .clip(shape)
            .background(plainCardColor())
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
    Course("講", "Course", "Your JLPT course", "Level, exam date, daily limits and when the day starts", StudyTint.Kanji),
    Lessons("習", "Lessons and practice", "How lessons and reviews work", "Readings, writing hint and pitch line", StudyTint.Grammar),
    Sound("音", "Sound and alerts", "Voice, vibration and reminders", "Japanese voice, vibration and the daily reminder", StudyTint.Dialogue),
    Look("表", "Look", "How Nihonjo looks", "Theme, accent colour, font and the first tab", StudyTint.Skill),
    Data("記", "Data and account", "Your account and data", "Account, sync, backup, history and downloads", StudyTint.Words),
    Help("案", "Help and links", "Help, feedback and links", "Tutorial, feedback, about and links", StudyTint.Sentences)
}

/** The course on one line: where you are going and when, for the Course page. */
private fun courseLine(course: CourseDashboard): String {
    val level = if (course.currentLevel != course.target) "${course.currentLevel.label} to ${course.target.label}"
    else course.target.label
    val pace = if (course.plan.ownPace) "your own pace" else "exam on ${course.examDate.courseFormat()}"
    return "$level, $pace"
}

/**
 * The hero of You: what you are studying, the streak and the exam as big figures, and the sync
 * button, on one flat block in the accent.
 */
@Composable
private fun YouCard(course: CourseDashboard?, syncButton: @Composable () -> Unit) {
    val plan = when {
        course == null -> "Nihonjo"
        course.currentLevel != course.target -> "${course.currentLevel.label} → ${course.target.label}"
        else -> course.target.label
    }
    val soft = Color.White.copy(alpha = 0.82f)
    HeroBlock(
        color = accentBlockColor(),
        art = "日",
        modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BlockEyebrow(if (course == null) "Your account" else "You are studying")
                Text(
                    text = plan,
                    fontSize = 34.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // The sync button keeps its own state dot; its icon turns white on the block.
            CompositionLocalProvider(LocalContentColor provides Color.White) { syncButton() }
        }
        if (course == null) {
            Text(
                text = "Sync keeps your study on every device",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = soft,
                modifier = Modifier.padding(top = 10.dp)
            )
        } else {
            Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Figure(course.streak.toString(), "day streak", color = Color.White, labelColor = soft, size = 32.sp)
                Figure(
                    value = if (course.plan.ownPace) "Own pace" else course.examDate.courseFormat(),
                    label = if (course.plan.ownPace) "no exam date" else "exam day",
                    color = Color.White,
                    labelColor = soft,
                    size = 32.sp
                )
            }
        }
    }
}
