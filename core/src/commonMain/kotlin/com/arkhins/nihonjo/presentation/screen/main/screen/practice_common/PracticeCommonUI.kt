package com.arkhins.nihonjo.presentation.screen.main.screen.practice_common

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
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
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.resources.string.StringResolveScope
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.theme.snapToBiggerContainerCrossfadeTransitionSpec
import kotlin.math.roundToInt
import kotlin.time.Duration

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
    onUpButtonClick: () -> Unit
) {
    // The setup page and the summary carry their own big title, so the bar only holds
    // the back button, plus the queue counts while practising.
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onUpButtonClick) {
                Icon(Icons.Rounded.ArrowBackIosNew, "Back", Modifier.size(22.dp))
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
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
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

/** How many cards: a big number with a slider, and fine steps for long decks. Then the shared options. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeConfigurationItemsSelector(
    state: PracticeConfigurationCardsSelectorState
) {

    EditorialSection("Cards", "札")

    val selected = state.selectedCountIntState.value

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
            Text(
                text = selected.toString(),
                fontSize = 44.sp,
                lineHeight = 46.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1).sp,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "  of ${state.cardsCount}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 7.dp)
            )
        }
        StepButton(Icons.Rounded.Remove, "Fewer", enabled = selected > 1) { state.select(selected - 1) }
        Spacer(Modifier.width(8.dp))
        StepButton(Icons.Rounded.Add, "More", enabled = selected < state.cardsCount) { state.select(selected + 1) }
    }

    if (state.cardsCount > 1) {
        val primary = MaterialTheme.colorScheme.primary
        val track = MaterialTheme.colorScheme.surfaceContainerHighest
        val background = MaterialTheme.colorScheme.background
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 4.dp)
        )
    }

    EditorialSection("Options", "設定")

    PracticeConfigurationOption(
        title = resolveString { commonPractice.shuffleConfigurationTitle },
        subtitle = resolveString { commonPractice.shuffleConfigurationMessage },
        checked = state.shuffle.value,
        onChange = { state.shuffle.value = it }
    )

    PracticeConfigurationEnumSelector(
        title = stringResource(Res.string.practice_new_cards_config_title),
        subtitle = stringResource(Res.string.practice_new_cards_config_subtitle),
        values = ScreenNewCardsOrder.entries,
        selected = ScreenNewCardsOrder.from(state.newCardsOrder.value),
        onSelected = { state.newCardsOrder.value = it.repoType }
    )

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

/** The cards in this practice, picked ones in full colour, the rest faint. */
@Composable
fun ColumnScope.PracticeConfigurationCharactersPreview(
    characters: List<String>,
    selectedCharactersCount: State<Int>
) {

    var previewExpanded by remember { mutableStateOf(false) }

    PracticeConfigurationItem(
        title = resolveString { commonPractice.configurationCharactersPreview },
        subtitle = "${selectedCharactersCount.value} of ${characters.size} picked, in practice order",
        onClick = { previewExpanded = !previewExpanded }
    ) {
        Icon(
            imageVector = if (previewExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = if (previewExpanded) "Hide" else "Show",
            tint = MaterialTheme.colorScheme.outline
        )
    }

    if (previewExpanded) {
        Text(
            text = buildAnnotatedString {
                append(characters.joinToString(""))
                addStyle(
                    style = SpanStyle(color = MaterialTheme.colorScheme.outlineVariant),
                    start = selectedCharactersCount.value.coerceAtMost(length),
                    end = length
                )
            },
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontSize = 26.sp,
            lineHeight = 36.sp,
            letterSpacing = 4.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = EditorialMargin)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(16.dp)
        )
    }
}


@Composable
fun PracticeConfigurationOption(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {

    PracticeConfigurationItem(
        title = title,
        subtitle = subtitle,
        onClick = { if (enabled) onChange(!checked) }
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

/** One setting: bold title, quieter line under it, the control on the right. */
@Composable
private fun PracticeConfigurationItem(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {

    Row(
        modifier = modifier
            .fillMaxWidth()
            .run { if (onClick != null) clickable(onClick = onClick) else this }
            .padding(horizontal = EditorialMargin, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {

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
    onSelected: (T) -> Unit
) where T : Enum<T>, T : DisplayableEnum {

    var expanded by remember { mutableStateOf(false) }

    PracticeConfigurationItem(
        title = title,
        subtitle = subtitle,
        onClick = { expanded = true }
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

/** The page after a practice: how long, how many, then every card with when it comes back. */
@Composable
fun PracticeSummaryContainer(
    practiceDuration: Duration,
    summaryItemsCount: Int,
    onFinishClick: () -> Unit,
    extraHeaderContent: @Composable RowScope.() -> Unit = {},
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
                title = "Well done",
                glyph = "完",
                eyebrow = "Practice finished",
                topPadding = 4.dp
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = EditorialMargin)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(vertical = 18.dp, horizontal = 8.dp)
            ) {

                PracticeSummaryInfoLabel(
                    title = stringResource(Res.string.practice_summary_header_time),
                    data = resolveString { commonPractice.summaryTimeSpentValue(practiceDuration) }
                )

                PracticeSummaryInfoLabel(
                    title = stringResource(Res.string.practice_summary_header_reviews),
                    data = summaryItemsCount.toString()
                )

                extraHeaderContent()

            }

            EditorialSection("Cards", "札")

            content()

            Spacer(Modifier.height(16.dp))
        }

        EditorialStartButton(
            title = stringResource(Res.string.practice_summary_button),
            detail = null,
            onClick = onFinishClick
        )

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

/** One figure on the summary card: the number big, its name small under it. */
@Composable
fun RowScope.PracticeSummaryInfoLabel(
    title: String,
    data: String
) {
    Column(
        modifier = Modifier.weight(1f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = data,
            fontSize = 26.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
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
            .padding(horizontal = EditorialMargin, vertical = 10.dp),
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
            TextButton(onClick = onDismissRequest) {
                Text(text = strings.earlyFinishDialogCancelButton)
            }
            TextButton(onClick = onConfirmClick) {
                Text(text = strings.earlyFinishDialogAcceptButton)
            }
        }
    )
}
