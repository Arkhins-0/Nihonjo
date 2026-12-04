package com.arkhins.nihonjo.presentation.screen.main.screen.info

import androidx.compose.ui.graphics.Path
import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.core.app_data.Sentence
import com.arkhins.nihonjo.core.app_data.data.DetailedJapaneseWord
import com.arkhins.nihonjo.core.app_data.data.DetailedVocabReading
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.japanese.CharacterClassification
import com.arkhins.nihonjo.core.japanese.KanaReading
import com.arkhins.nihonjo.presentation.common.Paginateable
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiRadicalsSectionData

@Serializable
sealed interface InfoScreenData {

    @Serializable
    data class Letter(
        val letter: String
    ) : InfoScreenData

    @Serializable
    data class Vocab(
        val id: Long?,
        val kanjiReading: String?,
        val kanaReading: String?
    ) : InfoScreenData

}

fun JapaneseWord.toInfoScreenData() = InfoScreenData.Vocab(
    id = id,
    kanjiReading = reading.kanjiReading,
    kanaReading = reading.kanaReading
)

sealed interface LetterInfoData {

    val character: String
    val strokes: List<Path>

    val vocab: Paginateable<JapaneseWord>
    val sentences: Paginateable<Sentence>

    data class Kana(
        override val character: String,
        override val strokes: List<Path>,
        val kanaSystem: CharacterClassification.Kana,
        val reading: KanaReading,
        override val vocab: Paginateable<JapaneseWord>,
        override val sentences: Paginateable<Sentence>
    ) : LetterInfoData

    data class Kanji(
        override val character: String,
        override val strokes: List<Path>,
        val on: List<String>,
        val kun: List<String>,
        val meanings: List<String>,
        val grade: Int?,
        val jlptLevel: Int?,
        val frequency: Int?,
        val radicalsSectionData: KanjiRadicalsSectionData,
        val displayRadicals: List<String>,
        override val vocab: Paginateable<JapaneseWord>,
        override val sentences: Paginateable<Sentence>
    ) : LetterInfoData

}

data class VocabInfoData(
    val word: JapaneseWord,
    val senseList: List<Sense>,
    val detailedJapaneseWord: DetailedJapaneseWord,
    val sentences: Paginateable<Sentence>,
    /** Each character of the word once, with a kanji's meaning and readings for its card. */
    val letters: List<WordLetter> = emptyList()
) {

    data class WordLetter(
        val character: String,
        val isKana: Boolean,
        val meaning: String?,
        val readings: String?
    )

    data class Sense(
        val glossary: String,
        val otherReadings: List<DetailedVocabReading>,
        val pos: String?
    )

}
