package com.arkhins.nihonjo.core.app_data

import kotlinx.coroutines.Deferred
import com.arkhins.nihonjo.core.app_data.data.CharacterRadical
import com.arkhins.nihonjo.core.app_data.data.DetailedJapaneseWord
import com.arkhins.nihonjo.core.app_data.data.DetailedVocabReading
import com.arkhins.nihonjo.core.app_data.data.withJapanesePunctuation
import com.arkhins.nihonjo.core.app_data.data.DetailedVocabSense
import com.arkhins.nihonjo.core.app_data.data.FuriganaDBEntityCreator
import com.arkhins.nihonjo.core.app_data.data.FuriganaString
import com.arkhins.nihonjo.core.app_data.data.FuriganaStringCompound
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.app_data.data.KanjiData
import com.arkhins.nihonjo.core.app_data.data.RadicalData
import com.arkhins.nihonjo.core.app_data.data.ReadingType
import com.arkhins.nihonjo.core.app_data.data.VocabReading
import com.arkhins.nihonjo.core.app_data.data.VocabReadingInfo
import com.arkhins.nihonjo.core.app_data.db.AppDataDatabase
import com.arkhins.nihonjo.core.appdata.db.LettersQueries
import com.arkhins.nihonjo.core.appdata.db.VocabQueries
import com.arkhins.nihonjo.core.japanese.englishWordPattern
import com.arkhins.nihonjo.core.logger.Logger

