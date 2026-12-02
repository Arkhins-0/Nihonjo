package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.data

import com.arkhins.nihonjo.presentation.common.ui.kanji.PreviewKanji
import kotlin.random.Random

data class RadicalSearchState(
    val radicalsListItems: List<RadicalSearchListItem>,
    val characterListItems: List<RadicalSearchListItem>,
    val isLoading: Boolean
) {

    companion object {
        fun random(): RadicalSearchState {
            return RadicalSearchState(
                radicalsListItems = (1..100).map { PreviewKanji.randomKanji() }
                    .distinct()
                    .plus("AGGP1000")
                    .shuffled()
                    .chunked(10)
                    .flatMapIndexed { index: Int, strings: List<String> ->
                        mutableListOf<RadicalSearchListItem>().apply {
                            add(RadicalSearchListItem.StrokeGroup(index + 1))
                            addAll(
                                strings.map {
                                    RadicalSearchListItem.Character(it, Random.nextBoolean())
                                }
                            )
                        }
                    },
                characterListItems = (1..100)
                    .map { PreviewKanji.randomKanji() }
                    .distinct()
                    .chunked(10)
                    .flatMapIndexed { index: Int, strings: List<String> ->
                        mutableListOf<RadicalSearchListItem>().apply {
                            add(RadicalSearchListItem.StrokeGroup(index + 1))
                            addAll(strings.map { RadicalSearchListItem.Character(it, true) })
                        }
                    },
                isLoading = true
            )
        }
    }

}