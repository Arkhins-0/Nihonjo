package com.arkhins.nihonjo.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

/** Adds the all-in-one widget to the launcher's widget list. */
class StudyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = StudyWidget()
}

/**
 * All in one, for 4x2 cells: the kanji of the day on its red tile, the word of the day, then the
 * reviews left, the streak and what is left of today, each on its colour tile.
 */
class StudyWidget : NihonjoWidget() {

    @Composable
    override fun Content(data: WidgetData) {
        val roomy = isRoomy()
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            data.kanji?.let { kanji ->
                Column(modifier = GlanceModifier.width(if (roomy) 76.dp else 60.dp)) {
                    GlyphTile(kanji.kanji, WidgetColors.kanji, if (roomy) 76 else 60)
                    Spacer(GlanceModifier.height(4.dp))
                    Text(
                        kanji.meaning,
                        style = TextStyle(color = WidgetColors.text, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
                Spacer(GlanceModifier.width(10.dp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                data.word?.let { word ->
                    Text(
                        "WORD OF THE DAY",
                        style = TextStyle(color = WidgetColors.words, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Text(
                        word.written,
                        style = TextStyle(color = WidgetColors.words, fontSize = if (roomy) 26.sp else 20.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    word.reading?.let {
                        Text(it, style = TextStyle(color = WidgetColors.quiet, fontSize = 12.sp), maxLines = 1)
                    }
                    Text(
                        word.meaning,
                        style = TextStyle(color = WidgetColors.text, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        maxLines = if (roomy) 2 else 1
                    )
                }
            }
            Spacer(GlanceModifier.width(10.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                StatLine("復", WidgetColors.kanji, "${data.reviewsDue}", "reviews")
                Spacer(GlanceModifier.height(5.dp))
                StatLine("続", WidgetColors.skill, "${data.streak}", if (data.streak == 1) "day" else "days")
                Spacer(GlanceModifier.height(5.dp))
                val left = data.today.partsLeft.size
                if (left == 0) {
                    StatLine("済", WidgetColors.sentences, "Done", "today")
                } else {
                    StatLine("今", WidgetColors.grammar, "$left", if (left == 1) "part left" else "parts left")
                }
            }
        }
    }
}

/** One line of the all-in-one: a colour tile, a bold number and what it counts. */
@Composable
private fun StatLine(glyph: String, color: ColorProvider, value: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlyphTile(glyph, color, 22)
        Spacer(GlanceModifier.width(7.dp))
        Text(value, style = TextStyle(color = WidgetColors.text, fontSize = 16.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        Spacer(GlanceModifier.width(4.dp))
        Text(label, style = TextStyle(color = WidgetColors.quiet, fontSize = 11.sp), maxLines = 1)
    }
}
