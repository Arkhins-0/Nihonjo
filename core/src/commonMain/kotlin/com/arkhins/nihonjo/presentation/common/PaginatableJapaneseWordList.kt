package com.arkhins.nihonjo.presentation.common

import com.arkhins.nihonjo.core.app_data.data.JapaneseWord

data class PaginatableJapaneseWordList(
    val totalCount: Int,
    val items: List<JapaneseWord>
) {
    val canLoadMore: Boolean = totalCount > items.size
}