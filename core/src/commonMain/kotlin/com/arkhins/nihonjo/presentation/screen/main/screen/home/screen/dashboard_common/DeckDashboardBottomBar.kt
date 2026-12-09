package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common

import androidx.compose.foundation.shape.CircleShape
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.AppDropdownMenu
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.ScreenPracticeType
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import kotlin.math.max

data class DeckDashboardPracticeTypeItem<T : ScreenPracticeType>(
    val practiceType: T,
    val hasPendingReviews: Boolean
)

typealias LetterDeckDashboardPracticeTypeItem = DeckDashboardPracticeTypeItem<ScreenLetterPracticeType>
typealias VocabDeckDashboardPracticeTypeItem = DeckDashboardPracticeTypeItem<ScreenVocabPracticeType>

@Composable
fun <T : ScreenPracticeType> AnimatedContentScope.DeckDashboardBottomBar(
    items: List<DeckDashboardPracticeTypeItem<T>>,
    selectedItem: MutableState<DeckDashboardPracticeTypeItem<T>>,
    onFabClick: () -> Unit
) {
    DeckDashboardBottomBarLayout(
        modifier = Modifier.fillMaxWidth(),
        centralContent = {
            var dropdownExpanded by remember { mutableStateOf(false) }
            val item = selectedItem.value
            val haptic = rememberHaptic()
            Box {
                // The practice kind as a soft teal pill (a setting) with a faint teal border and its arrow.
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(StudyTint.Skill.soft)
                        .border(1.dp, StudyTint.Skill.color.copy(alpha = 0.22f), CircleShape)
                        .clickable(onClick = { haptic(Haptic.Tick); dropdownExpanded = true })
                        .padding(start = 16.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val practiceTypeLabel = resolveString(item.practiceType.titleResolver)
                    Text(
                        text = resolveString {
                            commonDashboard.selectedPracticeTypeTemplate(practiceTypeLabel)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = StudyTint.Skill.color
                    )
                    Icon(Icons.Default.ArrowDropDown, null, tint = StudyTint.Skill.color)
                }

                AppDropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false }
                ) {

                    items.forEach { dropDownItem ->
                        PracticeTypeDropdownItem(
                            practiceType = dropDownItem.practiceType,
                            showIndicator = dropDownItem.hasPendingReviews,
                            onClick = {
                                selectedItem.value = dropDownItem
                                dropdownExpanded = false
                            }
                        )
                    }

                }
            }
        },
        fabContent = {
            // The add button as the app's rounded square in its rose, like the other pages' buttons.
            FloatingActionButton(
                onClick = onFabClick,
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.animateEnterExit(
                    enter = scaleIn(),
                    exit = scaleOut()
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null
                )
            }
        }
    )
}

private val ExtraBackgroundVerticalPadding = 4.dp

@Composable
private fun DeckDashboardBottomBarLayout(
    centralContent: @Composable () -> Unit,
    fabContent: @Composable () -> Unit,
    modifier: Modifier
) {

    Layout(
        modifier = modifier,
        content = {
            Box(
                modifier = Modifier.padding(vertical = ExtraBackgroundVerticalPadding)
            ) {
                centralContent()
            }

            fabContent()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable(false) { } // Prevents clicks from passing through
            ) {
                // A faint line over the bar, the width of the page.
                HorizontalDivider(
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            }
        }
    ) { measurables, constraints ->

        val fabPadding = 20.dp.roundToPx()

        val indicatorPlaceable = measurables[0].measure(constraints.copy(minWidth = 0))
        val fabPlaceable = measurables[1].measure(constraints.copy(minWidth = 0))
        val backgroundPlaceable = measurables[2].measure(
            constraints.copy(maxHeight = indicatorPlaceable.height)
        )

        val availableWidth = constraints.maxWidth
        val minWidthIfSingleLine = availableWidth / 2 + indicatorPlaceable.width / 2 +
                fabPlaceable.width + fabPadding * 2

        val fitsSingleLine = availableWidth > minWidthIfSingleLine

        val height: Int = when {
            fitsSingleLine -> max(indicatorPlaceable.height, fabPlaceable.height + fabPadding)
            else -> indicatorPlaceable.height + fabPadding + fabPlaceable.height
        }

        val indicatorY = height - indicatorPlaceable.height

        layout(
            width = availableWidth,
            height = height
        ) {

            backgroundPlaceable.place(
                x = 0,
                y = indicatorY
            )

            fabPlaceable.place(
                x = constraints.maxWidth - fabPlaceable.width - fabPadding,
                y = 0
            )

            indicatorPlaceable.place(
                x = availableWidth / 2 - indicatorPlaceable.width / 2,
                y = indicatorY
            )

        }
    }
}
