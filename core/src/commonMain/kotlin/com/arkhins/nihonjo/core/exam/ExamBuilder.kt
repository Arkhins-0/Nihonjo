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
                ExamSection.Vocabulary -> vocabulary(pool, count, config)
                ExamSection.Grammar -> grammar(pool, count, config)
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

    private fun vocabulary(pool: StudyPool, count: Int, config: ExamConfig): List<ExamQuestion> {
        val mock = config.mock
        // A mock exam asks what the JLPT asks, part by part in the paper's order: reading, writing,
        // words in context, paraphrase and usage. A custom test mixes in single kanji and meanings too.
        val kinds = if (mock) {
            scaled(ExamDayShape.vocabularyParts(config.level), count)
        } else {
            val cycle = listOfNotNull(
                QuestionKind.WordReading, QuestionKind.WordMeaning, QuestionKind.WordContext,
                QuestionKind.KanjiReading, QuestionKind.WordWriting, QuestionKind.Paraphrase,
                QuestionKind.MeaningToWord, QuestionKind.KanjiMeaning,
                QuestionKind.WordUsage.takeIf { pool.vocab.usage.isNotEmpty() }
            )
            List(count) { cycle[it % cycle.size] }
        }.take(count)

        val contexts = pool.vocab.context.shuffled().toMutableList()
        val paraphrases = pool.vocab.paraphrase.shuffled().toMutableList()
        val usages = pool.vocab.usage.shuffled().toMutableList()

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

        val questions = kinds.mapNotNull { kind ->
            when (kind) {
                // Written items; when a level has run out of them, a word-meaning question stands in.
                QuestionKind.WordContext -> contexts.removeFirstOrNull()?.let { written(it, QuestionKind.WordContext) }
                    ?: nextWord(false)?.let { wordMeaning(it, pool.allWords, facts) }
                QuestionKind.Paraphrase -> paraphrases.removeFirstOrNull()?.let { written(it, QuestionKind.Paraphrase) }
                    ?: nextWord(false)?.let { wordMeaning(it, pool.allWords, facts) }
                QuestionKind.WordUsage -> usages.removeFirstOrNull()?.let { usage(it) }
                    ?: nextWord(false)?.let { wordMeaning(it, pool.allWords, facts) }
                QuestionKind.WordReading -> nextWord(true)?.let { wordReading(it, pool.allWords, facts) }
                QuestionKind.WordWriting -> nextWord(true)?.let { wordWriting(it, pool.allWords, facts) }
                QuestionKind.WordMeaning -> nextWord(false)?.let { wordMeaning(it, pool.allWords, facts) }
                QuestionKind.MeaningToWord -> nextWord(false)?.let { meaningToWord(it, pool.allWords, facts) }
                QuestionKind.KanjiReading -> kanji.removeFirstOrNull()?.let { kanjiReading(it, pool.allKanji, facts) }
                QuestionKind.KanjiMeaning -> kanji.removeFirstOrNull()?.let { kanjiMeaning(it, pool.allKanji, facts) }
                else -> null
            }
        }
        // The paper keeps each part together; a custom test mixes them.
        return if (mock) questions else questions.shuffled()
    }

    /** [parts] with their counts scaled to [total], each part keeping at least one where there's room. */
    private fun scaled(parts: List<Pair<QuestionKind, Int>>, total: Int): List<QuestionKind> {
        val full = parts.sumOf { it.second }
        if (full == 0 || total <= 0) return emptyList()
        val exact = parts.map { (kind, n) -> kind to n.toDouble() * total / full }
        val counts = exact.map { (_, x) -> maxOf(if (total >= parts.size) 1 else 0, x.toInt()) }.toMutableList()
        // Hand out what's left to the largest remainders, or take back from the largest parts.
        val order = exact.indices.sortedByDescending { exact[it].second - exact[it].second.toInt() }
        var i = 0
        while (counts.sum() < total) { counts[order[i % order.size]]++; i++ }
        while (counts.sum() > total) { counts[counts.indices.maxBy { counts[it] }]-- }
        return parts.flatMapIndexed { index, (kind, _) -> List(counts[index]) { kind } }
    }

    /** A written 文脈規定 or 言い換え question from the course files. */
    private fun written(item: VocabItem, kind: QuestionKind): ExamQuestion? {
        if (item.choices.size < 2 || item.answer !in item.choices.indices) return null
        return ExamQuestion(
            id = "", section = ExamSection.Vocabulary, kind = kind,
            prompt = item.sentence, choices = item.choices, answer = item.answer,
            explanation = item.en.takeIf { it.isNotBlank() },
            reasons = item.reasons.takeIf { it.size == item.choices.size }.orEmpty()
        )
    }

    /** A 用法 question: the word, and four sentences that use it. */
    private fun usage(item: UsageItem): ExamQuestion? {
        if (item.choices.size < 2 || item.answer !in item.choices.indices) return null
        return ExamQuestion(
            id = "", section = ExamSection.Vocabulary, kind = QuestionKind.WordUsage,
            prompt = item.word, choices = item.choices, answer = item.answer,
            explanation = item.en.takeIf { it.isNotBlank() },
            reasons = item.reasons.takeIf { it.size == item.choices.size }.orEmpty()
        )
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

    private fun grammar(pool: StudyPool, count: Int, config: ExamConfig): List<ExamQuestion> {
        val points = pool.grammar
        val mock = config.mock
        // 文章の文法: the blanks of one text, last on the paper. A custom test has one when it's long enough.
        val text = pool.textGrammar.filter { it.questions.isNotEmpty() }.shuffled()
            .firstOrNull { it.questions.size <= if (mock) count / 2 else count / 3 }
        val textQuestions = text?.questions.orEmpty().map { q ->
            ExamQuestion(
                id = "", section = ExamSection.Grammar, kind = QuestionKind.TextGrammar,
                prompt = q.question, choices = q.choices, answer = q.answer,
                passage = text, explanation = q.explanation, reasons = q.reasons
            )
        }
        val left = count - textQuestions.size
        val orderShare = when {
            config.examDay -> minOf(ExamDayShape.starQuestions(config.level), left / 2)
            mock -> minOf(3, left / 2)
            else -> left / 3
        }
        val clozes = points.flatMap { p -> p.quiz.filter { !it.isOrdering }.map { p to it } }.shuffled()
        val orders = points.flatMap { p -> p.quiz.filter { it.isOrdering }.map { p to it } }.shuffled()
        val pickedPoints = mutableSetOf<String>()

        // One question per grammar point where possible, so a test covers more of the level.
        fun spread(from: List<Pair<GrammarPoint, GrammarQuizItem>>, n: Int) =
            (from.filter { pickedPoints.add(it.first.id) } + from).distinct().take(n)

        val orderItems = spread(orders, orderShare)
        val clozeItems = spread(clozes, left - orderItems.size)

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
        } + textQuestions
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
