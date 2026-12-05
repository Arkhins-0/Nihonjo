package com.arkhins.nihonjo.presentation.screen.main.screen.practice_common

import com.arkhins.nihonjo.presentation.common.SheetButton
import com.arkhins.nihonjo.presentation.common.editorial.ColorBurst
import androidx.compose.ui.zIndex
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesNewCardsOrder
import com.arkhins.nihonjo.practice_new_cards_config_first
import com.arkhins.nihonjo.practice_new_cards_config_last
import com.arkhins.nihonjo.practice_new_cards_config_mixed
import com.arkhins.nihonjo.practice_new_cards_config_subtitle
import com.arkhins.nihonjo.practice_new_cards_config_title
import com.arkhins.nihonjo.practice_summary_button
import com.arkhins.nihonjo.practice_summary_empty
import com.arkhins.nihonjo.practice_summary_header_reviews
import com.arkhins.nihonjo.practice_summary_header_time
import com.arkhins.nihonjo.practice_summary_item_insights
import com.arkhins.nihonjo.presentation.common.AppDropdownMenu
import com.arkhins.nihonjo.presentation.common.AppDropdownMenuItem
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.resources.string.StringResolveScope
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.theme.snapToBiggerContainerCrossfadeTransitionSpec
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/*
 * The parts every practice shares: the bar above it, the setup page before it
 * and the summary after it. Set in the app's editorial style: big titles with a
 * faint kanji behind, Japanese-labelled sections, bold rows, one rose button.
 */

private val PracticeContentMaxWidth = 600.dp

interface PracticeConfigurationCard

sealed interface PracticeToolbarState {

    object Idle : PracticeToolbarState

    object Configuration : PracticeToolbarState

    data class Review(
        val practiceQueueProgress: PracticeQueueProgress
    ) : PracticeToolbarState

}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeToolbar(
    state: State<PracticeToolbarState>,
    onUpButtonClick: () -> Unit,
    /** Over the end-of-practice page: green, so the celebration runs to the top. */
    celebrate: Boolean = false
) {
    // The setup page and the summary carry their own big title, so the bar only holds
    // the back button, plus the queue counts while practising.
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onUpButtonClick) {
                Icon(
                    Icons.Rounded.ArrowBackIosNew, "Back", Modifier.size(22.dp),
                    tint = if (celebrate) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
        },
        title = {},
        actions = {
            AnimatedContent(
                targetState = state.value,
                transitionSpec = snapToBiggerContainerCrossfadeTransitionSpec(),
                contentKey = { it is PracticeToolbarState.Review }
            ) {
                when (it) {
                    is PracticeToolbarState.Review -> {
                        val progress = it.practiceQueueProgress
                        PracticeProgressCounter(
                            pending = progress.pending,
                            repeat = progress.repeats,
                            completed = progress.completed
                        )
                    }

                    else -> {}
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = if (celebrate) CelebrationTop else MaterialTheme.colorScheme.background
        )
    )
}

/** What the card asks of you, as a small rose line above it, like a page's eyebrow. */
@Composable
fun PracticePrompt(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
    )
}

/** Cards left, cards coming back and cards finished, as three small pills. */
@Composable
fun PracticeProgressCounter(pending: Int, repeat: Int, completed: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentSize(align = Alignment.CenterEnd)
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CountPill(count = pending, color = MaterialTheme.extraColorScheme.pending, label = "Left")
        CountPill(count = repeat, color = MaterialTheme.extraColorScheme.due, label = "Again")
        CountPill(count = completed, color = MaterialTheme.extraColorScheme.success, label = "Done")
    }
}

@Composable
private fun CountPill(count: Int, color: Color, label: String) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .clearAndSetSemantics { contentDescription = "$label: $count" }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(
            text = count.toString(),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}


/** The page before a practice: what it is, how many cards, and how to run it. */
@Composable
fun PracticeConfigurationContainer(
    onClick: () -> Unit,
    practiceTypeMessage: String,
    content: @Composable ColumnScope.() -> Unit
) {

    Column(
        modifier = Modifier.fillMaxSize()
            .wrapContentWidth()
            .widthIn(max = PracticeContentMaxWidth)
            .padding(bottom = 16.dp)
    ) {

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
        ) {
            EditorialHeader(
                title = "Practice",
                glyph = "練",
                eyebrow = practiceTypeMessage,
                topPadding = 4.dp
            )
            content()
            Spacer(Modifier.height(16.dp))
        }

        EditorialStartButton(
            title = resolveString { commonPractice.configurationCompleteButton },
            detail = null,
            onClick = onClick
        )

    }

}

