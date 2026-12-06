package com.arkhins.nihonjo.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.arkhins.nihonjo.core.course.TodaySummary

/** Adds the Today widget to the launcher's widget list. */
class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = TodayWidget()
}

/**
 * How much of today's study is left, in the Study tab's parts: the number left and a yellow
 * bar of the day so far, or a green 済 when all is done. Made taller, it lists the parts left.
 */
class TodayWidget : NihonjoWidget() {

    @Composable
    override fun Content(data: WidgetData) {
        val today = data.today
        val roomy = isRoomy()
        val tall = LocalSize.current.height >= 230.dp
        Column(modifier = GlanceModifier.fillMaxSize()) {
            WidgetHeader("今", WidgetColors.grammar, "TODAY")
            if (tall && !today.allDone) {
                Spacer(GlanceModifier.height(8.dp))
                today.partsLeft.take(4).forEach { PartLine(it) }
            }
            Spacer(GlanceModifier.defaultWeight())
            if (today.allDone) AllDone(roomy) else PartsLeft(data, roomy)
        }
    }
}

/** "3 parts left", the day's bar, and what comes next. */
@Composable
private fun PartsLeft(data: WidgetData, roomy: Boolean) {
    val left = data.today.partsLeft
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            "${left.size}",
            style = TextStyle(color = WidgetColors.text, fontSize = if (roomy) 44.sp else 28.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Spacer(GlanceModifier.width(5.dp))
        Text(
            if (left.size == 1) "part left" else "parts left",
            style = TextStyle(color = WidgetColors.quiet, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
            modifier = GlanceModifier.padding(bottom = if (roomy) 8.dp else 5.dp)
        )
    }
    Spacer(GlanceModifier.height(4.dp))
    LinearProgressIndicator(
        progress = data.todayDone,
        modifier = GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(3.dp),
        color = WidgetColors.grammar,
        backgroundColor = WidgetColors.track
    )
    if (roomy) {
        Spacer(GlanceModifier.height(5.dp))
        Text(
            "${left.first().title} next",
            style = TextStyle(color = WidgetColors.quiet, fontSize = 12.sp, fontWeight = FontWeight.Medium),
            maxLines = 1
        )
    }
}

/** The green 済 tile and "All done today". */
@Composable
private fun AllDone(roomy: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlyphTile("済", WidgetColors.sentences, if (roomy) 48 else 36)
        Spacer(GlanceModifier.width(8.dp))
        Column {
            Text(
                "All done",
                style = TextStyle(color = WidgetColors.sentences, fontSize = if (roomy) 18.sp else 15.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Text("for today", style = TextStyle(color = WidgetColors.quiet, fontSize = 12.sp), maxLines = 1)
        }
    }
}

/** One part left, on its colour tile, with what is left of it. */
@Composable
private fun PartLine(part: TodaySummary.Part) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlyphTile(part.glyph, WidgetColors.forPart(part.glyph), 24)
        Spacer(GlanceModifier.width(8.dp))
        Column {
            Text(part.title, style = TextStyle(color = WidgetColors.text, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            Text(part.detail, style = TextStyle(color = WidgetColors.quiet, fontSize = 11.sp), maxLines = 1)
        }
    }
}
