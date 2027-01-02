package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data

import com.arkhins.nihonjo.core.course.KanjiTheme
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.core.srs.SrsItemStatus
import com.arkhins.nihonjo.core.user_data.database.SavedVocabCard
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.common.ScreenVocabPracticeType


@Serializable
sealed interface DeckDetailsScreenConfiguration {

    val deckId: Long

    @Serializable
    data class LetterDeck(override val deckId: Long) : DeckDetailsScreenConfiguration

    @Serializable
    data class VocabDeck(override val deckId: Long) : DeckDetailsScreenConfiguration

}

sealed interface DeckDetailsData {

    val deckTitle: String
    val items: List<DeckDetailsItemData>

    data class LetterDeckData(
        override val deckTitle: String,
        override val items: List<DeckDetailsItemData.LetterData>,
        val sharableDeckData: String,
    ) : DeckDetailsData

    data class VocabDeckData(
        override val deckTitle: String,
        override val items: List<DeckDetailsItemData.VocabData>
    ) : DeckDetailsData

}

sealed interface DeckDetailsVisibleData {

    val items: List<DeckDetailsListItem>

    data class Items(
        override val items: List<DeckDetailsListItem.Letter>
    ) : DeckDetailsVisibleData

    data class Groups(
        override val items: List<DeckDetailsListItem.Group>,
        val kanaGroupsMode: Boolean,
        val selectedItem: MutableState<DeckDetailsListItem.Group?>
    ) : DeckDetailsVisibleData

    data class Vocab(
        override val items: List<DeckDetailsListItem.Vocab>
    ) : DeckDetailsVisibleData

}

sealed interface DeckDetailsItemData {

    data class LetterData(
        val character: String,
        val positionInPractice: Int,
        val frequency: Int?,
        val summaryMap: Map<ScreenLetterPracticeType, PracticeItemSummary>
    ) : DeckDetailsItemData

    data class VocabData(
        val reading: String,
        val meaning: String,
        val card: SavedVocabCard,
        val positionInPractice: Int,
        val srsStatus: Map<ScreenVocabPracticeType, SrsItemStatus>
    ) : DeckDetailsItemData

}

data class PracticeItemSummary(
    val firstReviewDate: LocalDateTime?,
    val lastReviewDate: LocalDateTime?,
    val expectedReviewDate: LocalDate?,
    val lapses: Int,
    val repeats: Int,
    val srsItemStatus: SrsItemStatus,
)


data class DeckDetailsListItemKey(
    val value: String
)

sealed interface DeckDetailsListItem {

    val key: DeckDetailsListItemKey
    val selected: MutableState<Boolean>

    data class Letter(
        override val key: DeckDetailsListItemKey,
        val data: DeckDetailsItemData.LetterData,
        val initialSelectionState: Boolean
    ) : DeckDetailsListItem {
        override val selected: MutableState<Boolean> = mutableStateOf(initialSelectionState)
    }

    data class Group(
        val index: Int,
        override val key: DeckDetailsListItemKey,
        val items: List<DeckDetailsItemData.LetterData>,
        val summary: PracticeGroupSummary,
        val reviewState: SrsItemStatus,
        val initialSelectionState: Boolean,
        /** The course theme the group's kanji belong to, when grouped by theme. */
        val theme: KanjiTheme? = null,
    ) : DeckDetailsListItem {
        override val selected: MutableState<Boolean> = mutableStateOf(initialSelectionState)
    }

    data class Vocab(
        override val key: DeckDetailsListItemKey,
        val data: DeckDetailsItemData.VocabData,
        val initialSelectionState: Boolean
    ) : DeckDetailsListItem {
        override val selected: MutableState<Boolean> = mutableStateOf(initialSelectionState)
    }

}

/**
 * One status for a card on the deck page, the same on both tabs and in the list. A card is
 * learned in one practice and reviewed in another (a word on flashcards, then in its review;
 * a kanji by writing it, then on its review card), so it has two review states. The one shown:
 * - new while it has been met in neither;
 * - its review card's state, once that card has been answered;
 * - until then, to review when its first review is waiting ([firstReviewWaits]), done when not.
 */
fun deckItemStatus(learn: SrsItemStatus, review: SrsItemStatus, firstReviewWaits: Boolean): SrsItemStatus = when {
    review != SrsItemStatus.New -> review
    learn == SrsItemStatus.New -> SrsItemStatus.New
    firstReviewWaits -> SrsItemStatus.Review
    else -> SrsItemStatus.Done
}

data class PracticeGroupSummary(
    val firstReviewDate: LocalDateTime?,
    val lastReviewDate: LocalDateTime?,
    val state: SrsItemStatus,
)