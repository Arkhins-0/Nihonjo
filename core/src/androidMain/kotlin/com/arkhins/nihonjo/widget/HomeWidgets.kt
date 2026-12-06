package com.arkhins.nihonjo.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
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
import androidx.glance.unit.ColorProvider

/** Adds the kanji of the day to the launcher's widget list. */
class KanjiOfTheDayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = KanjiOfTheDayWidget()
}

/** Adds the word of the day to the launcher's widget list. */
class WordOfTheDayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = WordOfTheDayWidget()
}

/** Adds the reviews left to the launcher's widget list. */
class ReviewsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ReviewsWidget()
}

/** Adds the streak to the launcher's widget list. */
class StreakWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = StreakWidget()
}

/** A kanji of the learner's level each day: big on a red tile, with its readings and meaning. */
class KanjiOfTheDayWidget : NihonjoWidget() {

    @Composable
    override fun Content(data: WidgetData) {
        val kanji = data.kanji
        if (kanji == null) {
            Unavailable("字", WidgetColors.kanji, "KANJI OF THE DAY", "Open Nihonjo to get one")
            return
        }
        val roomy = isRoomy()
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.Top) {
                GlyphTile(kanji.kanji, WidgetColors.kanji, if (roomy) 64 else 46)
                Spacer(GlanceModifier.width(8.dp))
                Column {
                    Text(
                        "KANJI",
                        style = TextStyle(color = WidgetColors.kanji, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Text(
                        kanji.level,
                        style = TextStyle(color = WidgetColors.quiet, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        maxLines = 1
                    )
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            Text(
                kanji.meaning,
                style = TextStyle(color = WidgetColors.text, fontSize = if (roomy) 16.sp else 14.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            if (kanji.readings.isNotEmpty()) {
                Text(
                    kanji.readings,
                    style = TextStyle(color = WidgetColors.quiet, fontSize = if (roomy) 14.sp else 12.sp),
                    maxLines = 1
                )
            }
        }
    }
}

/** The Search tab's word of the day: the word big, its reading and meaning, in words blue. */
class WordOfTheDayWidget : NihonjoWidget() {

    @Composable
    override fun Content(data: WidgetData) {
        val word = data.word
        if (word == null) {
            Unavailable("語", WidgetColors.words, "WORD OF THE DAY", "Open Nihonjo to get one")
            return
        }
        val roomy = isRoomy()
        Column(modifier = GlanceModifier.fillMaxSize()) {
            WidgetHeader("語", WidgetColors.words, "WORD OF THE DAY")
            Spacer(GlanceModifier.defaultWeight())
            Text(
                word.written,
                style = TextStyle(color = WidgetColors.words, fontSize = if (roomy) 30.sp else 20.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            word.reading?.let {
                Text(it, style = TextStyle(color = WidgetColors.quiet, fontSize = if (roomy) 14.sp else 12.sp), maxLines = 1)
            }
            Text(
                word.meaning,
                style = TextStyle(color = WidgetColors.text, fontSize = if (roomy) 15.sp else 13.sp, fontWeight = FontWeight.Bold),
                maxLines = if (roomy) 2 else 1
            )
        }
    }
}

/** The reviews due now, big, then split into kanji and words on their colour tiles. */
class ReviewsWidget : NihonjoWidget() {

    @Composable
    override fun Content(data: WidgetData) {
        val roomy = isRoomy()
        Column(modifier = GlanceModifier.fillMaxSize()) {
            WidgetHeader("復", WidgetColors.kanji, "REVIEWS")
            Spacer(GlanceModifier.defaultWeight())
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "${data.reviewsDue}",
                    style = TextStyle(color = WidgetColors.text, fontSize = if (roomy) 44.sp else 30.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
                Spacer(GlanceModifier.width(5.dp))
                Text(
                    if (data.reviewsDue == 0) "all done" else "left",
                    style = TextStyle(color = WidgetColors.quiet, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    modifier = GlanceModifier.padding(bottom = 6.dp)
                )
            }
            Spacer(GlanceModifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CountChip("字", WidgetColors.kanji, data.kanjiDue)
                Spacer(GlanceModifier.width(8.dp))
                CountChip("語", WidgetColors.words, data.wordsDue)
                if (data.kanaDue > 0) {
                    Spacer(GlanceModifier.width(8.dp))
                    CountChip("あ", WidgetColors.skill, data.kanaDue)
                }
            }
        }
    }
}

/** The days in a row studied, big, with the last seven days as dots. */
class StreakWidget : NihonjoWidget() {

    @Composable
    override fun Content(data: WidgetData) {
        val roomy = isRoomy()
        Column(modifier = GlanceModifier.fillMaxSize()) {
            WidgetHeader("続", WidgetColors.skill, "STREAK")
            Spacer(GlanceModifier.defaultWeight())
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "${data.streak}",
                    style = TextStyle(color = WidgetColors.skill, fontSize = if (roomy) 44.sp else 30.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
                Spacer(GlanceModifier.width(5.dp))
                Text(
                    if (data.streak == 1) "day" else "days",
                    style = TextStyle(color = WidgetColors.quiet, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    modifier = GlanceModifier.padding(bottom = 6.dp)
                )
            }
            Spacer(GlanceModifier.height(6.dp))
            WeekDots(data.lastWeek, dotSize = if (roomy) 12 else 8)
        }
    }
}

/** A small colour tile and a number beside it: "字 12". */
@Composable
fun CountChip(glyph: String, color: ColorProvider, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlyphTile(glyph, color, 18)
        Spacer(GlanceModifier.width(4.dp))
        Text("$count", style = TextStyle(color = WidgetColors.text, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

/** The last seven days as dots, today last: teal when studied, faint when not. */
@Composable
fun WeekDots(days: List<Boolean>, dotSize: Int) {
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        days.forEachIndexed { index, studied ->
            if (index > 0) Spacer(GlanceModifier.width((dotSize * 0.4f).dp))
            Box(
                modifier = GlanceModifier.size(dotSize.dp)
                    .cornerRadius((dotSize / 2f).dp)
                    .background(if (studied) WidgetColors.skill else WidgetColors.track)
            ) {}
        }
    }
}

/** The card when its part of the data is missing: the header and one plain line. */
@Composable
private fun Unavailable(glyph: String, color: ColorProvider, label: String, line: String) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        WidgetHeader(glyph, color, label)
        Spacer(GlanceModifier.defaultWeight())
        Text(line, style = TextStyle(color = WidgetColors.text, fontSize = 13.sp, fontWeight = FontWeight.Bold))
    }
}
