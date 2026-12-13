package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.arkhins.nihonjo.presentation.common.share.rememberImageSharer
import com.arkhins.nihonjo.presentation.common.editorial.softCard
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.SharePictureSheet
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.charts.ShareTemplate
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.common.editorial.ColorBurst
import org.koin.compose.koinInject
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.CourseDashboard
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily

/**
 * One stamp to collect: a seal with its [glyph], earned once [reached] gets to [goal].
 * [caption] names it under the seal ("7 days"), [tint] colours it once earned.
 */
class Stamp(
    val glyph: String,
    val caption: String,
    val tint: StudyTint,
    val reached: Int,
    val goal: Int
) {
    val earned: Boolean get() = reached >= goal
}

/**
 * The stamps of the course: streaks, kanji, words, grammar, reading and each level learned.
 * Counts are of cards started in any practice, as on the level tiles.
 */
fun CourseDashboard.stamps(): List<Stamp> {
    val kanji = levels.sumOf { it.kanjiStarted }
    val words = levels.sumOf { it.vocabStarted }
    val grammar = levels.sumOf { it.grammarLearned }
    val reading = levels.sumOf { it.readingDone }
    val best = maxOf(longestStreak, streak)
    return buildList {
        // Each stamp shows its number in kanji; the first of a kind shows the kind itself.
        listOf(1 to "初", 3 to "三", 7 to "七", 30 to "三十", 100 to "百", 365 to "年").forEach { (days, glyph) ->
            add(Stamp(glyph, if (days == 1) "First day" else "$days-day streak", StudyTint.Dialogue, best, days))
        }
        listOf(1 to "字", 10 to "十", 100 to "百", 500 to "五百", 1000 to "千", 2000 to "二千").forEach { (goal, glyph) ->
            add(Stamp(glyph, if (goal == 1) "First kanji" else "$goal kanji", StudyTint.Kanji, kanji, goal))
        }
        listOf(1 to "語", 50 to "五十", 500 to "五百", 2000 to "二千", 5000 to "五千").forEach { (goal, glyph) ->
            add(Stamp(glyph, if (goal == 1) "First word" else "$goal words", StudyTint.Words, words, goal))
        }
        listOf(1 to "法", 10 to "十", 100 to "百", 300 to "三百").forEach { (goal, glyph) ->
            add(Stamp(glyph, if (goal == 1) "First grammar" else "$goal grammar", StudyTint.Grammar, grammar, goal))
        }
        listOf(1 to "読", 25 to "二十五", 100 to "百").forEach { (goal, glyph) ->
            add(Stamp(glyph, if (goal == 1) "First reading" else "$goal readings", StudyTint.Sentences, reading, goal))
        }
        // A level counts as learned once the course has moved past it.
        levels.forEach { progress ->
            val done = progress.level.number > currentLevel.number
            add(Stamp(progress.level.label, "${progress.level.label} learned", levelTint(progress.level.label), if (done) 1 else 0, 1))
        }
    }
}

/**
 * The stamps as seals four to a row, the earned ones stamped in colour and a little askew, the
 * rest as faint dashed rings with how far there is to go.
 */