class PracticeConfigurationCardsSelectorState(
    val cardsCount: Int,
    val shuffle: MutableState<Boolean>,
    val newCardsOrder: MutableState<PreferencesNewCardsOrder>
) {
    val range = 1f..cardsCount.toFloat()
    val selectedCountFloatState = mutableStateOf(cardsCount.toFloat())
    val selectedCountIntState = derivedStateOf { selectedCountFloatState.value.roundToInt() }
    val selectedCountTextState = mutableStateOf(selectedCountIntState.value.toString())

    fun select(count: Int) {
        val value = count.toFloat().coerceIn(range)
        selectedCountFloatState.value = value
        selectedCountTextState.value = value.roundToInt().toString()
    }
}

/**
 * How many cards, in one card: a big number with fine steps and a slider, and the cards
 * themselves as small red tiles ([preview]), faint for the ones not picked. Under it one
 * grouped card of options: shuffle, where new cards go, then the practice's own [options].
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PracticeConfigurationItemsSelector(
    state: PracticeConfigurationCardsSelectorState,
    preview: List<String>? = null,
    options: @Composable ColumnScope.() -> Unit = {}
) {

    val selected = state.selectedCountIntState.value

    Column(Modifier.padding(top = 8.dp).practiceCard().padding(16.dp)) {

        Text(
            text = "CARDS",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                Text(
                    text = selected.toString(),
                    fontSize = 52.sp,
                    lineHeight = 56.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2).sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "  of ${state.cardsCount}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 9.dp)
                )
            }
            StepButton(Icons.Rounded.Remove, "Fewer", enabled = selected > 1) { state.select(selected - 1) }
            Spacer(Modifier.width(8.dp))
            StepButton(Icons.Rounded.Add, "More", enabled = selected < state.cardsCount) { state.select(selected + 1) }
        }

        if (state.cardsCount > 1) {
            val primary = MaterialTheme.colorScheme.primary
            val track = MaterialTheme.colorScheme.surfaceContainerHighest
            val background = MaterialTheme.colorScheme.surfaceContainerLowest
            Slider(
                value = state.selectedCountFloatState.value,
                onValueChange = {
                    state.selectedCountFloatState.value = it
                    state.selectedCountTextState.value = it.roundToInt().toString()
                },
                valueRange = state.range,
                // A thin rounded track with a round rose dot to drag, instead of Material's tall bar.
                thumb = {
                    Box(
                        Modifier.size(24.dp)
                            .clip(CircleShape)
                            .background(primary)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(background)
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(primary)
                    )
                },
                track = { sliderState ->
                    val fraction = (sliderState.value - sliderState.valueRange.start) /
                            (sliderState.valueRange.endInclusive - sliderState.valueRange.start).coerceAtLeast(1f)
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(track)) {
                        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(primary))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // The cards in practice order: picked ones as red tiles, the rest faint.
        if (!preview.isNullOrEmpty()) {
            val shown = preview.take(PreviewTilesShown)
            FlowRow(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                shown.forEachIndexed { index, character ->
                    val picked = index < selected
                    Box(
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (picked) StudyTint.Kanji.soft else MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = character,
                            fontSize = 17.sp,
                            fontFamily = MaterialTheme.japaneseFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (picked) StudyTint.Kanji.color else MaterialTheme.colorScheme.outline,
                            maxLines = 1
                        )
                    }
                }
                if (preview.size > shown.size) {
                    Text(
                        text = "+${preview.size - shown.size}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically).padding(start = 4.dp)
                    )
                }
            }
        }
    }

    Column(Modifier.padding(top = 12.dp).practiceCard().padding(vertical = 4.dp)) {

        PracticeConfigurationOption(
            title = resolveString { commonPractice.shuffleConfigurationTitle },
            subtitle = resolveString { commonPractice.shuffleConfigurationMessage },
            checked = state.shuffle.value,
            onChange = { state.shuffle.value = it },
            glyph = "混",
            tint = StudyTint.Dialogue
        )

        PracticeConfigurationEnumSelector(
            title = stringResource(Res.string.practice_new_cards_config_title),
            subtitle = stringResource(Res.string.practice_new_cards_config_subtitle),
            values = ScreenNewCardsOrder.entries,
            selected = ScreenNewCardsOrder.from(state.newCardsOrder.value),
            onSelected = { state.newCardsOrder.value = it.repoType },
            glyph = "新",
            tint = StudyTint.Words
        )

        options()
    }

}

/** How many cards the setup page shows as tiles; the rest are counted. */
private const val PreviewTilesShown = 40

/** A white card on the page, as the setup page's two cards are. */
@Composable
private fun Modifier.practiceCard(): Modifier {
    val shape = RoundedCornerShape(24.dp)
    return this.padding(horizontal = 16.dp)
        .fillMaxWidth()
        .clip(shape)
        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
}

@Composable
private fun StepButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier.size(44.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(22.dp),
            tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
        )
    }
}

