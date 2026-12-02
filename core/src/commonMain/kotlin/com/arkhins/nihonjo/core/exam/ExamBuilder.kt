package com.arkhins.nihonjo.core.exam

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.ImportDeckWord
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.course.GrammarPoint
import com.arkhins.nihonjo.core.course.GrammarQuizItem
import com.arkhins.nihonjo.core.course.GrammarReviewManager
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.ReadingPassage
import com.arkhins.nihonjo.core.course.ReadingProgressManager
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.srs.SrsCardRepository
import com.arkhins.nihonjo.core.srs.VocabPracticeType

/**
 * Builds a test from data the app already has: the JLPT word and kanji lists, the course's
 * grammar quizzes (fill-in and ordering) and its reading passages. Wrong choices come from
 * the same level and look alike (same length, a shared kana or kanji) so they aren't giveaways.
 */
class ExamBuilder(
    private val appData: AppDataRepository,
    private val content: CourseContentRepository,
    private val srsCards: SrsCardRepository,
    private val grammarReviews: GrammarReviewManager,
    private val readingProgress: ReadingProgressManager
) {

    suspend fun build(config: ExamConfig): Exam = withContext(Dispatchers.IO) {
        val level = config.level
        val pool = loadPool(level, config.pool)

        val perSection: Map<ExamSection, Int> = if (config.mock) {
            mapOf(
                ExamSection.Vocabulary to MockShape.vocabulary,
                ExamSection.Grammar to MockShape.grammar,
                ExamSection.Reading to MockShape.readingPassages
            )
        } else {
            val sections = config.sections.ifEmpty { ExamSection.entries }
            val base = config.questionCount / sections.size
            val extra = config.questionCount % sections.size
            sections.mapIndexed { i, s -> s to base + if (i < extra) 1 else 0 }.toMap()
        }

        val questions = mutableListOf<ExamQuestion>()
        ExamSection.entries.forEach { section ->
            val count = perSection[section] ?: return@forEach
            questions += when (section) {
                ExamSection.Vocabulary -> vocabulary(pool, count, config.mock)
                ExamSection.Grammar -> grammar(pool.grammar, count, config.mock)
                // A mock exam counts passages; a custom test counts questions.
                ExamSection.Reading -> reading(pool.passages, count, byPassages = config.mock)
            }
        }

        Exam(
            config = config,
            questions = questions.mapIndexed { i, q -> q.copy(id = "q$i") }
        )
    }

    // region Pool

    private class Pool(
        val words: List<ImportDeckWord>,
        val allWords: List<ImportDeckWord>,
        val kanji: List<KanjiFacts>,
        val allKanji: List<KanjiFacts>,
        val grammar: List<GrammarPoint>,
        val passages: List<ReadingPassage>
    )

    private class KanjiFacts(val character: String, val readings: List<String>, val meaning: String?)

    private suspend fun loadPool(level: JlptLevel, pool: ExamPool): Pool {
        val allWords = appData.getImportDeckWords(level.dbValue).filter { it.meaning.isNullOrBlank().not() }
        val allKanji = appData.getKanjiForClassification(level.dbValue).map { character ->
            KanjiFacts(
                character = character,
                readings = appData.getReadings(character).keys.map(::cleanReading).filter { it.isNotBlank() }.distinct(),
                meaning = appData.getMeanings(character).firstOrNull()
            )
        }
        val allGrammar = content.grammar(level)
        val allPassages = content.reading(level)

        if (pool == ExamPool.Syllabus) {
            return Pool(allWords, allWords, allKanji, allKanji, allGrammar, allPassages)
        }

        // Only what's been started: an existing review card for the item.
        val keys = srsCards.getAll().keys
        val letterTypes = LetterPracticeType.srsPracticeTypeValues.toSet()
        val vocabTypes = VocabPracticeType.srsPracticeTypeValues.toSet()
        val studiedLetters = keys.filter { it.practiceType in letterTypes }.map { it.itemKey }.toSet()
        val studiedWords = keys.filter { it.practiceType in vocabTypes }.mapNotNull { it.itemKey.toLongOrNull() }.toSet()
        val learnedGrammar = grammarReviews.learnedIds()
        val readPassages = readingProgress.scores().keys

        return Pool(
            words = allWords.filter { it.id in studiedWords },
            allWords = allWords,
            kanji = allKanji.filter { it.character in studiedLetters },
            allKanji = allKanji,
            grammar = allGrammar.filter { it.id in learnedGrammar },
            // Reading tests understanding, so unread passages are fair when none are read yet.
            passages = allPassages.filter { it.id in readPassages }.ifEmpty { allPassages }
        )
    }

    // endregion

    // region Vocabulary

    private fun vocabulary(pool: Pool, count: Int, mock: Boolean): List<ExamQuestion> {
        // A mock exam asks what the JLPT asks: reading, writing and meaning of words.
        // A custom test mixes in single kanji and meaning-to-word too.
        val kinds = if (mock) {
            List(7) { QuestionKind.WordReading } + List(5) { QuestionKind.WordWriting } + List(6) { QuestionKind.WordMeaning }
        } else {
            val cycle = listOf(
                QuestionKind.WordReading, QuestionKind.WordMeaning, QuestionKind.KanjiReading,
                QuestionKind.WordWriting, QuestionKind.MeaningToWord, QuestionKind.KanjiMeaning
            )
            List(count) { cycle[it % cycle.size] }
        }.take(count)

        val withKanji = pool.words.filter { !it.kanji.isNullOrBlank() }.shuffled().toMutableList()
        val anyWords = pool.words.shuffled().toMutableList()
        val kanji = pool.kanji.filter { it.readings.isNotEmpty() }.shuffled().toMutableList()
        val usedWords = mutableSetOf<Long>()

        fun nextWord(needKanji: Boolean): ImportDeckWord? {
            val source = if (needKanji) withKanji else anyWords
            while (source.isNotEmpty()) {
                val word = source.removeAt(0)
                if (usedWords.add(word.id)) return word
            }
            return null
        }

        return kinds.mapNotNull { kind ->
            when (kind) {
                QuestionKind.WordReading -> nextWord(true)?.let { wordReading(it, pool.allWords) }
                QuestionKind.WordWriting -> nextWord(true)?.let { wordWriting(it, pool.allWords) }
                QuestionKind.WordMeaning -> nextWord(false)?.let { wordMeaning(it, pool.allWords) }
                QuestionKind.MeaningToWord -> nextWord(false)?.let { meaningToWord(it, pool.allWords) }
                QuestionKind.KanjiReading -> kanji.removeFirstOrNull()?.let { kanjiReading(it, pool.allKanji) }
                QuestionKind.KanjiMeaning -> kanji.removeFirstOrNull()?.let { kanjiMeaning(it, pool.allKanji) }
                else -> null
            }
        }.shuffled()
    }

    private fun wordReading(word: ImportDeckWord, all: List<ImportDeckWord>): ExamQuestion? {
        val right = word.kana
        val wrong = pickAlike(
            candidates = all.map { it.kana },
            right = right,
            alike = { it.length == right.length && it.first() == right.first() },
            close = { kotlin.math.abs(it.length - right.length) <= 1 }
        ) ?: return null
        return choice(ExamSection.Vocabulary, QuestionKind.WordReading, word.kanji!!, right, wrong, ExamSource.Word(word.id))
    }

    private fun wordWriting(word: ImportDeckWord, all: List<ImportDeckWord>): ExamQuestion? {
        val right = word.kanji!!
        val wrong = pickAlike(
            candidates = all.mapNotNull { it.kanji }.filter { it != right },
            right = right,
            alike = { it.length == right.length && it.any { c -> c in right } },
            close = { it.length == right.length }
        ) ?: return null
        return choice(ExamSection.Vocabulary, QuestionKind.WordWriting, word.kana, right, wrong, ExamSource.Word(word.id))
    }

    private fun wordMeaning(word: ImportDeckWord, all: List<ImportDeckWord>): ExamQuestion? {
        val right = shortMeaning(word.meaning) ?: return null
        val wrong = pickAlike(
            candidates = all.filter { it.id != word.id }.mapNotNull { shortMeaning(it.meaning) },
            right = right,
            alike = { false },
            close = { true }
        ) ?: return null
        return choice(
            ExamSection.Vocabulary, QuestionKind.WordMeaning, word.kanji ?: word.kana, right, wrong,
            ExamSource.Word(word.id), choicesAreJapanese = false,
            explanation = word.kanji?.let { "${it}（${word.kana}）" }
        )
    }

    private fun meaningToWord(word: ImportDeckWord, all: List<ImportDeckWord>): ExamQuestion? {
        val meaning = shortMeaning(word.meaning) ?: return null
        val right = word.kanji ?: word.kana
        val wrong = pickAlike(
            candidates = all.filter { it.id != word.id }.map { it.kanji ?: it.kana },
            right = right,
            alike = { it.length == right.length },
            close = { true }
        ) ?: return null
        return choice(
            ExamSection.Vocabulary, QuestionKind.MeaningToWord, meaning, right, wrong,
            ExamSource.Word(word.id), promptIsJapanese = false,
            explanation = word.kanji?.let { "${it}（${word.kana}）" }
        )
    }

    private fun kanjiReading(kanji: KanjiFacts, all: List<KanjiFacts>): ExamQuestion? {
        val right = kanji.readings.random()
        val own = kanji.readings.toSet()
        val wrong = pickAlike(
            candidates = all.filter { it.character != kanji.character }.flatMap { it.readings }.filter { it !in own },
            right = right,
            alike = { it.length == right.length && it.first() == right.first() },
            close = { kotlin.math.abs(it.length - right.length) <= 1 }
        ) ?: return null
        return choice(
            ExamSection.Vocabulary, QuestionKind.KanjiReading, kanji.character, right, wrong,
            ExamSource.Kanji(kanji.character),
            explanation = "Readings: ${kanji.readings.joinToString("、")}"
        )
    }

    private fun kanjiMeaning(kanji: KanjiFacts, all: List<KanjiFacts>): ExamQuestion? {
        val right = kanji.meaning ?: return null
        val wrong = pickAlike(
            candidates = all.filter { it.character != kanji.character }.mapNotNull { it.meaning },
            right = right,
            alike = { false },
            close = { true }
        ) ?: return null
        return choice(
            ExamSection.Vocabulary, QuestionKind.KanjiMeaning, kanji.character, right, wrong,
            ExamSource.Kanji(kanji.character), choicesAreJapanese = false
        )
    }

    // endregion

    // region Grammar and reading

    private fun grammar(points: List<GrammarPoint>, count: Int, mock: Boolean): List<ExamQuestion> {
        val orderShare = if (mock) 4 else count / 3
        val clozes = points.flatMap { p -> p.quiz.filter { !it.isOrdering }.map { p to it } }.shuffled()
        val orders = points.flatMap { p -> p.quiz.filter { it.isOrdering }.map { p to it } }.shuffled()
        val pickedPoints = mutableSetOf<String>()

        // One question per grammar point where possible, so a test covers more of the level.
        fun spread(from: List<Pair<GrammarPoint, GrammarQuizItem>>, n: Int) =
            (from.filter { pickedPoints.add(it.first.id) } + from).distinct().take(n)

        val orderItems = spread(orders, orderShare)
        val clozeItems = spread(clozes, count - orderItems.size)

        return (clozeItems + orderItems).map { (point, quiz) ->
            val explanation = listOfNotNull(
                quiz.en.takeIf { it.isNotBlank() },
                "${stripFuriganaMarkup(point.pattern)}: ${point.meaning}"
            ).joinToString("\n")
            if (quiz.isOrdering) {
                ExamQuestion(
                    id = "", section = ExamSection.Grammar, kind = QuestionKind.GrammarOrder,
                    prompt = "", parts = quiz.parts, prefix = quiz.prefix, suffix = quiz.suffix,
                    explanation = explanation, source = ExamSource.Grammar(point.id)
                )
            } else {
                ExamQuestion(
                    id = "", section = ExamSection.Grammar, kind = QuestionKind.GrammarCloze,
                    prompt = quiz.sentence.orEmpty(), choices = quiz.choices, answer = quiz.answer,
                    explanation = explanation, source = ExamSource.Grammar(point.id)
                )
            }
        }
    }

    private fun reading(passages: List<ReadingPassage>, count: Int, byPassages: Boolean): List<ExamQuestion> {
        val questions = mutableListOf<ExamQuestion>()
        var passagesUsed = 0
        for (passage in passages.shuffled()) {
            if (byPassages && passagesUsed >= count) break
            if (!byPassages && questions.size >= count) break
            passagesUsed++
            passage.questions.forEach { q ->
                if (!byPassages && questions.size >= count) return@forEach
                questions += ExamQuestion(
                    id = "", section = ExamSection.Reading, kind = QuestionKind.ReadingQuestion,
                    prompt = q.question, choices = q.choices, answer = q.answer,
                    passage = passage, explanation = q.explanation
                )
            }
        }
        return questions
    }

    // endregion

    // region Helpers

    /** Three wrong answers: alike ones first, then close ones, then any. Null when there aren't three. */
    private fun pickAlike(
        candidates: List<String>,
        right: String,
        alike: (String) -> Boolean,
        close: (String) -> Boolean
    ): List<String>? {
        val pool = candidates.filter { it.isNotBlank() && it != right }.distinct().shuffled()
        val picked = (pool.filter(alike) + pool.filter(close) + pool).distinct().take(3)
        return picked.takeIf { it.size == 3 }
    }

    private fun choice(
        section: ExamSection,
        kind: QuestionKind,
        prompt: String,
        right: String,
        wrong: List<String>,
        source: ExamSource,
        promptIsJapanese: Boolean = true,
        choicesAreJapanese: Boolean = true,
        explanation: String? = null
    ): ExamQuestion {
        val choices = (wrong + right).shuffled()
        return ExamQuestion(
            id = "", section = section, kind = kind, prompt = prompt, promptIsJapanese = promptIsJapanese,
            choices = choices, choicesAreJapanese = choicesAreJapanese, answer = choices.indexOf(right),
            explanation = explanation, source = source
        )
    }

    /** The first sense of a dictionary meaning, short enough for an answer button. */
    private fun shortMeaning(meaning: String?): String? = meaning
        ?.split(";")?.firstOrNull()
        ?.trim()
        ?.let { if (it.length > 60) it.take(57).trimEnd(',', ' ') + "…" else it }
        ?.takeIf { it.isNotBlank() }

    /** Kun readings come as "た.べる" or "-かた": show them as plain kana. */
    private fun cleanReading(reading: String): String = reading.replace(".", "").replace("-", "").trim()

    // endregion

}
