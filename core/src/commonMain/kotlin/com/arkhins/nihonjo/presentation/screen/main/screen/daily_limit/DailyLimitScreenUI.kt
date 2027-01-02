package com.arkhins.nihonjo.presentation.screen.main.screen.daily_limit

import com.arkhins.nihonjo.presentation.common.editorial.tintCard
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.ui.graphics.vector.ImageVector
import com.arkhins.nihonjo.presentation.common.editorial.EditorialBackBar
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.arkhins.nihonjo.presentation.common.getBottomLineShape
import com.arkhins.nihonjo.presentation.common.rememberExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.theme.snapSizeTransform
import com.arkhins.nihonjo.presentation.common.theme.snapToBiggerSizeTransform
import com.arkhins.nihonjo.presentation.common.ui.FancyLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.daily_limit.DailyLimitScreenContract.ScreenState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyLimitScreenUI(
    state: State<ScreenState>,
    saveChanges: () -> Unit,
    navigateBack: () -> Unit,
) {

    val strings = resolveString { dailyLimit }

    ScreenLayout(
        state = state,
        topBarContent = {
            Column(Modifier.statusBarsPadding()) {
                EditorialBackBar(navigateBack)
                EditorialHeader(
                    title = "Daily limits",
                    glyph = "限",
                    eyebrow = "New cards and reviews per day",
                    topPadding = 0.dp
                )
            }
        },
        loadingStateContent = { FancyLoading(Modifier.fillMaxSize().wrapContentSize()) },
        loadedStateContent = { screenState, containerColor ->

            LimitsHero(screenState)

            SwitchRow(
                title = strings.enableSwitchTitle,
                detail = strings.enableSwitchDescription,
                checked = screenState.enabled
            )

            CategoryContainer(
                title = strings.lettersSectionTitle,
                combinedLimit = screenState.isLetterLimitCombined,
                containerColor = containerColor
            ) { selectedCombinedLimit ->

                when {
                    selectedCombinedLimit -> {

                        InputColumn(
                            limitItem = screenState.letterCombined
                        )

                    }

                    else -> {

                        screenState.letterSeparate.forEach { (practiceType, limitItem) ->

                            InputColumn(
                                title = resolveString(practiceType.titleResolver),
                                limitItem = limitItem
                            )

                        }
                    }
                }

            }

            CategoryContainer(
                title = strings.vocabSectionTitle,
                combinedLimit = screenState.isVocabLimitCombined,
                containerColor = containerColor
            ) { selectedCombinedLimit ->

                when {
                    selectedCombinedLimit -> {
                        InputColumn(
                            limitItem = screenState.vocabCombined,
                            tint = StudyTint.Words
                        )
                    }

                    else -> {
                        screenState.vocabSeparate.forEach { (practiceType, limitItem) ->
                            InputColumn(
                                title = resolveString(practiceType.titleResolver),
                                limitItem = limitItem,
                                tint = StudyTint.Words
                            )
                        }
                    }
                }
            }
        },
        loadedStateFabContent = {
            ExtendedFloatingActionButton(
                onClick = saveChanges,
                text = { Text(text = strings.button, fontWeight = FontWeight.Bold) },
                icon = { Icon(Icons.Default.Save, null) },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        savingStateContent = { FancyLoading(Modifier.fillMaxSize().wrapContentSize()) },
        doneStateContent = {
            Row(
                modifier = Modifier.fillMaxSize().wrapContentSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.changesSavedMessage
                )
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .background(MaterialTheme.extraColorScheme.success, CircleShape)
                        .size(24.dp)
                        .padding(2.dp)
                )
            }
            LaunchedEffect(Unit) {
                delay(1000)
                navigateBack()
            }
        }
    )

}