enum class ScreenNewCardsOrder(
    stringResource: StringResource,
    val repoType: PreferencesNewCardsOrder
) : DisplayableEnum {

    First(Res.string.practice_new_cards_config_first, PreferencesNewCardsOrder.First),
    Last(Res.string.practice_new_cards_config_last, PreferencesNewCardsOrder.Last),
    Mixed(Res.string.practice_new_cards_config_mixed, PreferencesNewCardsOrder.Mixed);

    override val titleResolver: StringResolveScope<String> = { stringResource(stringResource) }

    companion object {
        fun from(repoType: PreferencesNewCardsOrder) = entries.first { it.repoType == repoType }
    }

}

@Composable
fun PracticeConfigurationOption(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    /** The option's small coloured icon tile: a kanji on its part's colour. */
    glyph: String? = null,
    tint: StudyTint = StudyTint.Neutral
) {

    PracticeConfigurationItem(
        title = title,
        subtitle = subtitle,
        onClick = { if (enabled) onChange(!checked) },
        glyph = glyph,
        tint = tint
    ) {

        Switch(
            checked = checked,
            onCheckedChange = { onChange(it) },
            colors = SwitchDefaults.colors(
                uncheckedTrackColor = MaterialTheme.colorScheme.background
            ),
            enabled = enabled
        )
    }

}

/** One setting in the options card: icon tile, bold title, quieter line under it, the control on the right. */
@Composable
private fun PracticeConfigurationItem(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    glyph: String? = null,
    tint: StudyTint = StudyTint.Neutral,
    content: @Composable RowScope.() -> Unit
) {

    Row(
        modifier = modifier
            .fillMaxWidth()
            .run { if (onClick != null) clickable(onClick = onClick) else this }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        if (glyph != null) {
            Box(
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tint.light),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = glyph,
                    fontSize = 15.sp,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        content()

    }

}

/** The current choice in a rounded pill that opens the list of choices. */
@Composable
private fun PracticeConfigurationDropDownButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            .widthIn(max = 150.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Icon(Icons.Rounded.UnfoldMore, null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
    }

}

interface DisplayableEnum {
    val titleResolver: StringResolveScope<String>
}

@Composable
fun <T> PracticeConfigurationEnumSelector(
    title: String,
    subtitle: String,
    values: List<T>,
    selected: T,
    onSelected: (T) -> Unit,
    glyph: String? = null,
    tint: StudyTint = StudyTint.Neutral
) where T : Enum<T>, T : DisplayableEnum {

    var expanded by remember { mutableStateOf(false) }

    PracticeConfigurationItem(
        title = title,
        subtitle = subtitle,
        onClick = { expanded = true },
        glyph = glyph,
        tint = tint
    ) {

        Box {

            PracticeConfigurationDropDownButton(
                text = resolveString(selected.titleResolver),
                onClick = { expanded = true }
            )

            AppDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                values.forEach {
                    AppDropdownMenuItem(
                        onClick = {
                            onSelected(it)
                            expanded = false
                        },
                        content = {
                            Text(
                                text = resolveString(it.titleResolver),
                                fontWeight = if (it == selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (it == selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    )
                }
            }
        }

    }

}

/**
 * The page after a practice, a green celebration: a big 完, how many cards were done, the
 * figures as tiles, a line saying when the cards come back, then every card, and a white Done.
 */
@Composable
fun PracticeSummaryContainer(
    practiceDuration: Duration,
    summaryItemsCount: Int,
    onFinishClick: () -> Unit,
    extraHeaderContent: @Composable RowScope.() -> Unit = {},
    /** Each card's label and when it comes back, for the tiles and the line under them. */
    comeBack: List<Pair<String, Duration>> = emptyList(),
    content: @Composable ColumnScope.() -> Unit
) {

    val haptic = rememberHaptic()
    // The end of a practice is felt as well as seen.
    LaunchedEffect(Unit) { haptic(Haptic.Confirm) }

    Box(
        modifier = Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(CelebrationTop, CelebrationBottom))),
        contentAlignment = Alignment.TopCenter
    ) {

        // A burst over the 完 as the page opens, drawn above the cards.
        if (summaryItemsCount > 0) ColorBurst(Modifier.zIndex(1f), originX = 0.2f, originY = 0.14f, waves = 2)

        Column(
            modifier = Modifier.fillMaxHeight()
                .widthIn(max = PracticeContentMaxWidth)
                .padding(bottom = 16.dp)
        ) {

            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp)
            ) {

                Text(
                    text = "完",
                    fontSize = 110.sp,
                    lineHeight = 120.sp,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(top = 8.dp)
                )

                Text(
                    text = if (summaryItemsCount == 1) "1 card done" else "$summaryItemsCount cards done",
                    fontSize = 32.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp,
                    color = Color.White,
                    modifier = Modifier.padding(top = 8.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PracticeSummaryInfoLabel(
                        title = stringResource(Res.string.practice_summary_header_time),
                        data = resolveString { commonPractice.summaryTimeSpentValue(practiceDuration) }
                    )
                    extraHeaderContent()
                    if (comeBack.isNotEmpty()) {
                        PracticeSummaryInfoLabel(
                            title = "come back soon",
                            data = comeBack.count { it.second < 1.days }.toString()
                        )
                    }
                }

                val line = remember(comeBack) { comeBackLine(comeBack) }
                if (line != null) {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(top = 14.dp).fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }

                // Every card, with when it is back, on a card of its own.
                Column(
                    modifier = Modifier.padding(top = 18.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .padding(vertical = 6.dp),
                    content = content
                )

                Spacer(Modifier.height(16.dp))
            }

            // A white Done pill with green writing, as on the unit-done page.
            Text(
                text = stringResource(Res.string.practice_summary_button),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = CelebrationBottom,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 22.dp).fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { haptic(Haptic.Confirm); onFinishClick() }
                    .wrapContentSize()
            )
        }
    }

}

/** The green of the end-of-practice page, top and bottom of its gradient. */
private val CelebrationTop = StudyTint.Sentences.light
private val CelebrationBottom = Color(0xFF138A45)

/** "駅 and 電 come back tomorrow. The rest in 3 days or later." Null when there are no cards. */
private fun comeBackLine(cards: List<Pair<String, Duration>>): String? {
    if (cards.isEmpty()) return null
    val sorted = cards.sortedBy { it.second }
    val first = whenBack(sorted.first().second)
    val soonest = sorted.takeWhile { whenBack(it.second) == first }
    val rest = sorted.drop(soonest.size)
    if (rest.isEmpty()) {
        return if (soonest.size == 1) "It comes back $first." else "All ${soonest.size} come back $first."
    }
    val names = if (soonest.size <= 3) {
        soonest.map { it.first }.let { if (it.size == 1) it.first() else it.dropLast(1).joinToString(", ") + " and " + it.last() }
    } else "${soonest.size} cards"
    val verb = if (soonest.size == 1) "comes" else "come"
    val later = whenBack(rest.first().second)
    val restLine = if (whenBack(rest.last().second) == later) "The rest $later." else "The rest $later or later."
    return "$names $verb back $first. $restLine"
}

/** When a card is back, in words: "in 10 minutes", "tomorrow", "in 3 days". */
private fun whenBack(interval: Duration): String {
    val days = interval.inWholeDays
    return when {
        interval < 1.minutes -> "in a moment"
        interval < 1.hours -> interval.inWholeMinutes.let { if (it == 1L) "in a minute" else "in $it minutes" }
        interval < 20.hours -> interval.inWholeHours.let { if (it == 1L) "in an hour" else "in $it hours" }
        days <= 1 -> "tomorrow"
        days < 14 -> "in $days days"
        days < 60 -> "in ${days / 7} weeks"
        else -> (days / 30).let { if (it == 1L) "in a month" else "in $it months" }
    }
}

@Composable
fun PracticeSummaryEmptyList() {

    Text(
        text = stringResource(Res.string.practice_summary_empty),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialMargin, vertical = 32.dp)
    )

}