@Composable
fun StampsSection(dashboard: CourseDashboard, margin: Dp) {
    val stamps = remember(dashboard) { dashboard.stamps() }
    val earned = stamps.count { it.earned }
    // Stamps earned since they were last shown: marked "New" and greeted with a burst, once.
    val preferences = koinInject<PreferencesContract.AppPreferences>()
    var fresh by remember { mutableStateOf(emptySet<String>()) }
    // An earned stamp tapped: shown as a picture to share.
    var sharing by remember { mutableStateOf<Stamp?>(null) }
    val canShare = rememberImageSharer().available
    val haptic = rememberHaptic()
    LaunchedEffect(stamps) {
        val seen = preferences.seenStamps.get().toSet()
        val now = stamps.filter { it.earned }.map { it.caption }
        val new = now.filterNot { it in seen }
        if (new.isNotEmpty()) {
            fresh = fresh + new
            // A new stamp is a milestone: felt as well as seen.
            haptic(Haptic.Success)
            preferences.seenStamps.set((seen + now).toList())
        }
    }
    Box {
    Column {
        EditorialSection(
            english = "Stamps",
            japanese = "印",
            margin = margin,
            trailing = {
                Text(
                    text = "$earned of ${stamps.size}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
        // Earned first, so a new one is easy to find.
        val ordered = stamps.filter { it.earned } + stamps.filterNot { it.earned }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = margin),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ordered.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { stamp ->
                        StampSeal(
                            stamp = stamp,
                            seed = stamps.indexOf(stamp),
                            new = stamp.caption in fresh,
                            modifier = Modifier.weight(1f),
                            onClick = if (stamp.earned && canShare) {
                                { haptic(Haptic.Tick); sharing = stamp }
                            } else null
                        )
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    if (fresh.isNotEmpty()) ColorBurst(key = fresh, originY = 0.2f, waves = 2)
    }
    sharing?.let { stamp ->
        val seed = stamps.indexOf(stamp)
        SharePictureSheet(
            fileName = "nihonjo-stamp-" + stamp.caption.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-'),
            onDismiss = { sharing = null }
        ) {
            ShareTemplate(
                eyebrow = "Stamp earned",
                eyebrowJapanese = "印",
                title = stamp.caption,
                glyph = stamp.glyph.take(1),
                summary = "One of ${stamps.size} stamps in the JLPT course · $earned earned so far"
            ) {
                Box(
                    Modifier.fillMaxWidth().softCard(stamp.tint, RoundedCornerShape(22.dp)).padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    StampSeal(stamp = stamp, seed = seed, new = false, sealSize = 150.dp, showCaption = false)
                }
            }
        }
    }
}

/** One seal: a double ring with the glyph inside, like an ink stamp on paper. */
@Composable
private fun StampSeal(
    stamp: Stamp,
    seed: Int,
    new: Boolean,
    modifier: Modifier = Modifier,
    sealSize: Dp = 64.dp,
    showCaption: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val color = if (stamp.earned) stamp.tint.color else MaterialTheme.colorScheme.outlineVariant
    // Each earned stamp leans its own way, as stamps pressed by hand do.
    val tilt = if (stamp.earned) listOf(-9f, 6f, -4f, 10f, -7f, 3f)[seed % 6] else 0f
    // The seal is drawn for 64 dp and scaled with it, so a shared stamp looks the same, only bigger.
    val scale = sealSize.value / 64f
    Column(
        modifier.then(if (onClick != null) Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(sealSize).rotate(tilt), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2
                val center = Offset(size.width / 2, size.height / 2)
                if (stamp.earned) {
                    drawCircle(color.copy(alpha = 0.12f), radius, center)
                    drawCircle(color, radius - 2.dp.toPx() * scale, center, style = Stroke(3.dp.toPx() * scale))
                    drawCircle(color, radius - 7.dp.toPx() * scale, center, style = Stroke(1.2.dp.toPx() * scale))
                } else {
                    drawCircle(
                        color, radius - 2.dp.toPx(), center,
                        style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
                    )
                }
            }
            Text(
                text = stamp.glyph,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = when (stamp.glyph.length) { 1 -> 26.sp; 2 -> 19.sp; else -> 14.sp } * scale,
                color = color,
                modifier = Modifier.alpha(if (stamp.earned) 1f else 0.8f)
            )
        }
        if (!showCaption) return@Column
        if (new) {
            Text(
                text = "New",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(top = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(stamp.tint.color)
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
        Text(
            text = stamp.caption,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (stamp.earned) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp)
        )
        if (!stamp.earned && stamp.goal > 1) {
            Text(
                text = "${stamp.reached.coerceAtMost(stamp.goal)} / ${stamp.goal}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center
            )
        }
    }
}
