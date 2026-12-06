package com.arkhins.nihonjo.core.exam

import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.ImportDeckWord
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.course.GrammarPoint
import com.arkhins.nihonjo.core.course.GrammarReviewManager
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.ReadingPassage
import com.arkhins.nihonjo.core.course.ReadingProgressManager
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.srs.VocabPracticeType

/**
 * What a test or a listening drill can ask about at one level. The plain lists follow the
 * chosen [ExamPool]; the "all" lists are always the whole level, for wrong choices.
 */
class StudyPool(
    val words: List<ImportDeckWord>,
    val allWords: List<ImportDeckWord>,
    val kanji: List<KanjiFacts>,
    val allKanji: List<KanjiFacts>,
    val grammar: List<GrammarPoint>,
    val allGrammar: List<GrammarPoint>,
    val passages: List<ReadingPassage>,
    /** The written vocabulary questions (context, paraphrase, usage); the whole level, studied or not. */
    val vocab: ExamVocabFile = ExamVocabFile(),
    /** 文章の文法 texts; the whole level. */
    val textGrammar: List<ReadingPassage> = emptyList()
)

class KanjiFacts(val character: String, val readings: List<String>, val meaning: String?)

/** Loads a level's [StudyPool]: the JLPT lists, or only what the learner has started. */
class ExamPools(
    private val appData: AppDataRepository,
    private val content: CourseContentRepository,
    private val srsCards: SrsCardRepository,
    private val grammarReviews: GrammarReviewManager,
    private val readingProgress: ReadingProgressManager
) {

    /** [withKanji] is off for listening, which never asks about single kanji. */
    suspend fun load(level: JlptLevel, pool: ExamPool, withKanji: Boolean = true): StudyPool {
        val allWords = appData.getImportDeckWords(level.dbValue).filter { it.meaning.isNullOrBlank().not() }
        val allKanji = if (!withKanji) emptyList() else appData.getKanjiForClassification(level.dbValue).map { character ->
            KanjiFacts(
                character = character,
                readings = appData.getReadings(character).keys.map(::cleanReading).filter { it.isNotBlank() }.distinct(),
                meaning = appData.getMeanings(character).firstOrNull()
            )
        }
        val allGrammar = content.grammar(level)
        val allPassages = content.reading(level)
        val vocab = content.examVocab(level)
        val textGrammar = content.textGrammar(level)

        if (pool == ExamPool.Syllabus) {
            return StudyPool(allWords, allWords, allKanji, allKanji, allGrammar, allGrammar, allPassages, vocab, textGrammar)
        }

        // Only what's been started: an existing review card for the item.
        val keys = srsCards.getAll().keys
        val letterTypes = LetterPracticeType.srsPracticeTypeValues.toSet()
        val vocabTypes = VocabPracticeType.srsPracticeTypeValues.toSet()
        val studiedLetters = keys.filter { it.practiceType in letterTypes }.map { it.itemKey }.toSet()
        val studiedWords = keys.filter { it.practiceType in vocabTypes }.mapNotNull { it.itemKey.toLongOrNull() }.toSet()
        val learnedGrammar = grammarReviews.learnedIds()
        val readPassages = readingProgress.scores().keys

        return StudyPool(
            words = allWords.filter { it.id in studiedWords },
            allWords = allWords,
            kanji = allKanji.filter { it.character in studiedLetters },
            allKanji = allKanji,
            grammar = allGrammar.filter { it.id in learnedGrammar },
            allGrammar = allGrammar,
            // Only passages already read. With none read, Reading is left out and the test says so.
            passages = allPassages.filter { it.id in readPassages },
            vocab = vocab,
            textGrammar = textGrammar
        )
    }

    /** Kun readings come as "た.べる" or "-かた": show them as plain kana. */
    private fun cleanReading(reading: String): String = reading.replace(".", "").replace("-", "").trim()

}

/** Three wrong answers: alike ones first, then close ones, then any. Null when there aren't three. */
internal fun pickAlike(
    candidates: List<String>,
    right: String,
    alike: (String) -> Boolean,
    close: (String) -> Boolean
): List<String>? {
    val pool = candidates.filter { it.isNotBlank() && it != right }.distinct().shuffled()
    val picked = (pool.filter(alike) + pool.filter(close) + pool).distinct().take(3)
    return picked.takeIf { it.size == 3 }
}

/**
 * Three wrong spellings for a 表記 question: the word with a kanji swapped for one that looks
 * like it (休む, 体む), the way the JLPT asks it. A swap that spells another word read the same way
 * (会う for 合う) is a right answer too, so it's left out. Other words of the same length fill in
 * when the word has too few look-alikes.
 */
internal fun writingChoices(word: ImportDeckWord, all: List<ImportDeckWord>): List<String>? {
    val right = word.kanji ?: return null
    val sameReading = all.filter { it.kana == word.kana }.mapNotNull { it.kanji }.toSet()
    val swapped = KanjiLookalikes.misspellings(right).filter { it !in sameReading }.take(3)
    if (swapped.size == 3) return swapped
    val others = pickAlike(
        candidates = all.mapNotNull { it.kanji }.filter { it != right && it !in sameReading && it !in swapped },
        right = right,
        alike = { it.length == right.length && it.any { c -> c in right } },
        close = { it.length == right.length }
    ) ?: return null
    return (swapped + others).distinct().take(3).takeIf { it.size == 3 }
}

/** The first sense of a dictionary meaning, short enough for an answer button. */
internal fun shortMeaning(meaning: String?): String? = meaning
    ?.split(";")?.firstOrNull()
    ?.trim()
    ?.let { if (it.length > 60) it.take(57).trimEnd(',', ' ') + "…" else it }
    ?.takeIf { it.isNotBlank() }
