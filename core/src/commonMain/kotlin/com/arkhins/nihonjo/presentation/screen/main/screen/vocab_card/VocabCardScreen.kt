package com.arkhins.nihonjo.presentation.screen.main.screen.vocab_card

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SwitchDefaults
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialBackBar
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Switch
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import org.jetbrains.compose.resources.stringResource
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.user_data.database.VocabCardData
import com.arkhins.nihonjo.presentation.common.AppCheckBox
import com.arkhins.nihonjo.presentation.common.AppDropdownMenu
import com.arkhins.nihonjo.presentation.common.AppListItem
import com.arkhins.nihonjo.presentation.common.AppTextField
import com.arkhins.nihonjo.presentation.common.theme.Dimens
import com.arkhins.nihonjo.presentation.common.theme.neutralButtonColors
import com.arkhins.nihonjo.presentation.common.ui.FancyLoading
import com.arkhins.nihonjo.presentation.dialog.SaveWordDialog
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.vocab_card.VocabCardScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.vocab_card.VocabCardScreenContract.VocabCardResultStorage
import com.arkhins.nihonjo.vocab_card_action_add
import com.arkhins.nihonjo.vocab_card_action_edit
import com.arkhins.nihonjo.vocab_card_action_save
import com.arkhins.nihonjo.vocab_card_dictionary_meaning
import com.arkhins.nihonjo.vocab_card_kana
import com.arkhins.nihonjo.vocab_card_kanji
import com.arkhins.nihonjo.vocab_card_meaning
import com.arkhins.nihonjo.vocab_card_title

