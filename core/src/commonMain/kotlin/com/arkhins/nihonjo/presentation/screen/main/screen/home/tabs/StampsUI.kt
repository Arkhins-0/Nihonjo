package com.arkhins.nihonjo.presentation.screen.main.screen.home.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import androidx.compose.foundation.clickable
import com.arkhins.nihonjo.presentation.common.share.rememberImageSharer
import com.arkhins.nihonjo.presentation.common.editorial.GlyphTile
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.cardSide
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
    val goal: Int,
    /** What was done for it, as said on its shared picture: "7 days in a row". */
    val deed: String = caption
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
            add(Stamp(glyph, if (days == 1) "First day" else "$days-day streak", StudyTint.Dialogue, best, days,
                deed = if (days == 1) "The first day of study" else "$days days of study in a row"))
        }
        listOf(1 to "字", 10 to "十", 100 to "百", 500 to "五百", 1000 to "千", 2000 to "二千").forEach { (goal, glyph) ->
            add(Stamp(glyph, if (goal == 1) "First kanji" else "$goal kanji", StudyTint.Kanji, kanji, goal,
                deed = if (goal == 1) "The first kanji learned" else "$goal kanji learned"))
        }
        listOf(1 to "語", 50 to "五十", 500 to "五百", 2000 to "二千", 5000 to "五千").forEach { (goal, glyph) ->
            add(Stamp(glyph, if (goal == 1) "First word" else "$goal words", StudyTint.Words, words, goal,
                deed = if (goal == 1) "The first word learned" else "$goal words learned"))
        }
        listOf(1 to "法", 10 to "十", 100 to "百", 300 to "三百").forEach { (goal, glyph) ->
            add(Stamp(glyph, if (goal == 1) "First grammar" else "$goal grammar", StudyTint.Grammar, grammar, goal,
                deed = if (goal == 1) "The first grammar point learned" else "$goal grammar points learned"))
        }
        listOf(1 to "読", 25 to "二十五", 100 to "百").forEach { (goal, glyph) ->
            add(Stamp(glyph, if (goal == 1) "First reading" else "$goal readings", StudyTint.Sentences, reading, goal,
                deed = if (goal == 1) "The first reading passage read" else "$goal reading passages read"))
        }
        // A level counts as learned once the course has moved past it.
        levels.forEach { progress ->
            val done = progress.level.number > currentLevel.number
            add(Stamp(progress.level.label, "${progress.level.label} learned", levelTint(progress.level.label), if (done) 1 else 0, 1,
                deed = "Every part of JLPT ${progress.level.label} learned"))
        }
    }
}

/**
 * The stamps as kanji tiles four to a row in one card, the earned ones in their colour and a little
 * askew, the rest grey with how far there is to go.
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = cardSide(margin))
                .plainCard().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                // The stamp itself is the picture: no faint kanji behind the title to crowd it.
                glyph = "",
                summary = "A stamp of the JLPT course"
            ) {
                StampPicture(stamp = stamp, seed = seed, earned = earned, of = stamps.size)
            }
        }
    }
}

/**
 * A stamp as the picture that is shared: one solid block in the stamp's colour, the seal pressed
 * on it in white with its kanji in the colour, what was done for it, and how many of the stamps
 * are earned as a row of marks.
 */
@Composable
private fun StampPicture(stamp: Stamp, seed: Int, earned: Int, of: Int) {
    val color = stamp.tint.block
    val tilt = listOf(-9f, 6f, -4f, 10f, -7f, 3f)[seed % 6]
    HeroBlock(color = color) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // The seal: a white tile inside a thin white frame, leaning as a stamp pressed by hand does.
            Box(
                modifier = Modifier.size(156.dp).rotate(tilt)
                    .border(2.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(46.dp))
                    .padding(10.dp)
                    .clip(RoundedCornerShape(38.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stamp.glyph,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = when (stamp.glyph.length) { 1 -> 76.sp; 2 -> 50.sp; else -> 36.sp },
                    maxLines = 1,
                    softWrap = false,
                    color = color
                )
            }
            Text(
                text = stamp.deed,
                fontSize = 22.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 22.dp)
            )
            // Every stamp of the course as a mark: the earned ones white.
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                repeat(of) { i ->
                    Box(
                        Modifier.weight(1f).height(6.dp).clip(CircleShape)
                            .background(Color.White.copy(alpha = if (i < earned) 1f else 0.28f))
                    )
                }
            }
            Text(
                text = "$earned of $of stamps earned",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.86f),
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

/** One stamp: a solid kanji tile in its colour once earned, grey until then, like a seal pressed on paper. */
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
    // Each earned stamp leans its own way, as stamps pressed by hand do.
    val tilt = if (stamp.earned) listOf(-9f, 6f, -4f, 10f, -7f, 3f)[seed % 6] else 0f
    // The glyph is sized for 64 dp and scaled with the tile, so a shared stamp looks the same, only bigger.
    val scale = sealSize.value / 64f
    Column(
        modifier.then(if (onClick != null) Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick) else Modifier)
            // Room above the tile for the corner its tilt lifts: without it the press area's
            // clip cut that corner off flat.
            .then(if (showCaption) Modifier.padding(top = 8.dp, bottom = 2.dp) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GlyphTile(
            glyph = stamp.glyph,
            color = stamp.tint.block,
            size = sealSize,
            modifier = Modifier.rotate(tilt),
            locked = !stamp.earned,
            fontSize = when (stamp.glyph.length) { 1 -> 28.sp; 2 -> 21.sp; else -> 16.sp } * scale
        )
        if (!showCaption) return@Column
        if (new) {
            Text(
                text = "New",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(top = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(stamp.tint.block)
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
