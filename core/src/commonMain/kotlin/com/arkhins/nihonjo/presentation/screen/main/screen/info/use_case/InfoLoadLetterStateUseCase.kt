package com.arkhins.nihonjo.presentation.screen.main.screen.info.use_case

import com.arkhins.nihonjo.core.app_data.data.kanjiParts
import kotlinx.coroutines.CoroutineScope
import com.arkhins.nihonjo.core.analytics.AnalyticsManager
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.Sentence
import com.arkhins.nihonjo.core.app_data.data.CharacterRadical
import com.arkhins.nihonjo.core.app_data.data.ReadingType
import com.arkhins.nihonjo.core.japanese.CharacterClassification
import com.arkhins.nihonjo.core.japanese.CharacterClassifier
import com.arkhins.nihonjo.core.japanese.getKanaInfo
import com.arkhins.nihonjo.core.japanese.isKana
import com.arkhins.nihonjo.presentation.common.Paginateable
import com.arkhins.nihonjo.presentation.common.paginateable
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiRadicalDetails
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiRadicalsSectionData
import com.arkhins.nihonjo.presentation.common.ui.kanji.parseKanjiStrokes
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.info.InfoScreenData
import com.arkhins.nihonjo.presentation.screen.main.screen.info.LetterInfoData

class InfoLoadLetterStateUseCase(
    private val appDataRepository: AppDataRepository,
    private val characterClassifier: CharacterClassifier,
    private val analyticsManager: AnalyticsManager
) : InfoScreenContract.LoadLetterStateUseCase {

    companion object {
        private const val NoStrokesErrorMessage = "No strokes found"
    }

    override suspend operator fun invoke(
        character: String,
        coroutineScope: CoroutineScope
    ): ScreenState {
        return kotlin.runCatching {
            val char = character.first()
            val data = when {
                char.isKana() -> getKana(character, coroutineScope)
                else -> getKanji(character, coroutineScope)
            }
            ScreenState.Loaded.Letter(data)
        }.getOrElse {
            analyticsManager.sendEvent("kanji_info_loading_error") {
                put("message", it.message ?: "No message")
            }
            ScreenState.NoData(InfoScreenData.Letter(character))
        }
    }

    private suspend fun getKana(
        character: String,
        coroutineScope: CoroutineScope
    ): LetterInfoData.Kana {
        val kanaInfo = getKanaInfo(character.first())
        return LetterInfoData.Kana(
            character = character,
            strokes = getStrokes(character),
            kanaSystem = kanaInfo.classification,
            reading = kanaInfo.reading,
            vocab = getPaginateableVocab(character, coroutineScope),
            sentences = getPaginateableSentences(character, coroutineScope)
        )
    }

    private suspend fun getKanji(
        character: String,
        coroutineScope: CoroutineScope
    ): LetterInfoData.Kanji {
        val kanjiData = appDataRepository.getData(character)

        val readings = appDataRepository.getReadings(character)
        val onReadings = readings.filter { it.value == ReadingType.ON }
            .map { it.key }
        val kunReadings = readings.filter { it.value == ReadingType.KUN }
            .map { it.key }

        val classifications = characterClassifier.get(character)
        val strokes = getStrokes(character)
        val radicals = getRadicals(character).sortedWith(
            compareBy<CharacterRadical> { it.startPosition }
                .thenByDescending { it.strokesCount }
        )

        return LetterInfoData.Kanji(
            character = character,
            strokes = strokes,
            meanings = appDataRepository.getMeanings(character),
            on = onReadings,
            kun = kunReadings,
            grade = classifications.find { it is CharacterClassification.Grade }
                ?.let { it as CharacterClassification.Grade }
                ?.number,
            jlptLevel = classifications.find { it is CharacterClassification.JLPT }
                ?.let { it as CharacterClassification.JLPT }
                ?.level,
            frequency = kanjiData?.frequency,
            radicalsSectionData = KanjiRadicalsSectionData(
                strokes = strokes,
                // The kanji's own parts, as in lessons: 四 is 囗 and 儿, not 口, ノ, 儿 and 口 again.
                radicals = radicals.kanjiParts(character).map {
                    KanjiRadicalDetails(
                        value = it.radical,
                        strokeIndicies = it.strokeIndices,
                        meanings = appDataRepository.getMeanings(it.radical)
                    )
                }
            ),
            displayRadicals = radicals.kanjiParts(character).map { it.radical },
            vocab = getPaginateableVocab(character, coroutineScope),
            sentences = getPaginateableSentences(character, coroutineScope)
        )
    }

    private suspend fun getStrokes(character: String) = parseKanjiStrokes(
        appDataRepository.getStrokes(character)
    ).also { require(it.isNotEmpty()) { NoStrokesErrorMessage } }

    private suspend fun getRadicals(character: String) = appDataRepository
        .getRadicalsInCharacter(character)
        .sortedBy { it.strokesCount }

    private suspend fun getPaginateableVocab(
        letter: String,
        coroutineScope: CoroutineScope
    ) = paginateable(
        coroutineScope = coroutineScope,
        limit = appDataRepository.getWordsWithTextCount(letter),
        load = { offset ->
            appDataRepository.getWordsWithText(
                text = letter,
                offset = offset,
                limit = InfoScreenContract.ListPageItemsCount
            )
        }
    )

    private suspend fun getPaginateableSentences(
        character: String,
        coroutineScope: CoroutineScope
    ): Paginateable<Sentence> = paginateable(
        coroutineScope,
        limit = appDataRepository.getSentencesWithTextCount(character),
        load = { offset ->
            appDataRepository.getSentencesWithText(
                text = character,
                offset = offset,
                limit = InfoScreenContract.ListPageItemsCount
            )
        }
    )

}