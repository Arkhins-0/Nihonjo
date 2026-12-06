package com.arkhins.nihonjo.presentation.screen.main.screen.vocab_card

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SwitchDefaults
import com.arkhins.nihonjo.presentation.common.editorial.softCard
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
import androidx.compose.foundation.border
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
import androidx.compose.material3.IconButton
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
import com.arkhins.nihonjo.presentation.common.AppDropdownMenuItem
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

            // Each field in its own colour: kanji red, kana teal, meaning blue.
            @Composable
            fun fieldModifier(tint: StudyTint) = Modifier.fillMaxWidth().softCard(tint)

            CompactCheckBoxRow(
                text = stringResource(Res.string.vocab_card_kanji),
                checked = screenState.kanjiEnabled,
                tint = StudyTint.Kanji
            )

            Box(Modifier.fillMaxWidth().padding(horizontal = EditorialMargin)) {
                AppTextField(
                    value = screenState.kanji.value,
                    onValueChange = { screenState.kanji.value = it },
                    readOnly = screenState.kanjiEnabled.value.not(),
                    trailingContent = {
                        ReadingSuggestionButton(
                            fieldValue = screenState.kanji,
                            options = screenState.kanjiOptions,
                            enabled = screenState.kanjiOptions.isNotEmpty(),
                            tint = StudyTint.Kanji
                        )
                    },
                    modifier = fieldModifier(StudyTint.Kanji)
                )
            }

            FieldLabel(stringResource(Res.string.vocab_card_kana), StudyTint.Skill)

            Box(Modifier.fillMaxWidth().padding(horizontal = EditorialMargin)) {
                AppTextField(
                    value = screenState.kana.value,
                    onValueChange = { screenState.kana.value = it },
                    trailingContent = {
                        ReadingSuggestionButton(
                            fieldValue = screenState.kana,
                            options = screenState.kanaOptions,
                            enabled = screenState.kanaOptions.isNotEmpty(),
                            tint = StudyTint.Skill
                        )
                    },
                    modifier = fieldModifier(StudyTint.Skill)
                )
            }

            FieldLabel(stringResource(Res.string.vocab_card_meaning), StudyTint.Words)

            Box(Modifier.fillMaxWidth().padding(horizontal = EditorialMargin)) {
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
                    modifier = fieldModifier(StudyTint.Words)
                )
            }

            if (screenState.meaningData.dictionaryMeaning != null) {
                CompactCheckBoxRow(
                    text = stringResource(Res.string.vocab_card_dictionary_meaning),
                    checked = screenState.meaningData.useDictionaryMeaning,
                    tint = StudyTint.Words,
                    modifier = Modifier.padding(top = 8.dp)
                )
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

/** A yes-or-no about the word on a soft card in the field's colour, with a switch at the end. */
@Composable
private fun CompactCheckBoxRow(
    text: String,
    checked: MutableState<Boolean>,
    tint: StudyTint,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialMargin)
            .softCard(tint)
            .clickable { checked.value = checked.value.not() }
            .padding(start = 14.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = tint.color,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked.value,
            onCheckedChange = { checked.value = it },
            colors = SwitchDefaults.colors(checkedTrackColor = tint.color)
        )
    }
}

/** The name over a field, in the field's colour. */
@Composable
private fun FieldLabel(text: String, tint: StudyTint) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = tint.color,
        modifier = Modifier.padding(start = EditorialMargin, end = EditorialMargin, top = 14.dp, bottom = 2.dp)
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

    IconButton(
        onClick = { expand = true },
        enabled = options.isNotEmpty() && enabled
    ) {
        Icon(Icons.Default.ArrowDropDown, null, tint = if (options.isNotEmpty() && enabled) tint.color else LocalContentColor.current)

        AppDropdownMenu(
            expanded = expand,
            onDismissRequest = { expand = false }
        ) {
            options.forEach {
                AppDropdownMenuItem(
                    onClick = {
                        fieldValue.value = it.reading
                        expand = false
                    }
                ) {
                    when {
                        it.matchingReadings.isEmpty() -> Text(it.reading)
                        else -> Text("${it.reading} [${it.matchingReadings.joinToString()}]")
                    }

                }
            }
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

    IconButton(
        onClick = { expand = true },
        enabled = options.isNotEmpty() && !readOnly
    ) {
        Icon(Icons.Default.ArrowDropDown, null, tint = if (options.isNotEmpty() && !readOnly) StudyTint.Words.color else LocalContentColor.current)

        AppDropdownMenu(
            expanded = expand,
            onDismissRequest = { expand = false }
        ) {
            options.forEach {
                AppDropdownMenuItem(
                    onClick = {
                        fieldValue.value = it
                        expand = false
                    }
                ) {
                    Text(it)
                }
            }
        }
    }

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