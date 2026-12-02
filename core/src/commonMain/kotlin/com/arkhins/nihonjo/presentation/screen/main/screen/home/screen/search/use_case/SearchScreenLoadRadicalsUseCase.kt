package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.use_case

import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.SearchScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.data.RadicalSearchListItem

class SearchScreenLoadRadicalsUseCase(
    private val appDataRepository: AppDataRepository,
) : SearchScreenContract.LoadRadicalsUseCase {

    override suspend fun load(): List<RadicalSearchListItem> {
        return appDataRepository.getRadicals()
            .groupBy { it.strokesCount }
            .toList()
            .sortedBy { it.first }
            .flatMap { (strokes, radicalData) ->
                val listItems = radicalData
                    .map {
                        RadicalSearchListItem.Character(
                            character = it.radical,
                            isEnabled = true
                        )
                    }
                    .sortedBy { it.character }

                mutableListOf<RadicalSearchListItem>().apply {
                    add(RadicalSearchListItem.StrokeGroup(strokes))
                    addAll(listItems)
                }
            }
    }

}