package com.arkhins.nihonjo.presentation.screen.main.screen.league

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.AccountManager
import com.arkhins.nihonjo.core.AccountState
import com.arkhins.nihonjo.core.ApiLeague
import com.arkhins.nihonjo.core.ApiLeagueMember
import com.arkhins.nihonjo.core.league.LeagueManager
import com.arkhins.nihonjo.core.league.LeagueState
import com.arkhins.nihonjo.core.time.TimeUtils
import kotlinx.datetime.toLocalDateTime
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStatCard
import com.arkhins.nihonjo.presentation.common.editorial.PartRow
import com.arkhins.nihonjo.presentation.common.editorial.SoftNote
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.tintCard
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.SideGroup
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.ui.cardSide
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePrimaryButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseTonalButton
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.koin.compose.koinInject

/** The league's colour: teal, like "Your weeks" on Progress. */
private val LeagueTint = StudyTint.Skill

/**
 * The weekly league: off until the learner joins. Once joined, this week's reviews go up as points
 * and the page shows their league of up to 30 learners: rank, photo, first name and points.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeagueScreen(mainNavigationState: MainNavigationState) {
    val league = koinInject<LeagueManager>()
    val accountManager = koinInject<AccountManager>()
    val signedOut = accountManager.state.collectAsState().value is AccountState.LoggedOut
    val state by league.state.collectAsState()
    val scope = rememberCoroutineScope()

    // Again when the account signs in or out while the page is open.
    LaunchedEffect(signedOut) { league.refresh() }

    var pulling by remember { mutableStateOf(false) }
    val haptic = rememberHaptic()
    PullToRefreshBox(
        isRefreshing = pulling,
        onRefresh = {
            haptic(Haptic.Step)
            scope.launch {
                pulling = true
                league.refresh(force = true)
                pulling = false
            }
        }
    ) {
    EditorialPage(
        title = "Weekly league",
        glyph = "競",
        eyebrow = "Your reviews this week, side by side",
        onBack = { mainNavigationState.navigateBack() }
    ) {
        when (val current = state) {
            LeagueState.Loading -> EditorialNote("Loading the league…")

            LeagueState.SignedOut -> SignedOutCard(
                onAccount = { mainNavigationState.navigate(MainDestination.Account()) }
            )

            LeagueState.NotJoined -> JoinCard(
                joined = false,
                onChange = { scope.launch { league.join() } }
            )

            is LeagueState.Joined -> {
                Standings(current.league, league)
                JoinCard(joined = true, onChange = { scope.launch { league.leave() } })
            }

            is LeagueState.Failed -> {
                SoftNote(
                    text = current.message,
                    tint = StudyTint.Neutral,
                    modifier = Modifier.padding(horizontal = EditorialMargin, vertical = 8.dp)
                )
                CourseTonalButton(
                    text = "Try again",
                    onClick = { scope.launch { league.refresh() } },
                    modifier = Modifier.padding(horizontal = EditorialMargin)
                )
                current.last?.let { Standings(it, league) }
            }
        }
    }
    }
}

/** The way into the league from Progress, under "Your weeks". */
@Composable
fun LeagueEntryRow(margin: Dp, onClick: () -> Unit) {
    SideGroup(cardSide(margin), Modifier.padding(top = 12.dp)) {
        ListRow(
            glyph = "競",
            title = "Weekly league",
            detail = "Your reviews this week beside up to 29 other learners",
            color = LeagueTint.block,
            onClick = onClick
        )
    }
}

@Composable
private fun SignedOutCard(onAccount: () -> Unit) {
    EditorialSection("Join", "参加")
    Column(
        modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp).fillMaxWidth()
            .plainCard(RoundedCornerShape(26.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "The weekly league needs an account",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Sign in with Google or email on the account page, then come back here to join. " +
                    "The league shows your first name and photo, so it is never on without you choosing it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CoursePrimaryButton(text = "Open the account page", onClick = onAccount, color = LeagueTint.color)
    }
}

/** The opt-in, said plainly, with its switch: off until the learner turns it on. */
@Composable
private fun JoinCard(joined: Boolean, onChange: () -> Unit) {
    val haptic = rememberHaptic()
    EditorialSection(if (joined) "Your place" else "Join", "参加")
    Row(
        modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp).fillMaxWidth()
            .plainCard(RoundedCornerShape(26.dp))
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (joined) "In the weekly league" else "Join the weekly league",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Your first name, photo and weekly reviews are shown to up to 29 other learners. " +
                        "Leave any time; leaving removes them.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = joined,
            onCheckedChange = { haptic(Haptic.Tick); onChange() },
            colors = SwitchDefaults.colors(checkedTrackColor = LeagueTint.color)
        )
    }
    if (!joined) {
        EditorialNote(
            "Each week you are put in a league of up to 30 learners. Your points are the reviews you do " +
                    "that week, the same count as \"Your weeks\" on Progress. Leagues start again every Monday."
        )
    }
}

/** The week (its end) and my rank the last time the table was shown. */
private var lastSeenRank: Pair<Long, Int>? = null

