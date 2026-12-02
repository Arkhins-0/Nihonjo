package com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.core.RefreshableData
import com.arkhins.nihonjo.core.app_data.WordClassification
import com.arkhins.nihonjo.core.japanese.CharacterClassification
import com.arkhins.nihonjo.core.user_data.database.SavedVocabCard
import com.arkhins.nihonjo.core.user_data.database.VocabCardData
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.DeckEditScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.use_case.SearchResult
import com.arkhins.nihonjo.presentation.screen.main.screen.vocab_card.VocabCardEditResult

@Serializable
sealed interface DeckEditScreenConfiguration {

    interface EditExisting {
        val title: String
    }

    @Serializable
    sealed interface LetterDeck : DeckEditScreenConfiguration {

        @Serializable
        data object CreateNew : LetterDeck

        @Serializable
        data class CreateDerived(
            val title: String,
            val classification: CharacterClassification
        ) : LetterDeck

        @Serializable
        data class Edit(
            override val title: String,
            val letterDeckId: Long
        ) : LetterDeck, EditExisting

    }

    @Serializable
    sealed interface VocabDeck : DeckEditScreenConfiguration {

        @Serializable
        data object CreateNew : VocabDeck

        @Serializable
        data class CreateDerived(
            val title: String,
            val classification: WordClassification
        ) : VocabDeck

        @Serializable
        data class Edit(
            override val title: String,
            val vocabDeckId: Long
        ) : VocabDeck, EditExisting

    }

}

sealed interface DeckEditListItem {
    val initialAction: DeckEditItemAction
    val action: MutableState<DeckEditItemAction>
}

data class LetterDeckEditListItem(
    val character: String,
    override val initialAction: DeckEditItemAction,
    override val action: MutableState<DeckEditItemAction>
) : DeckEditListItem

data class VocabDeckEditListItem(
    val index: Int,
    val cardData: VocabCardData,
    val savedVocabCard: SavedVocabCard?,
    override val initialAction: DeckEditItemAction
) : DeckEditListItem {

    override val action: MutableState<DeckEditItemAction> = mutableStateOf(initialAction)
    val editResult: MutableState<VocabCardEditResult?> = mutableStateOf(null)

    val resultCardData: State<VocabCardData> = derivedStateOf {
        editResult.value?.cardData ?: cardData
    }

    val meaning = MutableStateFlow<RefreshableData<String>>(RefreshableData.Loading())

}

enum class DeckEditItemAction { Nothing, Add, Remove }

data class MutableLetterDeckEditingState(
    override val title: MutableState<String>,
    override val confirmExit: MutableState<Boolean>,
    override val searching: MutableState<Boolean>,
    override val listState: MutableState<List<LetterDeckEditListItem>>,
    override val lastSearchResult: MutableState<SearchResult?>
) : ScreenState.LetterDeckEditing

data class MutableVocabDeckEditingState(
    override val title: MutableState<String>,
    override val confirmExit: MutableState<Boolean>,
    override val list: MutableState<List<VocabDeckEditListItem>>
) : ScreenState.VocabDeckEditing
