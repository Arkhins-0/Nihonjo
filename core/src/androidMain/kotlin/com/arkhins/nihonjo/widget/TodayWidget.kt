package com.arkhins.nihonjo.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import com.arkhins.nihonjo.core.course.TodaySummary
import com.arkhins.nihonjo.core.course.loadTodaySummary
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.presentation.common.theme.md_theme_dark_background
import com.arkhins.nihonjo.presentation.common.theme.md_theme_dark_onSurface
import com.arkhins.nihonjo.presentation.common.theme.md_theme_dark_onSurfaceVariant
import com.arkhins.nihonjo.presentation.common.theme.md_theme_dark_primary
import com.arkhins.nihonjo.presentation.common.theme.md_theme_dark_surfaceContainerHigh
import com.arkhins.nihonjo.presentation.common.theme.md_theme_light_background
import com.arkhins.nihonjo.presentation.common.theme.md_theme_light_onSurface
import com.arkhins.nihonjo.presentation.common.theme.md_theme_light_onSurfaceVariant
import com.arkhins.nihonjo.presentation.common.theme.md_theme_light_primary
import com.arkhins.nihonjo.presentation.common.theme.md_theme_light_surfaceContainerHigh

/** Adds the widget to the launcher's widget list. */
class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = TodayWidget()
}

/**
 * Today's study on the home screen, in the app's look: what is left of the day's
 * parts, the next one first. Tapping it opens the app on the Study tab.
 */
class TodayWidget : GlanceAppWidget(), KoinComponent {

    private companion object {
        val Small = DpSize(110.dp, 110.dp)
        val Wide = DpSize(220.dp, 110.dp)
        val Tall = DpSize(220.dp, 220.dp)
    }

    override val sizeMode = SizeMode.Responsive(setOf(Small, Wide, Tall))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // Null when the data can't be read yet (first launch, database still being prepared).
        val summary = runCatching { loadTodaySummary(get(), get(), get()) }
            .onFailure { Logger.d("Today widget could not load: $it") }
            .getOrNull()

        val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)

        provideContent {
            val size = LocalSize.current
            Box(
                modifier = GlanceModifier.fillMaxSize()
                    .appWidgetBackground()
                    .cornerRadius(24.dp)
                    .background(Colors.background)
                    .then(if (openApp != null) GlanceModifier.clickable(actionStartActivity(openApp)) else GlanceModifier)
                    .padding(14.dp)
            ) {
                when {
                    summary == null -> Message("Open Nihonjo to set up today's study")
                    size.width < Wide.width -> SmallContent(summary)
                    else -> ListContent(summary, maxRows = if (size.height >= Tall.height) 7 else 2)
                }
            }
        }
    }
}

/** The app's rose-on-dark palette, following the phone's light or dark mode. */
private object Colors {
    val background = ColorProvider(day = md_theme_light_background, night = md_theme_dark_background)
    val tile = ColorProvider(day = md_theme_light_surfaceContainerHigh, night = md_theme_dark_surfaceContainerHigh)
    val primary = ColorProvider(day = md_theme_light_primary, night = md_theme_dark_primary)
    val text = ColorProvider(day = md_theme_light_onSurface, night = md_theme_dark_onSurface)
    val quiet = ColorProvider(day = md_theme_light_onSurfaceVariant, night = md_theme_dark_onSurfaceVariant)
}

/** "今日 TODAY", the section label the Study tab uses. */
@Composable
private fun Eyebrow() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("今日", style = TextStyle(color = Colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold))
        Spacer(GlanceModifier.width(6.dp))
        Text("TODAY", style = TextStyle(color = Colors.quiet, fontSize = 11.sp, fontWeight = FontWeight.Medium))
    }
}

/** A square on the home screen: the number of parts left, big, or a finished mark. */
@Composable
private fun SmallContent(summary: TodaySummary) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        Eyebrow()
        Spacer(GlanceModifier.defaultWeight())
        if (summary.allDone) {
            Text("済", style = TextStyle(color = Colors.primary, fontSize = 40.sp, fontWeight = FontWeight.Bold))
            Text("All done", style = TextStyle(color = Colors.text, fontSize = 14.sp, fontWeight = FontWeight.Bold))
        } else {
            val left = summary.partsLeft
            Text("${left.size}", style = TextStyle(color = Colors.primary, fontSize = 40.sp, fontWeight = FontWeight.Bold))
            Text(
                text = if (left.size == 1) "part left" else "parts left",
                style = TextStyle(color = Colors.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            )
            Text(
                text = "${left.first().title} next",
                style = TextStyle(color = Colors.quiet, fontSize = 12.sp),
                maxLines = 1
            )
        }
    }
}

/** Wider: the headline, then the open parts as kanji tiles, like the Today list. */
@Composable
private fun ListContent(summary: TodaySummary, maxRows: Int) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Eyebrow()
            Spacer(GlanceModifier.defaultWeight())
            Text("日本", style = TextStyle(color = Colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold))
        }
        Spacer(GlanceModifier.height(6.dp))
        Text(
            text = summary.headline,
            style = TextStyle(color = Colors.text, fontSize = 16.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Spacer(GlanceModifier.height(8.dp))

        val rows = if (summary.allDone) emptyList() else summary.partsLeft.take(maxRows)
        if (rows.isEmpty()) {
            Text(
                text = "Come back tomorrow for your reviews",
                style = TextStyle(color = Colors.quiet, fontSize = 13.sp)
            )
        }
        rows.forEach { part ->
            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier.size(30.dp).cornerRadius(9.dp).background(Colors.tile),
                    contentAlignment = Alignment.Center
                ) {
                    Text(part.glyph, style = TextStyle(color = Colors.text, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                }
                Spacer(GlanceModifier.width(10.dp))
                Column {
                    Text(
                        text = part.title,
                        style = TextStyle(color = Colors.text, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Text(
                        text = part.detail,
                        style = TextStyle(color = Colors.quiet, fontSize = 12.sp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        Eyebrow()
        Spacer(GlanceModifier.defaultWeight())
        Text(text, style = TextStyle(color = Colors.text, fontSize = 14.sp, fontWeight = FontWeight.Bold))
    }
}