@Composable
private fun ScreenLayout(
    state: State<ScreenState>,
    topBarContent: @Composable () -> Unit,
    loadingStateContent: @Composable () -> Unit,
    loadedStateContent: @Composable ColumnScope.(ScreenState.Loaded, Color) -> Unit,
    loadedStateFabContent: @Composable (ScreenState.Loaded) -> Unit,
    savingStateContent: @Composable () -> Unit,
    doneStateContent: @Composable () -> Unit,
) {

    val extraListSpacerState = rememberExtraListSpacerState()

    Scaffold(
        topBar = { topBarContent() },
        floatingActionButton = {
            FabContainer(
                state = state,
                modifier = Modifier.onGloballyPositioned {
                    extraListSpacerState.updateOverlay(
                        it
                    )
                },
                content = loadedStateFabContent
            )
        }
    ) { paddingValues ->

        AnimatedContent(
            targetState = state.value,
            transitionSpec = { fadeIn() togetherWith fadeOut() using snapSizeTransform() },
            modifier = Modifier.padding(paddingValues)
        ) { screenState ->

            when (screenState) {
                ScreenState.Loading -> loadingStateContent()
                is ScreenState.Loaded -> {

                    BoxWithConstraints {

                        val isWide = maxWidth > 500.dp

                        Column(
                            modifier = Modifier.fillMaxSize()
                                .onGloballyPositioned { extraListSpacerState.updateList(it) }
                                .verticalScroll(rememberScrollState())
                        ) {

                            val containerColor: Color
                            val columnModifier: Modifier

                            if (isWide) {
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                                columnModifier = Modifier
                                    .fillMaxWidth()
                                    .wrapContentWidth()
                                    .width(400.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(containerColor)
                                    .padding(20.dp)
                            } else {
                                containerColor = MaterialTheme.colorScheme.background
                                columnModifier = Modifier.fillMaxWidth()
                                    .padding(horizontal = EditorialMargin - 8.dp)
                            }

                            Column(
                                modifier = columnModifier,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                loadedStateContent(screenState, containerColor)
                            }

                            extraListSpacerState.ExtraSpacer()

                        }

                    }

                }

                ScreenState.Saving -> savingStateContent()
                ScreenState.Done -> doneStateContent()
            }

        }
    }

}

@Composable
private fun FabContainer(
    state: State<ScreenState>,
    modifier: Modifier,
    content: @Composable (ScreenState.Loaded) -> Unit
) {

    fun LimitItem.isValid(): Boolean {
        return new.validated.value != null && due.validated.value != null
    }

    val fabState = remember {
        derivedStateOf {
            val loadedState = state.value as? ScreenState.Loaded
                ?: return@derivedStateOf null

            val isLetterInputValid = when {
                loadedState.isLetterLimitCombined.value -> loadedState.letterCombined.isValid()
                else -> loadedState.letterSeparate.all { (_, item) -> item.isValid() }
            }

            val isVocabInputValid = when {
                loadedState.isVocabLimitCombined.value -> loadedState.vocabCombined.isValid()
                else -> loadedState.vocabSeparate.all { (_, item) -> item.isValid() }
            }

            val isInputValid = isLetterInputValid && isVocabInputValid

            loadedState to isInputValid
        }
    }

    AnimatedContent(
        targetState = fabState.value,
        transitionSpec = { scaleIn() togetherWith scaleOut() using snapToBiggerSizeTransform() },
        modifier = modifier
    ) {
        if (it == null || !it.second) return@AnimatedContent
        content(it.first)
    }

}

/** A setting that is on or off: bold title, quieter line under it, a switch at the end. */
@Composable
private fun SwitchRow(
    title: String,
    detail: String,
    checked: MutableState<Boolean>
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .plainCard()
            .clickable { checked.value = !checked.value }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked.value, onCheckedChange = { checked.value = it })
    }
}

