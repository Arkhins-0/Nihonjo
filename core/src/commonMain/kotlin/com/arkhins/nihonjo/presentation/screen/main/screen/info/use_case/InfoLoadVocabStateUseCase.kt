package com.arkhins.nihonjo.presentation.screen.main.screen.info.use_case

import kotlinx.coroutines.CoroutineScope
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.data.DetailedVocabReading
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.app_data.data.ReadingType
import com.arkhins.nihonjo.core.app_data.data.VocabReading
import com.arkhins.nihonjo.core.japanese.isKana
import com.arkhins.nihonjo.presentation.common.paginateable
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenData
import com.arkhins.nihonjo.presentation.screen.main.screen.info.VocabInfoData

class InfoLoadVocabStateUseCase(
    private val appDataRepository: AppDataRepository
) : InfoScreenContract.LoadVocabStateUseCase {

    override suspend fun invoke(
        data: InfoScreenData.Vocab,
        coroutineScope: CoroutineScope
    ): ScreenState {

        val targetWord: JapaneseWord = when {
            data.id == null || data.kanaReading == null -> appDataRepository
                .findWords(null, data.kanjiReading, data.kanaReading)
                .firstOrNull()

            else -> appDataRepository.getWord(data.id, data.kanjiReading, data.kanaReading)
        } ?: return ScreenState.NoData(data)

        val detailedWord = appDataRepository.getDetailedWord(targetWord.id)
            ?: return ScreenState.NoData(data)

        val reading = targetWord.reading
        val matchingSenses = detailedWord.senseList
            .filter { vocabSense -> vocabSense.readings.any { it.matches(reading) } }
            .map {
                VocabInfoData.Sense(
                    glossary = it.glossary.joinToString(),
                    otherReadings = it.readings.filterNot { it.matches(reading) },
                    pos = it.partOfSpeechList.joinToString().takeIf { it.isNotEmpty() }
                )
            }

        val sentenceSearchReading = reading.run { kanjiReading ?: kanaReading }
        val sentencePaginateable = paginateable(
            coroutineScope = coroutineScope,
            limit = appDataRepository.getSentencesWithTextCount(sentenceSearchReading),
            load = { offset ->
                appDataRepository.getSentencesWithText(
                    text = sentenceSearchReading,
                    offset = offset,
                    limit = InfoScreenContract.ListPageItemsCount
                )
            }
        )

        val vocabInfoData = VocabInfoData(
            word = targetWord,
            senseList = matchingSenses,
            detailedJapaneseWord = detailedWord,
            sentences = sentencePaginateable,
            letters = loadLetters(sentenceSearchReading)
        )

        return ScreenState.Loaded.Vocab(vocabInfoData)
    }

    /** The word's characters for the "Its kanji" cards: a kanji's first meanings and readings. */
    private suspend fun loadLetters(text: String): List<VocabInfoData.WordLetter> =
        text.map { it.toString() }.distinct().map { character ->
            if (character.first().isKana()) {
                VocabInfoData.WordLetter(character, isKana = true, meaning = null, readings = null)
            } else {
                val meanings = runCatching { appDataRepository.getMeanings(character) }.getOrDefault(emptyList())
                val readings = runCatching { appDataRepository.getReadings(character) }.getOrDefault(emptyMap())
                val on = readings.filterValues { it == ReadingType.ON }.keys.take(2)
                val kun = readings.filterValues { it == ReadingType.KUN }.keys.take(1)
                VocabInfoData.WordLetter(
                    character = character,
                    isKana = false,
                    meaning = meanings.take(2).joinToString(", ").ifEmpty { null },
                    readings = (on + kun).joinToString(" · ").ifEmpty { null }
                )
            }
        }

    private fun DetailedVocabReading.matches(vocabReading: VocabReading): Boolean {
        return kanji == vocabReading.kanjiReading && kana == vocabReading.kanaReading
    }

}