/** My rank, points and the days left, then the whole league with my row in the league's colour. */
@Composable
private fun Standings(table: ApiLeague, league: LeagueManager) {
    val timeUtils = koinInject<TimeUtils>()
    val me = table.members.firstOrNull { it.me }
    val timeLeft = timeLeft(table.endsAt, timeUtils.now().toEpochMilliseconds())
    val endsAt = endsAtText(table.endsAt)
    // Moving up the table since it was last seen (this week, while the app is open) gives a little buzz.
    val haptic = rememberHaptic()
    LaunchedEffect(me?.rank, table.endsAt) {
        val rank = me?.rank ?: return@LaunchedEffect
        val seen = lastSeenRank?.takeIf { it.first == table.endsAt }?.second
        if (seen != null && rank < seen) haptic(Haptic.RankUp)
        lastSeenRank = table.endsAt to rank
    }

    // The hero: my rank very big, with my points and the time left beside it.
    HeroBlock(
        color = LeagueTint.block,
        modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp),
        art = "競"
    ) {
        BlockEyebrow("Your rank")
        Text(
            text = me?.let { "#${it.rank}" } ?: "–",
            fontSize = 76.sp,
            lineHeight = 80.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-2.5).sp,
            color = Color.White,
            maxLines = 1
        )
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(36.dp)) {
            Figure("${me?.points ?: 0}", "Points", color = Color.White, labelColor = Color.White.copy(alpha = 0.86f))
            Figure(timeLeft.first, timeLeft.second, color = Color.White, labelColor = Color.White.copy(alpha = 0.86f))
        }
    }

    EditorialSection(
        english = "This week's league",
        japanese = "順位",
        trailing = {
            if (table.members.isNotEmpty()) {
                EditorialChip(text = "${table.members.size} ${if (table.members.size == 1) "learner" else "learners"}")
            }
        }
    )
    if (table.members.isEmpty()) {
        EditorialNote("You join this week's league with your first review of the week. It $endsAt.")
        return
    }
    ListGroup {
        table.members.forEach { member -> MemberRow(member, league) }
    }
    EditorialNote(
        if (table.members.size < 20) "More learners join as the week goes on. Points are this week's reviews. " +
                "This league $endsAt."
        else "Points are this week's reviews. This league $endsAt, then a new one starts."
    )
}

@Composable
private fun MemberRow(member: ApiLeagueMember, league: LeagueManager) {
    val shape = RoundedCornerShape(18.dp)
    // My own row stands out on a faint wash of the league's colour; the others sit on the card.
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 6.dp)
            .then(if (member.me) Modifier.tintCard(LeagueTint.color, shape) else Modifier)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "${member.rank}",
            modifier = Modifier.width(28.dp),
            textAlign = TextAlign.Center,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = when (member.rank) {
                1 -> StudyTint.Grammar.color
                2 -> StudyTint.Words.color
                3 -> StudyTint.Kanji.color
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        Avatar(member, league)
        Text(
            text = if (member.me) "${member.name} (you)" else member.name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (member.me) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${member.points}",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = if (member.me) LeagueTint.color else MaterialTheme.colorScheme.onSurface
        )
    }
}

/** The account photo in a circle; the first letter of the name on a soft circle until it loads, or if there is none. */
@OptIn(ExperimentalResourceApi::class)
@Composable
private fun Avatar(member: ApiLeagueMember, league: LeagueManager) {
    val photo by produceState<ImageBitmap?>(null, member.photo) {
        value = member.photo?.let { url ->
            league.loadPhoto(url)?.let { bytes -> runCatching { bytes.decodeToImageBitmap() }.getOrNull() }
        }
    }
    val size = 40.dp
    val loaded = photo
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape)
        )
    } else {
        val tint = if (member.me) LeagueTint else StudyTint.Neutral
        Box(
            modifier = Modifier.size(size).clip(CircleShape)
                .background(if (member.me) tint.block else tint.color.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = member.name.take(1).uppercase(),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = if (member.me) Color.White else tint.color
            )
        }
    }
}

/**
 * The time until the week ends, as a stat (value to label): whole days counting today (7 on Monday),
 * then hours in the last 24 hours ("5" "Hours left"), then minutes in the last hour.
 */
private fun timeLeft(endsAt: Long, now: Long): Pair<String, String> {
    val minute = 60_000L
    val hour = 60 * minute
    val day = 24 * hour
    val left = (endsAt - now).coerceAtLeast(0L)
    return when {
        left > day -> {
            val days = ((left + day - 1) / day).toInt().coerceIn(2, 7)
            "$days" to "Days left"
        }
        left > hour -> {
            val hours = ((left + hour - 1) / hour).toInt().coerceIn(2, 24)
            "$hours" to "Hours left"
        }
        else -> {
            val minutes = ((left + minute - 1) / minute).toInt().coerceIn(1, 60)
            "$minutes" to if (minutes == 1) "Minute left" else "Minutes left"
        }
    }
}

/** When the week ends in the phone's own time zone: "ends Monday 05:30". */
private fun endsAtText(endsAt: Long): String {
    val local = kotlinx.datetime.Instant.fromEpochMilliseconds(endsAt)
        .toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault())
    val weekday = local.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
    val time = "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
    return "ends $weekday $time"
}
