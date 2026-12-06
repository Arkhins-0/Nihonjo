package com.arkhins.nihonjo.presentation.screen.main.screen.home

import androidx.compose.runtime.Composable
import com.arkhins.nihonjo.presentation.common.resources.string.StringResolveScope
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.home.CourseScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs.LibraryScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs.PracticeScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs.ProgressScreen
import com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs.YouScreen

enum class HomeScreenTab(
    val analyticsName: String,
    /** The kanji the tab is drawn with in the navigation bar. */
    val glyph: String,
    val titleResolver: StringResolveScope<String>,
    val content: @Composable (MainNavigationState) -> Unit
) {

    Study(
        analyticsName = "study",
        glyph = "学",
        titleResolver = { "Study" },
        content = { CourseScreen(mainNavigationState = it) }
    ),
    Practice(
        analyticsName = "practice",
        glyph = "練",
        titleResolver = { "Practice" },
        content = { PracticeScreen(mainNavigationState = it) }
    ),
    Library(
        analyticsName = "library",
        glyph = "書",
        titleResolver = { "Library" },
        content = { LibraryScreen(mainNavigationState = it) }
    ),
    Progress(
        analyticsName = "progress",
        glyph = "歩",
        titleResolver = { "Progress" },
        content = { ProgressScreen(mainNavigationState = it) }
    ),
    You(
        analyticsName = "you",
        glyph = "私",
        titleResolver = { "You" },
        content = { YouScreen(mainNavigationState = it) }
    );

    val buttonTestTag = name

    companion object {
        val VisibleTabs: List<HomeScreenTab> = entries
    }

}

data class SyncIconState(
    val loading: Boolean = false,
    val indicator: SyncIconIndicator = SyncIconIndicator.Disabled
)

enum class SyncIconIndicator {
    Disabled,
    PendingUpload,
    UpToDate,
    Canceled,
    Error,
    Conflict
}