class SqlDelightAppDataRepository(
    private val deferredDatabase: Deferred<AppDataDatabase>
) : AppDataRepository {

    private suspend fun <T> lettersQuery(
        transactionScope: LettersQueries.() -> T
    ): T {
        val queries = deferredDatabase.await().lettersQueries
        return queries.transactionWithResult { queries.transactionScope() }
    }

    private suspend fun <T> vocabQuery(
        transactionScope: VocabQueries.() -> T
    ): T {
        val queries = deferredDatabase.await().vocabQueries
        return queries.transactionWithResult { queries.transactionScope() }
    }

    override suspend fun getStrokes(character: String): List<String> = lettersQuery {
        getStrokes(character).executeAsList()
    }

    override suspend fun getCharactersWithStrokeCount(
        strokeCount: Int
    ): List<CharacterStrokes> = lettersQuery {
        getStrokesOfCharactersWithStrokeCount(strokeCount.toLong()).executeAsList()
            .groupBy { it.character }
            .map { (character, rows) ->
                CharacterStrokes(
                    character = character,
                    strokes = rows.map { it.stroke_path },
                    frequency = rows.first().frequency?.toInt()
                )
            }
    }

    override suspend fun getRadicalsInCharacter(
        character: String
    ): List<CharacterRadical> = lettersQuery {
        getCharacterRadicals(character).executeAsList().map {
            it.run {
                CharacterRadical(
                    character = character,
                    radical = radical,
                    startPosition = start_stroke.toInt(),
                    strokesCount = strokes_count.toInt()
                )
            }
        }
    }

    override suspend fun getMeanings(kanji: String): List<String> = lettersQuery {
        getKanjiMeanings(kanji).executeAsList()
    }

    override suspend fun getReadings(
        kanji: String
    ): Map<String, ReadingType> = lettersQuery {
        getKanjiReadings(kanji).executeAsList().associate { readingData ->
            readingData.reading to ReadingType.entries
                .find { it.value == readingData.reading_type }!!
        }
    }

    override suspend fun getClassificationsForKanji(kanji: String): List<String> = lettersQuery {
        getClassificationsForKanji(kanji).executeAsList()
    }

    override suspend fun getKanjiForClassification(
        classification: String
    ): List<String> = lettersQuery {
        // Most rows of the base data end in a stray carriage return: dropped, or a deck made
        // from them holds "日\r" and no theme, lesson order or picture finds its kanji.
        getKanjiWithClassification(classification).executeAsList().map { it.trimEnd('\r', '\n') }
    }

    override suspend fun getCharacterReadingsOfLength(
        length: Int, limit: Int
    ): List<String> = vocabQuery {
        getVocabKanaReadingsOfLength(length.toLong(), limit.toLong()).executeAsList()
    }

    override suspend fun getData(kanji: String): KanjiData? = lettersQuery {
        getKanjiData(kanji).executeAsOneOrNull()?.run {
            KanjiData(
                kanji = kanji, frequency = frequency?.toInt(), variantFamily = variantFamily
            )
        }
    }

    override suspend fun getRadicals(): List<RadicalData> = lettersQuery {
        getRadicals().executeAsList().map { RadicalData(it.radical, it.strokesCount.toInt()) }
    }

    override suspend fun getCharactersWithRadicals(
        radicals: List<String>
    ): List<String> = lettersQuery {
        getCharsWithRadicals(radicals, radicals.size.toLong()).executeAsList()
    }

    override suspend fun getAllRadicalsInCharactersWithSelectedRadicals(
        radicals: Set<String>
    ): List<String> = lettersQuery {
        getAllRadicalsInCharactersWithSelectedRadicals(
            radicals,
            radicals.size.toLong()
        ).executeAsList()
    }


    override suspend fun getWordsWithTextCount(text: String): Int = vocabQuery {
        countWordElementsWithText(text = text, includeKanjiReadings = true)
    }

    override suspend fun getWordsWithText(
        text: String, offset: Int, limit: Int
    ): List<JapaneseWord> = vocabQuery {
        findWordElementsWithText(text = text, includeKanjiReadings = true, offset = offset, limit = limit)
            .map { element ->
                getWord(
                    id = element.entryId,
                    kanaReading = element.reading.takeIf { element.isKana },
                    kanjiReading = element.reading.takeIf { !element.isKana }
                )!!
            }
    }

    /** A word's spelling that holds a searched text. */
    private class FoundWordElement(val entryId: Long, val reading: String, val isKana: Boolean)

    // With a kanji in the text, the search tables give the rows holding it at once; the
    // results and their order are the same as the full scan's (dictionary/tool/search_index.py).

    private fun VocabQueries.countWordElementsWithText(text: String, includeKanjiReadings: Boolean): Int {
        val key = searchKeyOf(text)
        val count = if (key == null) {
            getCountOfVocabReadingsWithText(text = text, includeKanjiReadings = includeKanjiReadings)
                .executeAsOne()
        } else {
            getCountOfVocabReadingsWithTextByKey(
                keyCharacter = key,
                text = text,
                includeKanjiReadings = includeKanjiReadings
            ).executeAsOne()
        }
        return count.toInt()
    }

    private fun VocabQueries.findWordElementsWithText(
        text: String,
        includeKanjiReadings: Boolean,
        offset: Int,
        limit: Int
    ): List<FoundWordElement> {
        val key = searchKeyOf(text)
        return if (key == null) {
            getVocabReadingsWithText(
                text = text,
                includeKanjiReadings = includeKanjiReadings,
                offset = offset.toLong(),
                limit = limit.toLong()
            ).executeAsList().map { FoundWordElement(it.entry_id, it.reading, it.isKana == 1L) }
        } else {
            getVocabReadingsWithTextByKey(
                keyCharacter = key,
                text = text,
                includeKanjiReadings = includeKanjiReadings,
                offset = offset.toLong(),
                limit = limit.toLong()
            ).executeAsList().map { FoundWordElement(it.entry_id, it.reading, it.isKana == 1L) }
        }
    }

    override suspend fun getWordExamples(letter: String): List<JapaneseWord> {
        val entries = lettersQuery { getVocabExamplesForLetter(letter).executeAsList() }

        val wordIdList = entries.map { it.vocab_id }.toSet()
        val vocabSenses = getWordSenses(wordIdList).associateBy { it.wordId }

        return vocabQuery {
            entries.map { entry ->
                val sense = vocabSenses.getValue(entry.vocab_id)
                    .senseList.first()

                JapaneseWord(
                    id = entry.vocab_id,
                    reading = VocabReading(
                        kanjiReading = entry.kanji,
                        kanaReading = entry.kana,
                        furigana = entry.kanji?.let { searchFurigana(entry.kanji, entry.kana) }
                            ?.executeAsOneOrNull()
                            ?.parseAsFurigana()
                    ),
                    glossary = sense.glossary,
                    partOfSpeechList = emptyList()
                )
            }
        }
    }

    override suspend fun getWord(
        id: Long,
        kanjiReading: String?,
        kanaReading: String
    ): JapaneseWord? = vocabQuery {
        getWord(
            id = id,
            kanaReading = kanaReading,
            kanjiReading = kanjiReading
        )
    }

    override suspend fun findWords(
        id: Long?,
        kanjiReading: String?,
        kanaReading: String?
    ): List<JapaneseWord> = vocabQuery {
        val elements = findVocabElementsByIdOrReading(
            entryId = id ?: -1,
            kanjiReading = kanjiReading ?: "",
            kanaReading = kanaReading ?: ""
        ).executeAsList()

        elements.groupBy { it.entry_id }
            .filter { id == null || id == it.key }
            .mapNotNull { (wordId, elements) ->

                when {
                    kanjiReading != null && kanaReading != null -> {
                        getWord(
                            id = wordId,
                            kanaReading = kanaReading,
                            kanjiReading = kanjiReading
                        )
                    }

                    kanjiReading == null && kanaReading == null -> {
                        val element = elements.first()
                        getWord(
                            id = wordId,
                            kanaReading = element.reading.takeIf { element.isKana == 1L },
                            kanjiReading = element.reading.takeIf { element.isKana == 0L }
                        )
                    }

                    else -> {
                        val element = elements
                            .firstOrNull { it.reading == kanjiReading || it.reading == kanaReading }
                            ?: return@mapNotNull null
                        getWord(
                            id = wordId,
                            kanaReading = element.reading.takeIf { element.isKana == 1L },
                            kanjiReading = element.reading.takeIf { element.isKana == 0L }
                        )
                    }
                }
            }
    }

    override suspend fun findWordForms(forms: Collection<String>): Map<String, List<WordForm>> = vocabQuery {
        if (forms.isEmpty()) return@vocabQuery emptyMap()
        // Batches stay well under SQLite's limit on bound values.
        val unique = forms.distinct()
        val kanjiRows = unique.chunked(400).flatMap { findKanjiFormsIn(it).executeAsList() }
        val kanaRows = unique.chunked(400).flatMap { findKanaFormsIn(it).executeAsList() }

        // A kanji form is read with the first kana reading of its word that isn't kept to other spellings.
        val entries = kanjiRows.map { it.entry_id }.distinct()
        val kanaOfEntries = entries.chunked(400).flatMap { getKanaElementsOfEntries(it).executeAsList() }
            .groupBy { it.entry_id }
        val restrictions = entries.chunked(400).flatMap { getKanaRestrictionsOfEntries(it).executeAsList() }
            .groupBy({ it.element_id }, { it.restricted_kanji })

        fun rank(priority: Long?) = priority ?: Long.MAX_VALUE
        val kanji = kanjiRows.mapNotNull { row ->
            val kana = kanaOfEntries[row.entry_id]?.firstOrNull { element ->
                restrictions[element.element_id]?.contains(row.reading) ?: true
            } ?: return@mapNotNull null
            Triple(row.reading, rank(row.priority), WordForm(row.entry_id, row.reading, kana.reading, isKana = false))
        }
        val kana = kanaRows.map { row ->
            Triple(row.reading, rank(row.priority), WordForm(row.entry_id, row.reading, row.reading, isKana = true))
        }
        (kanji + kana).groupBy({ it.first }) { it }
            .mapValues { (_, found) -> found.sortedBy { it.second }.map { it.third }.distinctBy { it.entryId } }
    }

    override suspend fun getKanaWordsWithTextCount(text: String): Int = vocabQuery {
        countWordElementsWithText(text = text, includeKanjiReadings = false)
    }

    override suspend fun getKanaWords(
        char: String,
        limit: Int,
        offset: Int
    ): List<JapaneseWord> = vocabQuery {
        findWordElementsWithText(
            text = char,
            includeKanjiReadings = false,
            offset = offset,
            limit = limit
        ).map { getWord(it.entryId, it.reading, null)!! }
    }

    override suspend fun getSentencesWithTextCount(text: String): Int = vocabQuery {
        runCatching {
            val key = searchKeyOf(text)
            val count = if (key == null) getSentencesWithTextCount(text).executeAsOne()
            else getSentencesWithTextByKeyCount(keyCharacter = key, text = text).executeAsOne()
            count.toInt()
        }.getOrElse {
            Logger.e(it.message ?: it.stackTraceToString())
            0
        }
    }

    override suspend fun getSentencesWithText(
        text: String,
        offset: Int,
        limit: Int
    ): List<Sentence> = vocabQuery {
        val rows = runCatching {
            // TODO remove try catch after investigation
            val key = searchKeyOf(text)
            if (key == null) {
                getSentencesWithText(text = text, offset = offset.toLong(), limit = limit.toLong())
                    .executeAsList()
                    .map { Triple(it.sentence, it.translation, it.furigana) }
            } else {
                getSentencesWithTextByKey(
                    keyCharacter = key,
                    text = text,
                    offset = offset.toLong(),
                    limit = limit.toLong()
                ).executeAsList().map { Triple(it.sentence, it.translation, it.furigana) }
            }
        }.getOrElse {
            Logger.e(it.message ?: it.stackTraceToString())
            emptyList()
        }

        rows.map { (sentence, translation, furigana) ->
            Sentence(
                value = sentence.withJapanesePunctuation(),
                translation = translation,
                furigana = furigana.parseAsFurigana().withJapanesePunctuation()
            )
        }
    }

    override suspend fun getWordSenses(idList: Set<Long>): List<VocabSenseGroup> = vocabQuery {
        idList.asSequence()
            .chunked(100)
            .flatMap { getVocabSensesWithDetails(it, DELIMITER).executeAsList() }
            .groupBy { it.entry_id }
            .map { (wordId, senseItems) ->
                VocabSenseGroup(
                    wordId = wordId,
                    senseList = senseItems.map {
                        VocabSenseGroup.Sense(
                            glossary = it.glosses!!.split(DELIMITER),
                            kanjiRestrictions = it.kanji_restrictions
                                ?.split(DELIMITER) ?: emptyList(),
                            kanaRestrictions = it.kana_restrictions
                                ?.split(DELIMITER) ?: emptyList()
                        )
                    }
                )
            }
    }

    override suspend fun getDetailedWord(id: Long): DetailedJapaneseWord? = vocabQuery {
        getDetailedWordInternal(id)
    }

    override suspend fun getImportDeckWordsCount(classification: String): Int = vocabQuery {
        getVocabDeckCardsCount(classification).executeAsOne().toInt()
    }

    override suspend fun getImportDeckWords(
        classification: String
    ): List<ImportDeckWord> = vocabQuery {
        getVocabDeckCards(classification)
            .executeAsList()
            .map {
                ImportDeckWord(
                    id = it.jmdict_seq,
                    kanji = it.kanji,
                    kana = it.kana,
                    meaning = it.definition
                )
            }
    }

    override suspend fun searchJlptWordsByMeaning(
        text: String
    ): List<DictionaryWordRef> = vocabQuery {
        searchJlptWordsByMeaning(text).executeAsList().map {
            DictionaryWordRef(
                id = it.jmdict_seq,
                kanji = it.kanji,
                kana = it.kana,
                rank = ((it.match_rank as Long?) ?: 2L).toInt(),
                level = (it.level_deck as String?)?.uppercase()
            )
        }
    }

    override suspend fun searchAllWordsByMeaning(
        text: String,
        limit: Int
    ): List<DictionaryWordRef> = vocabQuery {
        searchAllWordsByMeaning(text, limit.toLong()).executeAsList().map {
            DictionaryWordRef(
                id = it.entry_id,
                kanji = null,
                kana = null,
                rank = ((it.gloss_rank as Long?) ?: 2L).toInt()
            )
        }
    }

    override suspend fun searchWordsByKana(
        hiragana: String,
        katakana: String,
        limit: Int
    ): List<DictionaryWordRef> = vocabQuery {
        searchKanaReadings(hiragana, katakana, limit.toLong()).executeAsList().map {
            DictionaryWordRef(
                id = it.entry_id,
                kanji = null,
                kana = it.reading,
                rank = ((it.match_rank as Long?) ?: 2L).toInt()
            )
        }
    }

    override suspend fun getJlptDeckWords(deck: String): List<DictionaryWordRef> = vocabQuery {
        val level = deck.uppercase()
        getJlptDeckWords(deck).executeAsList()
            .distinctBy { it.jmdict_seq }
            .map { DictionaryWordRef(id = it.jmdict_seq, kanji = it.kanji, kana = it.kana, level = level) }
    }

    override suspend fun getJlptDeckSizes(): Map<String, Int> = vocabQuery {
        getJlptDeckSizes().executeAsList().associate { it.deck to it.words.toInt() }
    }

    override suspend fun getJlptLevels(ids: Collection<Long>): Map<Long, String> = vocabQuery {
        ids.distinct().chunked(500).flatMap { chunk ->
            getJlptLevelsForEntries(chunk).executeAsList().mapNotNull { row ->
                (row.level_deck as String?)?.let { row.jmdict_seq to it.uppercase() }
            }
        }.toMap()
    }

    override suspend fun getWordsFromRefs(
        refs: List<DictionaryWordRef>,
        meaning: String?
    ): List<JapaneseWord> = vocabQuery {
        val pattern = meaning?.takeIf { it.isNotBlank() }?.let { englishWordPattern(it) }
        refs.mapNotNull { getWordForRef(it, pattern) }
    }

    override suspend fun getWordOfTheDay(dayNumber: Long): WordOfTheDay? = vocabQuery {
        val count = getStarterDeckCardCount().executeAsOne()
        if (count <= 0L) return@vocabQuery null
        // A large odd step, so one day's word is far in the list from the day before's.
        val offset = ((dayNumber * 7919L) % count + count) % count
        val card = getStarterDeckCardAt(offset).executeAsOneOrNull() ?: return@vocabQuery null
        val word = getWordForRef(DictionaryWordRef(card.jmdict_seq, card.kanji, card.kana), null)
            ?: return@vocabQuery null
        WordOfTheDay(
            word = word,
            meaning = card.definition?.takeIf { it.isNotBlank() } ?: word.combinedGlossary(),
            level = card.deck.uppercase()
        )
    }

    override suspend fun getWordCount(): Int = vocabQuery {
        getVocabEntryCount().executeAsOne().toInt()
    }

    /**
     * The word as the results list shows it: the ref's spelling where the dictionary has it,
     * and, when searching a meaning, the sense that holds that meaning.
     */
    private fun VocabQueries.getWordForRef(
        ref: DictionaryWordRef,
        meaning: Regex?
    ): JapaneseWord? {
        val detailed = getDetailedWordInternal(ref.id) ?: return null

        fun pick(kanji: String?, kana: String?, matchKanji: Boolean): JapaneseWord? {
            val candidates = detailed.senseList.flatMap { sense ->
                sense.readings
                    .filter { (!matchKanji || it.kanji == kanji) && (kana == null || it.kana == kana) }
                    .map { sense to it }
            }
            if (candidates.isEmpty()) return null
            val (sense, reading) = meaning
                ?.let { pattern -> candidates.firstOrNull { (sense, _) -> sense.glossary.any { pattern.containsMatchIn(it) } } }
                ?: candidates.first()
            return JapaneseWord(
                id = ref.id,
                reading = VocabReading(
                    kanjiReading = reading.kanji,
                    kanaReading = reading.kana,
                    furigana = reading.furigana
                ),
                glossary = sense.glossary,
                partOfSpeechList = sense.partOfSpeechList
            )
        }

        return (if (ref.kanji != null) pick(ref.kanji, ref.kana, matchKanji = true) else null)
            ?: pick(null, ref.kana, matchKanji = false)
            ?: pick(null, null, matchKanji = false)
    }

    private fun VocabQueries.getDetailedWordInternal(id: Long): DetailedJapaneseWord? {
        val senseElements = getVocabSensesWithDetails(listOf(id), DELIMITER).executeAsList()

        val kanjiElements = getVocabKanjiElementsWithDetails(id, DELIMITER).executeAsList()
        val kanaElements = getVocabKanaElementsWithDetails(id, DELIMITER).executeAsList()

        if (senseElements.isEmpty() || (kanjiElements.isEmpty() && kanaElements.isEmpty())) {
            Logger.d("Not enough info about jmDictWord[$id]")
            return null
        }

        val kanaElementsWithReadings = kanaElements.associateWith {
            DetailedVocabReading(
                elementId = it.element_id,
                kanji = null,
                kana = it.reading,
                furigana = null,
                info = it.informations.parseAsVocabReadingInfoSet(),
                noKanji = it.no_kanji == 1L
            )
        }

        val kanjiReadings = kanjiElements.flatMap { kanjiElement ->
            val kanjiReadingInfo = kanjiElement.informations.parseAsVocabReadingInfoSet()

            val matchingKanaReadings = kanaElementsWithReadings.filter { (kanaElement, _) ->
                val restrictedKanji = kanaElement.restricted_kanji?.split(DELIMITER)
                    ?: emptyList()
                kanjiReadingInfo.contains(VocabReadingInfo.SearchOnlyKanjiForm) ||
                        restrictedKanji.isEmpty() ||
                        restrictedKanji.contains(kanjiElement.reading)
            }

            matchingKanaReadings.map { (kanaElement, kanaReading) ->
                val kanji = kanjiElement.reading
                val kana = kanaElement.reading
                DetailedVocabReading(
                    elementId = kanjiElement.element_id,
                    kanji = kanji,
                    kana = kana,
                    furigana = searchFurigana(kanji, kana).executeAsOneOrNull()?.parseAsFurigana(),
                    info = kanjiReadingInfo.plus(kanaReading.info),
                    noKanji = kanaReading.noKanji
                )
            }
        }

        val kanaReadings = kanaElementsWithReadings.values

        val allReadings = kanjiReadings.plus(kanaReadings).sortedWith(vocabReadingsComparator)

        val senseList = senseElements.map { senseElement ->
            val senseKanjiRestrictions = senseElement.kanji_restrictions?.split(DELIMITER)
                ?.toSet()
                ?: emptySet()

            val senseKanaRestrictions = senseElement.kana_restrictions?.split(DELIMITER)
                ?.toSet()
                ?: emptySet()

            val filteredReadings = allReadings.filter {
                val matchesKanjiRestrictions = senseKanjiRestrictions.isEmpty() ||
                        senseKanjiRestrictions.contains(it.kanji)

                val matchesKanaRestrictions = senseKanaRestrictions.isEmpty() ||
                        senseKanaRestrictions.contains(it.kana)

                matchesKanjiRestrictions && matchesKanaRestrictions
            }

            DetailedVocabSense(
                glossary = senseElement.glosses?.split(DELIMITER) ?: emptyList(),
                partOfSpeechList = senseElement.explanations?.split(DELIMITER) ?: emptyList(),
                readings = filteredReadings
            )
        }

        return DetailedJapaneseWord(
            id = id,
            senseList = senseList
        )
    }

    private fun VocabQueries.getWord(
        id: Long,
        kanaReading: String?,
        kanjiReading: String?,
    ): JapaneseWord? {
        val detailedWord = getDetailedWordInternal(id) ?: return null
        for (sense in detailedWord.senseList) {

            for (reading in sense.readings) {

                val matchesKanjiConstraint = kanjiReading == null || reading.kanji == kanjiReading
                val matchesKanaConstraint = kanaReading == null || reading.kana == kanaReading
                val matches = matchesKanjiConstraint && matchesKanaConstraint

                if (matches) {
                    return JapaneseWord(
                        id = id,
                        reading = VocabReading(
                            kanjiReading = reading.kanji,
                            kanaReading = reading.kana,
                            furigana = reading.furigana
                        ),
                        glossary = sense.glossary,
                        partOfSpeechList = sense.partOfSpeechList
                    )
                }

            }

        }
        Logger.d("Word not found, id[$id], kanaReading[$kanaReading], kanjiReading[$kanjiReading]")
        return null
    }

    private fun String.parseAsFurigana(): FuriganaString = FuriganaDBEntityCreator
        .fromJsonString(this)
        .map { FuriganaStringCompound(it.text, it.annotation) }
        .let { FuriganaString(it) }

    private fun String?.parseAsVocabReadingInfoSet(): Set<VocabReadingInfo> {
        return this?.split(DELIMITER)
            ?.map { jmDictInfoValue ->
                VocabReadingInfo.entries.firstOrNull { it.jmDictValue == jmDictInfoValue }
                    ?: error("No info with value[$jmDictInfoValue]")
            }
            ?.toSet()
            ?: emptySet()
    }

    companion object {

        private const val DELIMITER = "|||"

        /**
         * The first kanji of [text] (one code point, so two chars outside the BMP), which the
         * search tables index; null when the text has none and the full scan is used.
         */
        internal fun searchKeyOf(text: String): String? {
            var index = 0
            while (index < text.length) {
                val char = text[index]
                val next = text.getOrNull(index + 1)
                if (char in '\uD800'..'\uDBFF' && next != null && next in '\uDC00'..'\uDFFF') {
                    val codePoint = ((char.code - 0xD800) shl 10) + (next.code - 0xDC00) + 0x10000
                    if (isSearchKeyCodePoint(codePoint)) return text.substring(index, index + 2)
                    index += 2
                } else {
                    if (isSearchKeyCodePoint(char.code)) return char.toString()
                    index++
                }
            }
            return null
        }

        /** Must match is_search_character in dictionary/tool/search_index.py. */
        private fun isSearchKeyCodePoint(codePoint: Int): Boolean =
            codePoint in 0x3005..0x3007 ||      // 々 〆 〇
                    codePoint in 0x3400..0x4DBF ||
                    codePoint in 0x4E00..0x9FFF ||
                    codePoint in 0xF900..0xFAFF ||
                    codePoint in 0x20000..0x3FFFF

        private val readingInfoSetWithLowerPriority = setOf(
            VocabReadingInfo.IrregularKanaUsage,
            VocabReadingInfo.IrregularKanjiUsage,
            VocabReadingInfo.OutdatedKana,
            VocabReadingInfo.OutdatedKanji,
            VocabReadingInfo.SearchOnlyKanaForm,
            VocabReadingInfo.SearchOnlyKanjiForm,
            VocabReadingInfo.RarelyUsedKanjiForm,
            VocabReadingInfo.RarelyUsedKanaForm
        )

        // asc order -> false - 0, true - 1
        private val vocabReadingsComparator = compareBy<DetailedVocabReading>(
            { it.noKanji },
            { it.kanji == null || it.info.intersect(readingInfoSetWithLowerPriority).isNotEmpty() },
            { it.elementId }
        )

    }

}