@Composable
fun VocabCardScreen(
    navigationState: MainNavigationState,
    screenMode: VocabCardScreenMode,
    cardData: SuggestedVocabCardData
) {

    LaunchedEffect(Unit) {
        VocabCardResultStorage.resetResult()
    }

    val viewModel = getMultiplatformViewModel<VocabCardScreenContract.ViewModel>(
        screenMode,
        cardData
    )
    val screenState = viewModel.state.collectAsState()
    ScreenUI(
        screenState = screenState,
        navigateBack = { navigationState.navigateBack() },
        setResultAndLeave = { result ->
            VocabCardResultStorage.setResult(result)
            navigationState.navigateBack()
        }
    )

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScreenUI(
    screenState: State<ScreenState>,
    navigateBack: () -> Unit,
    setResultAndLeave: (VocabCardEditResult) -> Unit
) {

    Scaffold(
        topBar = {
            Column(Modifier.fillMaxWidth().statusBarsPadding()) {
                EditorialBackBar(navigateBack)
                val mode = (screenState.value as? ScreenState.Loaded)?.mode
                EditorialHeader(
                    title = when (mode) {
                        is VocabCardScreenMode.Edit -> "Edit word"
                        VocabCardScreenMode.Save -> "Save word"
                        else -> "New word"
                    },
                    glyph = "語",
                    eyebrow = stringResource(Res.string.vocab_card_title),
                    topPadding = 0.dp
                )
            }
        }
    ) {

        ScreenContent(it, screenState) { screenState ->

            // The word's fields sit inset on plain cards.
            @Composable
            fun fieldModifier() = Modifier.fillMaxWidth().clip(FieldShape).background(MaterialTheme.colorScheme.surface)

            // The word as it will read once saved, on one blue block.
            WordPreview(screenState)

            EditorialSection(english = "Word", japanese = "語")
            FormCard {
                CompactCheckBoxRow(
                    text = stringResource(Res.string.vocab_card_kanji),
                    checked = screenState.kanjiEnabled
                )

                AppTextField(
                    value = screenState.kanji.value,
                    onValueChange = { screenState.kanji.value = it },
                    readOnly = screenState.kanjiEnabled.value.not(),
                    trailingContent = {
                        ReadingSuggestionButton(
                            fieldValue = screenState.kanji,
                            options = screenState.kanjiOptions,
                            enabled = screenState.kanjiOptions.isNotEmpty(),
                            tint = StudyTint.Words
                        )
                    },
                    modifier = fieldModifier()
                )

                FieldLabel(stringResource(Res.string.vocab_card_kana))

                AppTextField(
                    value = screenState.kana.value,
                    onValueChange = { screenState.kana.value = it },
                    trailingContent = {
                        ReadingSuggestionButton(
                            fieldValue = screenState.kana,
                            options = screenState.kanaOptions,
                            enabled = screenState.kanaOptions.isNotEmpty(),
                            tint = StudyTint.Words
                        )
                    },
                    modifier = fieldModifier()
                )
            }

            EditorialSection(english = "Meaning", japanese = "意")
            FormCard {
                FieldLabel(stringResource(Res.string.vocab_card_meaning))

                val meaning = screenState.meaningData.selectedMeaning
                val readOnly = screenState.meaningData.useDictionaryMeaning.value
                AppTextField(
                    value = meaning.value,
                    onValueChange = { meaning.value = it },
                    readOnly = readOnly,
                    trailingContent = {
                        MeaningSuggestionButton(
                            fieldValue = meaning,
                            options = screenState.meaningData.meaningOptions,
                            readOnly = readOnly
                        )
                    },
                    modifier = fieldModifier()
                )

                if (screenState.meaningData.dictionaryMeaning != null) {
                    CompactCheckBoxRow(
                        text = stringResource(Res.string.vocab_card_dictionary_meaning),
                        checked = screenState.meaningData.useDictionaryMeaning
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            var vocabCardDataForSaving by remember { mutableStateOf<VocabCardData?>(null) }
            vocabCardDataForSaving?.let {
                SaveWordDialog(
                    cardData = it,
                    onDismissRequest = { vocabCardDataForSaving = null },
                    onSaved = navigateBack
                )
            }


            val cardState = screenState.cardState.value

            val actionText = when (screenState.mode) {
                VocabCardScreenMode.Save -> stringResource(Res.string.vocab_card_action_save)
                is VocabCardScreenMode.Edit -> stringResource(Res.string.vocab_card_action_edit)
                VocabCardScreenMode.New -> stringResource(Res.string.vocab_card_action_add)
            }

            EditorialStartButton(
                title = actionText,
                // What's missing, or the word as it will be saved.
                detail = when (cardState) {
                    is VocabCardEditState.Invalid -> stringResource(cardState.message)
                    is VocabCardEditState.Valid -> listOfNotNull(
                        cardState.cardData.kanjiReading, cardState.cardData.kanaReading
                    ).distinct().joinToString(" · ")
                },
                enabled = cardState is VocabCardEditState.Valid,
                doneWhenDisabled = false,
                modifier = Modifier.padding(top = 16.dp),
                onClick = {
                    cardState as VocabCardEditState.Valid
                    when (val mode = screenState.mode) {
                        VocabCardScreenMode.Save -> {
                            vocabCardDataForSaving = cardState.cardData
                        }

                        is VocabCardScreenMode.Edit -> {
                            val result = VocabCardEditResult.Existing(
                                cardData = cardState.cardData,
                                dictionaryMeaning = cardState.dictionaryMeaning,
                                index = mode.index
                            )
                            setResultAndLeave(result)
                        }

                        VocabCardScreenMode.New -> {
                            val result = VocabCardEditResult.New(
                                cardData = cardState.cardData,
                                dictionaryMeaning = cardState.dictionaryMeaning
                            )
                            setResultAndLeave(result)
                        }
                    }

                }
            )

        }

    }

}

/** The card the fields of one part of the word sit on. */
@Composable
private fun FormCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp)
            .plainCard()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

/** The word as it will read, big on a blue block: the kanji (or kana), its reading and its meaning. */
@Composable
private fun WordPreview(state: ScreenState.Loaded) {
    val kanji = state.kanji.value.takeIf { state.kanjiEnabled.value && it.isNotBlank() }
    val kana = state.kana.value.takeIf { it.isNotBlank() }
    val meaning = state.meaningData.selectedMeaning.value.takeIf { it.isNotBlank() }
    val written = kanji ?: kana
    HeroBlock(
        color = StudyTint.Words.block,
        modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
    ) {
        BlockEyebrow("Preview")
        Text(
            text = written ?: "—",
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontSize = 48.sp,
            lineHeight = 58.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = if (written != null) 1f else 0.5f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
        )
        if (kanji != null && kana != null) {
            Text(
                text = kana,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.9f)
            )
        }
        if (meaning != null) {
            Text(
                text = meaning,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

/** A yes-or-no about the word with a switch at the end, inside its card. */
@Composable
private fun CompactCheckBoxRow(
    text: String,
    checked: MutableState<Boolean>,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(FieldShape)
            .clickable { checked.value = checked.value.not() }
            .padding(start = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked.value,
            onCheckedChange = { checked.value = it },
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary
            )
        )
    }
}

/** The name over a field. */
@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun ReadingSuggestionButton(
    fieldValue: MutableState<String>,
    options: List<VocabCardReadingSuggestion>,
    enabled: Boolean = true,
    tint: StudyTint
) {

    var expand by remember { mutableStateOf(false) }

    SuggestionChip(
        enabled = options.isNotEmpty() && enabled,
        tint = tint,
        onClick = { expand = true }
    )

    AppDropdownMenu(
        expanded = expand,
        onDismissRequest = { expand = false }
    ) {
        options.forEach {
            SuggestionOption(
                text = when {
                    it.matchingReadings.isEmpty() -> it.reading
                    else -> "${it.reading} [${it.matchingReadings.joinToString()}]"
                },
                picked = it.reading == fieldValue.value,
                tint = tint,
                onClick = {
                    fieldValue.value = it.reading
                    expand = false
                }
            )
        }
    }

}

@Composable
private fun MeaningSuggestionButton(
    fieldValue: MutableState<String>,
    options: List<String>,
    readOnly: Boolean
) {

    var expand by remember { mutableStateOf(false) }

    SuggestionChip(
        enabled = options.isNotEmpty() && !readOnly,
        tint = StudyTint.Words,
        onClick = { expand = true }
    )

    AppDropdownMenu(
        expanded = expand,
        onDismissRequest = { expand = false }
    ) {
        options.forEach {
            SuggestionOption(
                text = it,
                picked = it == fieldValue.value,
                tint = StudyTint.Words,
                onClick = {
                    fieldValue.value = it
                    expand = false
                }
            )
        }
    }

}

private val FieldShape = RoundedCornerShape(18.dp)

/** The small button at the end of a field that opens its suggestions: a flat chip, grey when there are none. */
@Composable
private fun SuggestionChip(enabled: Boolean, tint: StudyTint, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(end = 8.dp)
            .size(36.dp)
            .then(
                if (enabled) Modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = onClick)
                else Modifier
            )
    ) {
        Icon(
            imageVector = Icons.Default.ArrowDropDown,
            contentDescription = null,
            tint = if (enabled) tint.color else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        )
    }
}

/** One suggestion in the sheet: a soft card in the tint, solid with white text when it is the one in the field. */
@Composable
private fun SuggestionOption(text: String, picked: Boolean, tint: StudyTint, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = if (picked) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .then(
                if (picked) Modifier.clip(shape).background(tint.block)
                else Modifier.plainCard(shape)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    )
}


@Composable
private fun ScreenContent(
    scaffoldPaddings: PaddingValues,
    state: State<ScreenState>,
    content: @Composable ColumnScope.(ScreenState.Loaded) -> Unit
) {
    Crossfade(
        targetState = state.value,
        modifier = Modifier
            .padding(scaffoldPaddings)
            .fillMaxSize()
    ) {

        when (it) {
            ScreenState.Loading -> FancyLoading(Modifier.fillMaxSize().wrapContentWidth())
            is ScreenState.Loaded -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .wrapContentWidth()
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = Dimens.ContentPadding)
            ) {
                content(it)
            }
        }

    }
}