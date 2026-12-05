package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReadMore
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.common_dashboard_deck_details
import com.arkhins.nihonjo.common_dashboard_deck_edit
import com.arkhins.nihonjo.presentation.common.AppDropdownMenu
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.AppDropdownMenuItem
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.textDp
import kotlin.time.Duration

const val DeckDashboardListItemHeaderButtonTestTag = "item_header"

private val JlptTitle = Regex("""N[1-5]""")

/** "JLPT N4 Kanji" shows N4; any other deck shows its first character. */
fun deckGlyph(title: String): String =
    JlptTitle.find(title)?.value ?: title.trim().take(1).ifEmpty { "・" }

/**
 * One deck in the kanji or word deck list, as a card: progress ring, title, when it
 * was last studied and its new / to review counts. Tapping it opens the counts and
 * quick practice under it; the menu opens the deck or edits it.
 */
@Composable
fun <T> DeckDashboardListItem(
    itemKey: Any,
    title: String,
    elapsedSinceLastReview: Duration?,
    showNewIndicator: Boolean,
    studyProgress: DeckStudyProgress<T>,
    onDetailsClick: () -> Unit,
    onEditClick: () -> Unit,
    navigateToPractice: (List<T>) -> Unit,
    tint: StudyTint = StudyTint.Kanji
) {

    var expanded by rememberSaveable(itemKey) { mutableStateOf(false) }
    val kind = tint
    val tint = deckTint(title, kind)

    DeckCardSurface(tint = tint) {

        DeckCardHeader(
            title = title,
            detail = buildString {
                append(studyProgress.all.size)
                append(if (kind == StudyTint.Words) " words · " else " kanji · ")
                append(lastStudiedText(elapsedSinceLastReview))
            },
            fraction = studyProgress.completionPercentage() / 100f,
            tint = tint,
            new = if (showNewIndicator) studyProgress.dailyNew.size else 0,
            due = studyProgress.dailyDue.size,
            onClick = { expanded = !expanded },
            modifier = Modifier.testTag(DeckDashboardListItemHeaderButtonTestTag),
            trailing = {
                DeckDashboardListItemHeader(
                    expanded = expanded,
                    onDetailsClick = onDetailsClick,
                    onEditClick = onEditClick
                )
            }
        )

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Box(Modifier.padding(bottom = 12.dp)) {
                DeckDashboardListItemDetails(
                    studyProgress = studyProgress,
                    navigateToPractice = navigateToPractice
                )
            }
        }

    }

}

/** The end of a deck card's top row: the open/close arrow and the deck's menu. */
@Composable
fun RowScope.DeckDashboardListItemHeader(
    expanded: Boolean,
    onDetailsClick: () -> Unit,
    onEditClick: () -> Unit
) {

    val rotation = animateFloatAsState(if (expanded) -180f else 0f)
    Icon(
        imageVector = Icons.Default.ExpandMore,
        contentDescription = if (expanded) "Collapse" else "Expand",
        tint = MaterialTheme.colorScheme.outline,
        modifier = Modifier.graphicsLayer { rotationZ = rotation.value }
    )

    var showDropdown by remember { mutableStateOf(false) }

    IconButton(
        onClick = { showDropdown = true }
    ) {

        Icon(Icons.Default.MoreVert, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)

        AppDropdownMenu(
            expanded = showDropdown,
            onDismissRequest = { showDropdown = false }
        ) {

            AppDropdownMenuItem(
                onClick = { showDropdown = false; onDetailsClick() },
                content = {
                    Icon(Icons.AutoMirrored.Filled.ReadMore, null)
                    Text(stringResource(Res.string.common_dashboard_deck_details))
                }
            )

            AppDropdownMenuItem(
                onClick = { showDropdown = false; onEditClick() },
                content = {
                    Icon(Icons.Default.Edit, null)
                    Text(stringResource(Res.string.common_dashboard_deck_edit))
                }
            )

        }

    }

}

