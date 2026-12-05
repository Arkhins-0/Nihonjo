package com.arkhins.nihonjo.core.exam

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import com.arkhins.nihonjo.core.app_data.ImportDeckWord
import com.arkhins.nihonjo.core.course.GrammarPoint
import com.arkhins.nihonjo.core.course.GrammarQuizItem
import com.arkhins.nihonjo.core.course.ReadingPassage
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.listening.ListeningBuilder
import kotlin.random.Random

/**
 * Builds a test from data the app already has: the JLPT word and kanji lists, the course's
 * grammar quizzes (fill-in and ordering) and its reading passages. Wrong choices come from
 * the same level and look alike (same length, a shared kana or kanji) so they aren't giveaways.
 */
class ExamBuilder(
    private val pools: ExamPools,
    private val listening: ListeningBuilder
) {

    suspend fun build(config: ExamConfig): Exam = withContext(Dispatchers.IO) {
        val level = config.level
        val pool = pools.load(level, config.pool)

        val perSection: Map<ExamSection, Int> = if (config.examDay) {
            mapOf(
                ExamSection.Vocabulary to ExamDayShape.vocabulary(level),
                ExamSection.Grammar to ExamDayShape.grammar(level),
                ExamSection.Reading to ExamDayShape.readingPassages(level),
                ExamSection.Listening to ExamDayShape.listening(level)
            ).filterKeys { it in config.sections }
        } else if (config.mock) {
            mapOf(
                ExamSection.Vocabulary to MockShape.vocabulary,
                ExamSection.Grammar to MockShape.grammar,
                ExamSection.Reading to MockShape.readingPassages,
                ExamSection.Listening to MockShape.listening(level)
            ).filterKeys { it in config.sections }
        } else {
            val sections = config.sections.ifEmpty { ExamSection.written }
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
                ExamSection.Listening -> listening.examPart(
                    level, pool, count, config.mock, read = questions.mapNotNull { it.passage?.id }.toSet(),
                    full = config.examDay
                )
            }
        }

        Exam(
            config = config,
            questions = questions.mapIndexed { i, q -> q.copy(id = "q$i") }
        )
    }

    // region Vocabulary

    private fun vocabulary(pool: StudyPool, count: Int, mock: Boolean): List<ExamQuestion> {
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
        val facts = ChoiceFacts(pool.allWords, pool.allKanji)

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
                QuestionKind.WordReading -> nextWord(true)?.let { wordReading(it, pool.allWords, facts) }
                QuestionKind.WordWriting -> nextWord(true)?.let { wordWriting(it, pool.allWords, facts) }
                QuestionKind.WordMeaning -> nextWord(false)?.let { wordMeaning(it, pool.allWords, facts) }
                QuestionKind.MeaningToWord -> nextWord(false)?.let { meaningToWord(it, pool.allWords, facts) }
                QuestionKind.KanjiReading -> kanji.removeFirstOrNull()?.let { kanjiReading(it, pool.allKanji, facts) }
                QuestionKind.KanjiMeaning -> kanji.removeFirstOrNull()?.let { kanjiMeaning(it, pool.allKanji, facts) }
                else -> null
            }
        }.shuffled()
    }

    private fun wordReading(word: ImportDeckWord, all: List<ImportDeckWord>, facts: ChoiceFacts): ExamQuestion? {
        val right = word.kana
        val wrong = pickAlike(
            candidates = all.map { it.kana },
            right = right,
            alike = { it.length == right.length && it.first() == right.first() },
            close = { kotlin.math.abs(it.length - right.length) <= 1 }
        ) ?: return null
        return choice(
            ExamSection.Vocabulary, QuestionKind.WordReading, word.kanji!!, right, wrong, ExamSource.Word(word.id),
            reading = word.kana,
            rightReason = "${word.kanji} is read ${word.kana}${facts.meaningOf(word)}.",
            wrongReason = { facts.reading(it) }
        )
    }

    private fun wordWriting(word: ImportDeckWord, all: List<ImportDeckWord>, facts: ChoiceFacts): ExamQuestion? {
        val right = word.kanji!!
        val wrong = writingChoices(word, all) ?: return null
        return choice(
            ExamSection.Vocabulary, QuestionKind.WordWriting, word.kana, right, wrong, ExamSource.Word(word.id),
            reading = word.kana,
            rightReason = "${word.kana} is written $right${facts.meaningOf(word)}.",
            wrongReason = { facts.spelling(it, right) }
        )
    }

    private fun wordMeaning(word: ImportDeckWord, all: List<ImportDeckWord>, facts: ChoiceFacts): ExamQuestion? {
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
            explanation = word.kanji?.let { "${it}（${word.kana}）" },
            reading = word.kana,
            rightReason = "${facts.name(word)} means '$right'.",
            wrongReason = { facts.meaning(it) }
        )
    }

    private fun meaningToWord(word: ImportDeckWord, all: List<ImportDeckWord>, facts: ChoiceFacts): ExamQuestion? {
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
            explanation = word.kanji?.let { "${it}（${word.kana}）" },
            reading = word.kana,
            rightReason = "${facts.name(word)} means '$meaning'.",
            wrongReason = { facts.word(it) }
        )
    }

    private fun kanjiReading(kanji: KanjiFacts, all: List<KanjiFacts>, facts: ChoiceFacts): ExamQuestion? {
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
            explanation = "Readings: ${kanji.readings.joinToString("、")}",
            rightReason = "$right is a reading of ${kanji.character}${facts.meaningOf(kanji)}.",
            wrongReason = { facts.kanjiReading(it) }
        )
    }

    private fun kanjiMeaning(kanji: KanjiFacts, all: List<KanjiFacts>, facts: ChoiceFacts): ExamQuestion? {
        val right = kanji.meaning ?: return null
        val wrong = pickAlike(
            candidates = all.filter { it.character != kanji.character }.mapNotNull { it.meaning },
            right = right,
            alike = { false },
            close = { true }
        ) ?: return null
        return choice(
            ExamSection.Vocabulary, QuestionKind.KanjiMeaning, kanji.character, right, wrong,
            ExamSource.Kanji(kanji.character), choicesAreJapanese = false,
            rightReason = "${kanji.character} means '$right'.",
            wrongReason = { facts.kanjiMeaning(it) }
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
                quiz.why?.takeIf { it.isNotBlank() && quiz.reasons.isEmpty() },
                "${stripFuriganaMarkup(point.pattern)}: ${point.meaning}"
            ).joinToString("\n")
            if (quiz.isOrdering && mock && quiz.parts.size == 4 && quiz.parts.distinct().size == 4) {
                // The real 文の組み立て: four parts to order in the head, and only the ★ one to pick.
                val star = if (Random.nextBoolean()) 1 else 2
                val choices = quiz.parts.shuffled()
                val blanks = List(4) { if (it == star) "＿★＿" else "＿＿＿" }.joinToString(" ")
                val sentence = quiz.prefix.orEmpty() + quiz.parts.joinToString("") + quiz.suffix.orEmpty()
                ExamQuestion(
                    id = "", section = ExamSection.Grammar, kind = QuestionKind.GrammarStar,
                    prompt = listOfNotNull(quiz.prefix?.takeIf { it.isNotBlank() }, blanks, quiz.suffix?.takeIf { it.isNotBlank() })
                        .joinToString(" "),
                    choices = choices, answer = choices.indexOf(quiz.parts[star]),
                    parts = quiz.parts, prefix = quiz.prefix, suffix = quiz.suffix,
                    explanation = sentence + "\n" + explanation, source = ExamSource.Grammar(point.id)
                )
            } else if (quiz.isOrdering) {
                ExamQuestion(
                    id = "", section = ExamSection.Grammar, kind = QuestionKind.GrammarOrder,
                    prompt = "", parts = quiz.parts, prefix = quiz.prefix, suffix = quiz.suffix,
                    explanation = explanation, source = ExamSource.Grammar(point.id)
                )
            } else {
                ExamQuestion(
                    id = "", section = ExamSection.Grammar, kind = QuestionKind.GrammarCloze,
                    prompt = quiz.sentence.orEmpty(), choices = quiz.choices, answer = quiz.answer,
                    explanation = explanation, source = ExamSource.Grammar(point.id),
                    reasons = quiz.reasons
                )
            }
        }
    }

    private fun reading(passages: List<ReadingPassage>, count: Int, byPassages: Boolean): List<ExamQuestion> {
        val questions = mutableListOf<ExamQuestion>()
        var passagesUsed = 0
        val shuffled = passages.shuffled()
        // A mock exam's Reading ends with one notice to search, as every level's real paper does.
        val ordered = if (byPassages) {
            val notice = shuffled.firstOrNull { it.kind == "notice" }
            val texts = shuffled.filter { it.kind != "notice" }
            texts.take(count - if (notice != null) 1 else 0) + listOfNotNull(notice)
        } else shuffled
        for (passage in ordered) {
            if (byPassages && passagesUsed >= count) break
            if (!byPassages && questions.size >= count) break
            passagesUsed++
            passage.questions.forEach { q ->
                if (!byPassages && questions.size >= count) return@forEach
                questions += ExamQuestion(
                    id = "", section = ExamSection.Reading, kind = QuestionKind.ReadingQuestion,
                    prompt = q.question, choices = q.choices, answer = q.answer,
                    passage = passage, explanation = q.explanation,
                    reasons = q.reasons
                )
            }
        }
        return questions
    }

    // endregion

    // region Helpers

    private fun choice(
        section: ExamSection,
        kind: QuestionKind,
        prompt: String,
        right: String,
        wrong: List<String>,
        source: ExamSource,
        promptIsJapanese: Boolean = true,
        choicesAreJapanese: Boolean = true,
        explanation: String? = null,
        reading: String? = null,
        rightReason: String? = null,
        wrongReason: (String) -> String? = { null }
    ): ExamQuestion {
        val choices = (wrong + right).shuffled()
        // Why each choice is right or not: what a wrong one really is (another word's reading...).
        val reasons = choices.map { if (it == right) rightReason.orEmpty() else wrongReason(it).orEmpty() }
        return ExamQuestion(
            id = "", section = section, kind = kind, prompt = prompt, promptIsJapanese = promptIsJapanese,
            choices = choices, choicesAreJapanese = choicesAreJapanese, answer = choices.indexOf(right),
            explanation = explanation, source = source, reading = reading,
            reasons = if (reasons.any { it.isNotEmpty() }) reasons else emptyList()
        )
    }

    // endregion

}
