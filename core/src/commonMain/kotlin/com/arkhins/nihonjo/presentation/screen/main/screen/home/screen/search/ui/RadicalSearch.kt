package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.with
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.ui.LocalOrientation
import com.arkhins.nihonjo.presentation.common.ui.Orientation
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.data.RadicalSearchListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.data.RadicalSearchState
import kotlin.math.ceil
import kotlin.math.roundToInt

private val TextSize = 20.sp

/** The rounded tile every radical, kanji and stroke-count marker sits on. */
private val TileShape = RoundedCornerShape(10.dp)

/** A section's name over its tiles, bold like the app's other section heads. */
@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
    )
}
private val ItemHeight: Dp
    @Composable
    get() {
        val value = TextSize.value * 2f * LocalDensity.current.fontScale
        return value.dp
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadicalSearch(
    state: State<RadicalSearchState>,
    selectedRadicals: MutableState<Set<String>>,
    onCharacterClick: (String) -> Unit
) {

    val charactersSectionDataState = remember { derivedStateOf { state.value.characterListItems } }
    val radicalsSectionDataState = remember { derivedStateOf { state.value.radicalsListItems } }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {

        BottomSheetDefaults.DragHandle(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            color = MaterialTheme.colorScheme.primary,
            width = 32.dp,
            height = 4.dp
        )
        Header(selectedRadicals)
        LoadingIndicator(loadingState = remember { derivedStateOf { state.value.isLoading } })

        if (LocalOrientation.current == Orientation.Portrait) {

            Column {

                SectionTitle(resolveString { search.radicalsFoundCharacters })

                CharactersLine(
                    itemsState = charactersSectionDataState,
                    onClick = onCharacterClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp)
                )

                SectionTitle(resolveString { search.radicalSheetRadicalsSectionTitle })

                CharactersGrid(
                    items = radicalsSectionDataState,
                    selected = selectedRadicals.value,
                    onClick = {
                        selectedRadicals.value = selectedRadicals.value.run {
                            if (contains(it)) minus(it) else plus(it)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

            }

        } else {

            Row(Modifier.fillMaxSize()) {

                Column(modifier = Modifier.weight(1f)) {

                    SectionTitle(resolveString { search.radicalsFoundCharacters })

                    if (charactersSectionDataState.value.isEmpty()) {
                        Text(
                            text = resolveString { search.radicalsEmptyFoundCharacters },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .height(ItemHeight)
                                .wrapContentSize()
                                .padding(start = 40.dp)
                        )
                    } else {
                        CharactersGrid(
                            items = charactersSectionDataState,
                            onClick = onCharacterClick,
                            foundKanji = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .wrapContentSize()
                        )
                    }

                }

                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )


                Column(modifier = Modifier.weight(1f)) {

                    SectionTitle(resolveString { search.radicalSheetRadicalsSectionTitle })

                    CharactersGrid(
                        items = radicalsSectionDataState,
                        selected = selectedRadicals.value,
                        onClick = {
                            selectedRadicals.value = selectedRadicals.value.run {
                                if (contains(it)) minus(it) else plus(it)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                }

            }

        }
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun Header(selectedRadicalsState: MutableState<Set<String>>) {

    val transition = updateTransition(
        targetState = selectedRadicalsState.value,
        label = "Selected Radicals Visibility Transition"
    )
    transition.AnimatedContent(
        contentKey = { it.isEmpty() },
        transitionSpec = { fadeIn() with fadeOut() }
    ) { radicals ->

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ItemHeight)
                .wrapContentSize(Alignment.CenterStart)
        ) {
            if (radicals.isEmpty()) {
                Text(
                    text = resolveString { search.radicalsSheetTitle },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            } else {
                LazyRow(
                    modifier = Modifier
                        .height(ItemHeight)
                        .weight(1f)
                        .padding(start = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = radicals.toList(),
                        key = { it }
                    ) {
                        Text(
                            text = it,
                            fontSize = TextSize,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier
                                .height(ItemHeight)
                                .widthIn(min = ItemHeight)
                                .clip(TileShape)
                                .then(MultipleWidthModifier(ItemHeight))
                                // A picked radical: solid kanji red, tap to take it away.
                                .background(StudyTint.Kanji.color)
                                .clickable { selectedRadicalsState.value = radicals.minus(it) }
                                .wrapContentSize()
                                .padding(horizontal = ItemHeight / 5)
                        )
                    }
                }
                IconButton(
                    onClick = { selectedRadicalsState.value = emptySet() }
                ) {
                    Icon(Icons.Default.Close, null, tint = StudyTint.Kanji.color)
                }

            }

        }

    }

}

@Composable
private fun LoadingIndicator(loadingState: State<Boolean>) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        AnimatedVisibility(
            visible = loadingState.value,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxSize(),
                color = StudyTint.Kanji.color,
                trackColor = StudyTint.Kanji.soft
            )
        }
    }
}

class MultipleWidthModifier(val height: Dp) : LayoutModifier {
    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        val heightPx = height.roundToPx()
        val widthPx = (ceil(placeable.width.toFloat() / heightPx) * heightPx).roundToInt()
        return layout(width = widthPx, height = heightPx, alignmentLines = emptyMap()) {
            placeable.place(0, 0)
        }
    }
}

@Composable
private fun CharactersLine(
    itemsState: State<List<RadicalSearchListItem>>,
    onClick: (String) -> Unit,
    modifier: Modifier
) {

    val items by itemsState

    if (items.isEmpty()) {
        Text(
            text = resolveString { search.radicalsEmptyFoundCharacters },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .height(ItemHeight)
                .wrapContentSize()
                .padding(start = 40.dp)
        )
    } else {
        LazyRow(
            modifier = modifier.height(ItemHeight),
        ) {
            items(itemsState.value) {
                when (it) {
                    is RadicalSearchListItem.StrokeGroup -> {
                        Text(
                            text = it.count.toString(),
                            fontSize = TextSize,
                            fontWeight = FontWeight.Bold,
                            color = StudyTint.Kanji.color,
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(TileShape)
                                .background(StudyTint.Kanji.soft)
                                .wrapContentSize()
                        )
                    }

                    is RadicalSearchListItem.Character -> {
                        Text(
                            text = it.character,
                            fontSize = TextSize,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(horizontal = 2.dp)
                                .aspectRatio(1f)
                                .clip(TileShape)
                                .then(MultipleWidthModifier(ItemHeight))
                                .background(StudyTint.Kanji.soft)
                                .border(1.dp, StudyTint.Kanji.color.copy(alpha = 0.22f), TileShape)
                                .clickable { onClick(it.character) }
                                .wrapContentSize()
                                .padding(horizontal = ItemHeight / 5)
                        )
                    }
                }
            }
        }
    }

}

@Composable
private fun CharactersGrid(
    items: State<List<RadicalSearchListItem>>,
    onClick: (String) -> Unit,
    modifier: Modifier,
    /** Picked radicals, drawn solid red. */
    selected: Set<String> = emptySet(),
    /** Kanji found from the radicals: soft red tiles. */
    foundKanji: Boolean = false
) {

    LazyVerticalGrid(
        columns = GridCells.Adaptive(ItemHeight),
        modifier = modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items(
            items = items.value,
            contentType = { it::class }
        ) {
            when (it) {
                is RadicalSearchListItem.StrokeGroup -> {
                    Text(
                        text = it.count.toString(),
                        fontSize = TextSize,
                        fontWeight = FontWeight.Bold,
                        color = StudyTint.Kanji.color,
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(TileShape)
                            .background(StudyTint.Kanji.soft)
                            .wrapContentSize()
                    )
                }

                is RadicalSearchListItem.Character -> {
                    val picked = it.character in selected
                    val textColor = when {
                        picked -> Color.White
                        it.isEnabled -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f)
                    }
                    val shape = TileShape
                    Text(
                        text = it.character,
                        fontSize = TextSize,
                        fontWeight = when {
                            picked -> FontWeight.Bold
                            it.isEnabled -> FontWeight.SemiBold
                            else -> null
                        },
                        color = textColor,
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(shape)
                            .then(
                                when {
                                    picked -> Modifier.background(StudyTint.Kanji.color)
                                    foundKanji -> Modifier.background(StudyTint.Kanji.soft)
                                        .border(1.dp, StudyTint.Kanji.color.copy(alpha = 0.22f), shape)
                                    // A radical that can still be added: a quiet tile with a faint red edge.
                                    it.isEnabled -> Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)
                                        .border(1.dp, StudyTint.Kanji.color.copy(alpha = 0.22f), shape)
                                    // One that would find nothing: only a faint outline.
                                    else -> Modifier.border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                        shape
                                    )
                                }
                            )
                            .clickable(enabled = it.isEnabled) { onClick(it.character) }
                            .wrapContentSize()
                            .padding(horizontal = ItemHeight / 5)
                    )
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

}
//
//@Preview(showBackground = true)
//@Composable
//private fun Preview() {
//    AppTheme(useDarkTheme = false) {
//        val screenHeight = LocalConfiguration.current.screenHeightDp
//        RadicalSearch(
//            state = rememberUpdatedState(RadicalSearchState.random()),
//            selectedRadicals = remember { mutableStateOf(emptySet()) },
//            height = remember { mutableStateOf(screenHeight.dp) },
//            onCharacterClick = {}
//        )
//    }
//}
//
//@Preview(showBackground = true)
//@Composable
//private fun SelectedRadicalsPreview() {
//    AppTheme(useDarkTheme = false) {
//        val screenHeight = LocalConfiguration.current.screenHeightDp
//        val state = RadicalSearchState.random()
//        RadicalSearch(
//            state = rememberUpdatedState(state),
//            selectedRadicals = remember {
//                mutableStateOf(
//                    state.radicalsListItems.filterIsInstance<RadicalSearchListItem.Character>()
//                        .take(2)
//                        .map { it.character }
//                        .toSet()
//                )
//            },
//            height = remember { mutableStateOf(screenHeight.dp) },
//            onCharacterClick = {}
//        )
//    }
//}
//
//@Preview(device = Devices.PIXEL_C)
//@Composable
//private fun TabletPreview() {
//    AppTheme(useDarkTheme = true) {
//        val screenHeight = LocalConfiguration.current.screenHeightDp
//        Surface {
//            RadicalSearch(
//                state = rememberUpdatedState(RadicalSearchState.random()),
//                selectedRadicals = remember { mutableStateOf(emptySet()) },
//                height = remember { mutableStateOf(screenHeight.dp) },
//                onCharacterClick = {}
//            )
//        }
//
//    }
//}