@Composable
private fun CategoryContainer(
    title: String,
    combinedLimit: MutableState<Boolean>,
    containerColor: Color,
    content: @Composable (ColumnScope.(isCombinedLimit: Boolean) -> Unit)
) {

    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {

        EditorialSection(
            english = title,
            japanese = if (title.contains("Vocab", ignoreCase = true) || title.contains("Word", ignoreCase = true)) "語" else "字",
            margin = 8.dp
        )

        SwitchRow(
            title = resolveString { dailyLimit.combinedLimitSwitchTitle },
            detail = resolveString { dailyLimit.combinedLimitSwitchDescription },
            checked = combinedLimit
        )

        AnimatedContent(
            targetState = combinedLimit.value,
            transitionSpec = { fadeIn() togetherWith fadeOut() }
        ) {

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content(it)
            }

        }

    }
}

/** The state of the page: today's limits as big numbers, for kanji and for words. */
@Composable
private fun LimitsHero(state: ScreenState.Loaded) {
    fun Collection<LimitItem>.total(pick: (LimitItem) -> Int?): Int = sumOf { pick(it) ?: 0 }
    val letters = if (state.isLetterLimitCombined.value) listOf(state.letterCombined) else state.letterSeparate.values.toList()
    val vocab = if (state.isVocabLimitCombined.value) listOf(state.vocabCombined) else state.vocabSeparate.values.toList()
    val soft = Color.White.copy(alpha = 0.82f)
    HeroBlock(color = accentBlockColor(), art = "限") {
        BlockEyebrow(if (state.enabled.value) "Limits are on" else "Limits are off")
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Figure(letters.total { it.new.validated.value }.toString(), "new kanji", Modifier.weight(1f), Color.White, soft, 30.sp)
            Figure(letters.total { it.due.validated.value }.toString(), "kanji reviews", Modifier.weight(1f), Color.White, soft, 30.sp)
        }
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Figure(vocab.total { it.new.validated.value }.toString(), "new words", Modifier.weight(1f), Color.White, soft, 30.sp)
            Figure(vocab.total { it.due.validated.value }.toString(), "word reviews", Modifier.weight(1f), Color.White, soft, 30.sp)
        }
    }
}

/** One practice type's limits on a soft card: new cards, then reviews. */
@Composable
private fun InputColumn(
    title: String? = null,
    limitItem: LimitItem,
    /** Kanji limits in the kanji red, word limits in the word blue. */
    tint: StudyTint = StudyTint.Kanji
) {

    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier.fillMaxWidth()
            .tintCard(tint.color, shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {

        title?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = tint.color
            )
        }

        LimitInputRow(
            indicatorColor = MaterialTheme.extraColorScheme.new,
            label = resolveString { dailyLimit.newLabel },
            input = limitItem.new.input,
            validatedValue = limitItem.new.validated,
            step = 1
        )

        LimitInputRow(
            indicatorColor = MaterialTheme.extraColorScheme.due,
            label = resolveString { dailyLimit.dueLabel },
            input = limitItem.due.input,
            validatedValue = limitItem.due.validated,
            step = 10
        )

    }

}

/** A label with a small coloured dot, then a pill with minus and plus around the number. */
@Composable
private fun LimitInputRow(
    indicatorColor: Color,
    label: String,
    input: MutableState<String>,
    validatedValue: State<Int?>,
    step: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {

        Box(Modifier.size(8.dp).background(indicatorColor, CircleShape))

        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )

        val isValid = validatedValue.value != null
        val stepBy: (Int) -> Unit = { delta ->
            val current = input.value.trim().toIntOrNull() ?: 0
            input.value = (current + delta).coerceAtLeast(0).toString()
        }

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .then(
                    if (isValid) Modifier
                    else Modifier.border(1.5.dp, MaterialTheme.colorScheme.error, CircleShape)
                )
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LimitStepButton(Icons.Rounded.Remove, "Less") { stepBy(-step) }
            BasicTextField(
                value = input.value,
                onValueChange = { input.value = it.filter(Char::isDigit).take(4) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    textAlign = TextAlign.Center,
                    color = if (isValid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.width(56.dp)
            )
            LimitStepButton(Icons.Rounded.Add, "More") { stepBy(step) }
        }

    }
}

@Composable
private fun LimitStepButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(36.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
    }
}
