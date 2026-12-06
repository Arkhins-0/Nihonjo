package com.arkhins.nihonjo.core.app_data

import kotlinx.coroutines.Deferred
import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.BuildConfig
import com.arkhins.nihonjo.core.app_data.data.CharacterRadical
import com.arkhins.nihonjo.core.app_data.data.DetailedJapaneseWord
import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.app_data.data.KanjiData
import com.arkhins.nihonjo.core.app_data.data.RadicalData
import com.arkhins.nihonjo.core.app_data.data.ReadingType
import com.arkhins.nihonjo.core.app_data.db.AppDataDatabase

const val AppDataDatabaseVersion: Long = BuildConfig.appDataDatabaseVersion.toLong()
const val AppDataDatabaseResourceName: String = BuildConfig.appDataAssetName

interface AppDataDatabaseProvider {
    fun provideAsync(): Deferred<AppDataDatabase>
}

interface AppDataRepository {

    suspend fun getStrokes(character: String): List<String>

    /** Every character written with [strokeCount] strokes (kanji and kana alike), for draw to search. */
    suspend fun getCharactersWithStrokeCount(strokeCount: Int): List<CharacterStrokes>
    suspend fun getRadicalsInCharacter(character: String): List<CharacterRadical>

    suspend fun getMeanings(kanji: String): List<String>
    suspend fun getReadings(kanji: String): Map<String, ReadingType>
    suspend fun getClassificationsForKanji(kanji: String): List<String>
    suspend fun getKanjiForClassification(classification: String): List<String>
    suspend fun getCharacterReadingsOfLength(length: Int, limit: Int): List<String>
    suspend fun getData(kanji: String): KanjiData?

    suspend fun getRadicals(): List<RadicalData>
    suspend fun getCharactersWithRadicals(radicals: List<String>): List<String>
    suspend fun getAllRadicalsInCharactersWithSelectedRadicals(radicals: Set<String>): List<String>

    suspend fun getWordsWithTextCount(text: String): Int
    suspend fun getWordsWithText(
        text: String,
        offset: Int = 0,
        limit: Int = Int.MAX_VALUE
    ): List<JapaneseWord>

    suspend fun getWordExamples(letter: String): List<JapaneseWord>

    suspend fun getWord(id: Long, kanjiReading: String?, kanaReading: String): JapaneseWord?
    suspend fun findWords(
        id: Long?,
        kanjiReading: String?,
        kanaReading: String?
    ): List<JapaneseWord>

    /**
     * Which of [forms] are how words are written, each with its matches most common first: the
     * word, the form found and, for a kanji form, the kana it is read with.
     */
    suspend fun findWordForms(forms: Collection<String>): Map<String, List<WordForm>>

    suspend fun getKanaWordsWithTextCount(text: String): Int
    suspend fun getKanaWords(char: String, limit: Int, offset: Int): List<JapaneseWord>
    suspend fun getDetailedWord(id: Long): DetailedJapaneseWord?

    suspend fun getImportDeckWordsCount(classification: String): Int
    suspend fun getImportDeckWords(classification: String): List<ImportDeckWord>

    suspend fun getSentencesWithTextCount(text: String): Int
    suspend fun getSentencesWithText(
        text: String,
        offset: Int = 0,
        limit: Int = Int.MAX_VALUE
    ): List<Sentence>

    suspend fun getWordSenses(idList: Set<Long>): List<VocabSenseGroup>

    // Dictionary search by English and romaji, and the JLPT word lists

    /** JLPT words whose English meaning holds [text] as a whole word, best matches first. */
    suspend fun searchJlptWordsByMeaning(text: String): List<DictionaryWordRef>

    /** Any dictionary word whose English meaning holds [text] as a whole word. Slow: call off the main thread. */
    suspend fun searchAllWordsByMeaning(text: String, limit: Int): List<DictionaryWordRef>

    /** Words with a kana reading holding [hiragana] or [katakana], the reading itself first. */
    suspend fun searchWordsByKana(hiragana: String, katakana: String, limit: Int): List<DictionaryWordRef>

    /** One JLPT level's words; [deck] is "n5" to "n1". */
    suspend fun getJlptDeckWords(deck: String): List<DictionaryWordRef>

    /** How many words each level has, by deck ("n5" to "n1"). */
    suspend fun getJlptDeckSizes(): Map<String, Int>

    /** The easiest JLPT level ("N5" to "N1") of each word that is on a list. */
    suspend fun getJlptLevels(ids: Collection<Long>): Map<Long, String>

    /** The full words for search results; with [meaning], the sense holding it is shown. */
    suspend fun getWordsFromRefs(refs: List<DictionaryWordRef>, meaning: String?): List<JapaneseWord>

    /** One N5 or N4 word for the day: the same all day, another the next. */
    suspend fun getWordOfTheDay(dayNumber: Long): WordOfTheDay?

    suspend fun getWordCount(): Int

}

/** A word found by a search, before its whole entry is read. [rank] 0 is an exact match. */
/** A written form of a word: [form] as found, read [kana]. */
data class WordForm(
    val entryId: Long,
    val form: String,
    val kana: String,
    val isKana: Boolean
)

/** A character's stroke paths in writing order, and its newspaper frequency rank when it has one. */
data class CharacterStrokes(
    val character: String,
    val strokes: List<String>,
    val frequency: Int?
)

data class DictionaryWordRef(
    val id: Long,
    val kanji: String?,
    val kana: String?,
    val rank: Int = 2,
    val level: String? = null
)

data class WordOfTheDay(
    val word: JapaneseWord,
    val meaning: String,
    /** "N5" or "N4". */
    val level: String
)

data class ImportDeckWord(
    val id: Long,
    val kanji: String?,
    val kana: String,
    val meaning: String?
)

class VocabSenseGroup(
    val wordId: Long,
    val senseList: List<Sense>
) {

    data class Sense(
        val glossary: List<String>,
        val kanjiRestrictions: List<String>,
        val kanaRestrictions: List<String>
    )

    private fun getMatchingSense(kanjiReading: String?, kanaReading: String): Sense {
        return senseList.first {
            val kanjiCheck = kanjiReading == null ||
                    it.kanjiRestrictions.isEmpty() ||
                    it.kanjiRestrictions.contains(kanjiReading)
            val kanaCheck = it.kanaRestrictions.isEmpty() ||
                    it.kanaRestrictions.contains(kanaReading)
            kanjiCheck && kanaCheck
        }
    }

    fun getMatchingMeaning(kanjiReading: String?, kanaReading: String): String {
        return getMatchingSense(kanjiReading, kanaReading).glossary.joinToString()
    }

}

data class Sentence(
    val value: String,
    val translation: String,
    val furigana: FuriganaString
)

@Serializable
sealed interface WordClassification {

    val dbValue: String

    @Serializable
    data class JLPT(
        val level: Int
    ) : WordClassification {

        override val dbValue: String = "n$level"

        companion object {
            val all: List<JLPT> = (5 downTo 1).map { JLPT(it) }
        }
    }

    @Serializable
    data class Other(
        val index: Int
    ) : WordClassification {

        override val dbValue: String = "o$index"

        companion object {
            val all: List<Other> = (1..12).map { Other(it) }
        }
    }

}