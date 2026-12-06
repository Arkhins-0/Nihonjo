package com.arkhins.nihonjo.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.arkhins.nihonjo.core.R

/**
 * A Nihonjo home-screen widget: the rounded card in the app's colours, filled from the shared
 * [WidgetDataLoader]. Tapping it opens the app. Each widget only says what goes on the card.
 */
abstract class NihonjoWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = WidgetDataLoader.load()
        val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)
        provideContent {
            WidgetCard(openApp) {
                if (data == null) NotReady() else Content(data)
            }
        }
    }

    /** What goes on the card, filling it. */
    @Composable
    abstract fun Content(data: WidgetData)
}

/** The colours from res/values and res/values-night, so the cards follow the phone's dark mode. */
object WidgetColors {
    val card = ColorProvider(R.color.study_widget_card)
    val text = ColorProvider(R.color.study_widget_text)
    val quiet = ColorProvider(R.color.study_widget_quiet)
    val onTile = ColorProvider(R.color.study_widget_on_tile)
    val track = ColorProvider(R.color.study_widget_track)
    val kanji = ColorProvider(R.color.study_widget_kanji)
    val words = ColorProvider(R.color.study_widget_words)
    val grammar = ColorProvider(R.color.study_widget_grammar)
    val sentences = ColorProvider(R.color.study_widget_sentences)
    val skill = ColorProvider(R.color.study_widget_skill)

    /** A Today part's colour, by its kanji, as the Study tab colours its parts. */
    fun forPart(glyph: String): ColorProvider = when (glyph) {
        "字", "書", "自", "あ", "か" -> kanji
        "語", "単" -> words
        "文" -> grammar
        "読" -> sentences
        else -> skill
    }
}

/** True when the card has room for bigger type: most 2x2 cells and up; false at the 110dp minimum. */
@Composable
fun isRoomy(): Boolean = LocalSize.current.let { it.width >= 150.dp && it.height >= 150.dp }

@Composable
private fun WidgetCard(openApp: Intent?, content: @Composable () -> Unit) {
    Box(
        modifier = GlanceModifier.fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(24.dp)
            .background(WidgetColors.card)
            .then(if (openApp != null) GlanceModifier.clickable(actionStartActivity(openApp)) else GlanceModifier)
            .padding(12.dp)
    ) {
        content()
    }
}

/** A solid colour tile with a white kanji, like the Study tab's part cards. */
@Composable
fun GlyphTile(glyph: String, color: ColorProvider, tileSize: Int) {
    Box(
        modifier = GlanceModifier.size(tileSize.dp).cornerRadius((tileSize * 0.3f).dp).background(color),
        contentAlignment = Alignment.Center
    ) {
        Text(
            glyph,
            style = TextStyle(color = WidgetColors.onTile, fontSize = (tileSize * 0.55f).sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
    }
}

/** The card's top line: its tile and a short label in capitals. */
@Composable
fun WidgetHeader(glyph: String, color: ColorProvider, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlyphTile(glyph, color, 22)
        Spacer(GlanceModifier.width(7.dp))
        Text(label, style = TextStyle(color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

@Composable
private fun NotReady() {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        WidgetHeader("日", WidgetColors.kanji, "NIHONJO")
        Spacer(GlanceModifier.defaultWeight())
        Text("Open Nihonjo to start", style = TextStyle(color = WidgetColors.text, fontSize = 14.sp, fontWeight = FontWeight.Bold))
    }
}
