package com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case

import com.arkhins.nihonjo.core.course.CourseKanjiOrder
import com.arkhins.nihonjo.core.course.KanjiTheme
import com.arkhins.nihonjo.core.japanese.hiraganaToKatakana
import com.arkhins.nihonjo.core.srs.SrsItemStatus
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsListItemKey
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.PracticeGroupSummary

interface DeckDetailsCreateLetterGroupsUseCase {

    operator fun invoke(
        items: List<DeckDetailsItemData.LetterData>,
        visibleItems: List<DeckDetailsItemData>,
        type: ScreenLetterPracticeType,
        probeKanaGroups: Boolean,
        previousSelectionStates: Map<DeckDetailsListItemKey, Boolean>?,
        /** Group kanji by the course's themes (numbers, time, people…) in teaching order. */
        byTheme: Boolean = false,
    ): LetterGroupsCreationResult

}

data class LetterGroupsCreationResult(
    val kanaGroups: Boolean,
    val groups: List<DeckDetailsListItem.Group>
)

class DefaultDeckDetailsCreateLetterGroupsUseCase :
    DeckDetailsCreateLetterGroupsUseCase {

    companion object {
        private const val CharactersInGroup = 6

        private val HiraganaBaseGroups = listOf(
            "あいうえお",
            "かきくけこ",
            "さしすせそ",
            "たちつてと",
            "なにぬねの",
            "はひふへほ",
            "まみむめも",
            "らりるれろ",
            "やゆよ",
            "わをん"
        )

        private val HiraganaFullGroups = HiraganaBaseGroups + listOf(
            "がぎぐげご",
            "ざじずぜぞ",
            "だぢづでど",
            "ばびぶべぼ",
            "ぱぴぷぺぽ"
        )

        private val KatakanaBaseGroups = HiraganaBaseGroups.groupsToKatakana()
        private val KatakanaFullGroups = HiraganaFullGroups.groupsToKatakana()

        private fun List<String>.groupsToKatakana(): List<String> = map { groupString ->
            groupString.toCharArray().joinToString("") { hiraganaToKatakana(it).toString() }
        }

    }


    override fun invoke(
        items: List<DeckDetailsItemData.LetterData>,
        visibleItems: List<DeckDetailsItemData>,
        type: ScreenLetterPracticeType,
        probeKanaGroups: Boolean,
        previousSelectionStates: Map<DeckDetailsListItemKey, Boolean>?,
        byTheme: Boolean,
    ): LetterGroupsCreationResult {

        val itemsMap = items.associateBy { it.character }
        val characters = itemsMap.keys

        val themed = if (byTheme) themedGroups(visibleItems) else null

        val (chunkedGroups: List<List<DeckDetailsItemData>>, kanaGroupsFound: Boolean) = when {
            themed != null -> themed.map { it.second } to false

            !probeKanaGroups -> visibleItems.chunked(CharactersInGroup) to false

            HiraganaBaseGroups.areMatchingSets(characters) -> {
                HiraganaBaseGroups.associateGroupsWithItems(itemsMap) to true
            }

            HiraganaFullGroups.areMatchingSets(characters) -> {
                HiraganaFullGroups.associateGroupsWithItems(itemsMap) to true
            }

            KatakanaBaseGroups.areMatchingSets(characters) -> {
                KatakanaBaseGroups.associateGroupsWithItems(itemsMap) to true
            }

            KatakanaFullGroups.areMatchingSets(characters) -> {
                KatakanaFullGroups.associateGroupsWithItems(itemsMap) to true
            }

            else -> visibleItems.chunked(CharactersInGroup) to false
        }

        val groups = chunkedGroups.mapIndexed { index, groupItems ->
            createGroup(
                index = index,
                groupItems = groupItems as List<DeckDetailsItemData.LetterData>,
                practiceType = type,
                previousSelectionStates = previousSelectionStates,
                theme = themed?.get(index)?.first,
            )
        }

        return LetterGroupsCreationResult(
            kanaGroups = kanaGroupsFound,
            groups = groups
        )
    }

    /**
     * The kanji theme by theme, in the order the course teaches them, each theme cut into groups
     * of about [CharactersInGroup] (14 makes 5, 5 and 4 rather than 6, 6 and 2). Kanji in no
     * theme come last, in plain groups. Null when no kanji has a theme, as in a kana deck.
     */
    private fun themedGroups(
        visibleItems: List<DeckDetailsItemData>
    ): List<Pair<KanjiTheme?, List<DeckDetailsItemData>>>? {
        val letters = visibleItems.filterIsInstance<DeckDetailsItemData.LetterData>()
        if (letters.none { CourseKanjiOrder.themeOf(it.character) != null }) return null
        val byCharacter = letters.associateBy { it.character }
        val ordered = CourseKanjiOrder.sorted(letters.map { it.character }).map(byCharacter::getValue)
        return ordered.groupBy { CourseKanjiOrder.themeOf(it.character) }
            .entries
            .sortedBy { (theme, _) -> if (theme == null) 1 else 0 }
            .flatMap { (theme, themeItems) ->
                val count = (themeItems.size + CharactersInGroup - 1) / CharactersInGroup
                val size = (themeItems.size + count - 1) / count
                themeItems.chunked(if (theme == null) CharactersInGroup else size).map { theme to it }
            }
    }

    private fun List<String>.areMatchingSets(characters: Set<String>): Boolean {
        val set = flatMap { it.map { it.toString() } }.toSet()
        return set.size == characters.size && characters.intersect(set).size == set.size
    }

    private fun List<String>.associateGroupsWithItems(
        itemsMap: Map<String, DeckDetailsItemData>,
    ): List<List<DeckDetailsItemData>> = map { groupString ->
        groupString.map { char -> itemsMap.getValue(char.toString()) }
    }

    private fun createGroup(
        index: Int,
        groupItems: List<DeckDetailsItemData.LetterData>,
        practiceType: ScreenLetterPracticeType,
        previousSelectionStates: Map<DeckDetailsListItemKey, Boolean>?,
        theme: KanjiTheme?,
    ): DeckDetailsListItem.Group {

        val itemReviewStates = groupItems.map { it.summaryMap.getValue(practiceType).srsItemStatus }

        val groupReviewState = when {
            itemReviewStates.all { it == SrsItemStatus.Done } -> SrsItemStatus.Done
            itemReviewStates.any { it == SrsItemStatus.Review } -> SrsItemStatus.Review
            else -> SrsItemStatus.New
        }

        val summary = when (practiceType) {
            ScreenLetterPracticeType.Writing -> PracticeGroupSummary(
                firstReviewDate = groupItems
                    .mapNotNull {
                        it.summaryMap.getValue(ScreenLetterPracticeType.Writing).firstReviewDate
                    }
                    .minOrNull(),
                lastReviewDate = groupItems
                    .mapNotNull {
                        it.summaryMap.getValue(ScreenLetterPracticeType.Writing).lastReviewDate
                    }
                    .maxOrNull(),
                state = groupReviewState
            )

            ScreenLetterPracticeType.Reading -> PracticeGroupSummary(
                firstReviewDate = groupItems
                    .mapNotNull {
                        it.summaryMap.getValue(ScreenLetterPracticeType.Reading).firstReviewDate
                    }
                    .minOrNull(),
                lastReviewDate = groupItems
                    .mapNotNull {
                        it.summaryMap.getValue(ScreenLetterPracticeType.Reading).lastReviewDate
                    }
                    .maxOrNull(),
                state = groupReviewState
            )
        }

        val key = DeckDetailsListItemKey(
            value = groupItems.joinToString("") { it.character }
        )

        return DeckDetailsListItem.Group(
            index = index + 1,
            key = key,
            items = groupItems,
            summary = summary,
            reviewState = groupReviewState,
            theme = theme,
            initialSelectionState = previousSelectionStates?.get(key) ?: false
        )
    }

}