@Composable
fun <T> DeckDashboardListItemDetails(
    studyProgress: DeckStudyProgress<T>,
    navigateToPractice: (List<T>) -> Unit
) {

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = 10.dp).padding(top = 10.dp)
    ) {

        val strings = resolveString { commonDashboard }

        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Spacer(Modifier.weight(1f))

                IndicatorTextRow(
                    color = MaterialTheme.colorScheme.outline,
                    label = strings.itemTotal,
                    items = studyProgress.all,
                    onClick = navigateToPractice
                )

                IndicatorTextRow(
                    color = StudyTint.Sentences.color,
                    label = strings.itemDone,
                    items = studyProgress.completed,
                    onClick = navigateToPractice
                )

                IndicatorTextRow(
                    color = StudyTint.Kanji.color,
                    label = strings.itemReview,
                    items = studyProgress.due,
                    onClick = navigateToPractice
                )

                IndicatorTextRow(
                    color = StudyTint.Words.color,
                    label = strings.itemNew,
                    items = studyProgress.new,
                    onClick = navigateToPractice
                )

                Spacer(Modifier.weight(1f))

                Text(
                    text = strings.dailyPracticeTitle,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 6.dp, top = 10.dp)
                )

            }

            Box(
                modifier = Modifier.padding(end = 6.dp).size(120.dp)
            ) {

                PieIndicator(
                    max = studyProgress.all.size.toFloat(),
                    known = animateFloatAsState(targetValue = studyProgress.completed.size.toFloat()),
                    review = animateFloatAsState(targetValue = studyProgress.due.size.toFloat()),
                    new = animateFloatAsState(targetValue = studyProgress.new.size.toFloat()),
                    modifier = Modifier.fillMaxSize()
                )

                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Light,
                                fontSize = 14.textDp,
                            )
                        ) { append(strings.itemGraphProgressTitle) }
                        append("\n")
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 22.textDp
                            )
                        ) {
                            append(strings.itemGraphProgressValue(studyProgress.completionPercentage()))
                        }
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center)
                )

            }

        }

        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            QuickPracticeButton(
                tint = StudyTint.Words,
                enabled = studyProgress.dailyNew.isNotEmpty(),
                text = strings.dailyPracticeNew(studyProgress.dailyNew.size),
                onClick = { navigateToPractice(studyProgress.dailyNew) }
            )

            QuickPracticeButton(
                tint = StudyTint.Kanji,
                enabled = studyProgress.dailyDue.isNotEmpty(),
                text = strings.dailyPracticeDue(studyProgress.dailyDue.size),
                onClick = { navigateToPractice(studyProgress.dailyDue) }
            )

        }

    }

}

@Composable
private fun <T> ColumnScope.IndicatorTextRow(
    color: Color,
    label: String,
    items: List<T>,
    onClick: (List<T>) -> Unit
) {

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = items.isNotEmpty(), onClick = { onClick(items) })
            .padding(start = 10.dp, end = 4.dp)
    ) {

        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )

        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Light,
                        fontSize = 14.sp,
                    )
                ) { append(label) }
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 22.sp
                    )
                ) { append(" ${items.size}") }
            },
            textAlign = TextAlign.Center
        )

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.weight(1f).wrapContentWidth(Alignment.End).size(20.dp)
        )

    }

}

@Composable
private fun PieIndicator(
    max: Float,
    known: State<Float>,
    review: State<Float>,
    new: State<Float>,
    modifier: Modifier = Modifier,
) {

    // The same colours as the count pills: blue new, red to review, green done.
    val knownColor = StudyTint.Sentences.color
    val newColor = StudyTint.Words.color
    val dueColor = StudyTint.Kanji.color

    Canvas(
        modifier = modifier
    ) {

        val strokeWidth = 10.dp.toPx()
        val strokeStyle = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round
        )
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val arcOffset = Offset(strokeWidth, strokeWidth).div(2f)

        if (max == 0f) {
            drawArc(
                size = arcSize,
                topLeft = arcOffset,
                color = knownColor,
                startAngle = 270f,
                sweepAngle = 360f,
                useCenter = false,
                style = strokeStyle
            )
            return@Canvas
        }

        val strokeParts = listOf(
            knownColor to known.value,
            dueColor to review.value,
            newColor to new.value,
        )

        var accumulatedAngle = 0f
        strokeParts.forEach { (color, value) ->
            drawArc(
                size = arcSize,
                topLeft = arcOffset,
                color = color,
                startAngle = 270f + accumulatedAngle / max * 360,
                sweepAngle = value / max * 360,
                useCenter = false,
                style = strokeStyle
            )
            accumulatedAngle += value
        }

    }
}

@Composable
private fun RowScope.QuickPracticeButton(
    tint: StudyTint,
    enabled: Boolean,
    text: String,
    onClick: () -> Unit
) {

    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.weight(1f),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = tint.soft,
            contentColor = tint.color
        ),
        shape = CircleShape,
        enabled = enabled
    ) {
        Text(text)
    }

}