/** One figure on the green summary page: a light tile, the number big, its name small under it. */
@Composable
fun RowScope.PracticeSummaryInfoLabel(
    title: String,
    data: String
) {
    Column(
        modifier = Modifier.weight(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = data,
            fontSize = 24.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            color = Color.White,
            maxLines = 1
        )
        Text(
            text = title.lowercase(),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.9f),
            maxLines = 2
        )
    }
}


/** One card of the practice: the card itself, then how often it was reviewed and when it is back. */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun PracticeSummaryItem(
    index: Int,
    header: @Composable () -> Unit,
    totalReviews: Deferred<Int>,
    nextInterval: Duration,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = (index + 1).toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.width(22.dp)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            header()
            Text(
                text = stringResource(
                    Res.string.practice_summary_item_insights,
                    totalReviews.getCompleted().toString(),
                    resolveString { commonPractice.formattedSrsInterval(nextInterval) }
                ),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(22.dp), MaterialTheme.colorScheme.outline)
    }
}

@Composable
fun PracticeEarlyFinishDialog(
    onDismissRequest: () -> Unit,
    onConfirmClick: () -> Unit
) {

    val strings = resolveString { commonPractice }

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = strings.earlyFinishDialogTitle,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        content = {
            Text(
                text = strings.earlyFinishDialogMessage,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        buttons = {
            SheetButton(false, onClick = onDismissRequest) {
                Text(text = strings.earlyFinishDialogCancelButton)
            }
            SheetButton(true, onClick = onConfirmClick) {
                Text(text = strings.earlyFinishDialogAcceptButton)
            }
        }
    )
}
