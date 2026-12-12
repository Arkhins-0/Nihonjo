package com.arkhins.nihonjo.core.listening

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import com.arkhins.nihonjo.core.app_data.ImportDeckWord
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.course.GrammarExample
import com.arkhins.nihonjo.core.course.GrammarPoint
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.ReadingPassage
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.exam.ExamPools
import com.arkhins.nihonjo.core.exam.ExamQuestion
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.core.exam.ExamSource
import com.arkhins.nihonjo.core.exam.ListeningAudio
import com.arkhins.nihonjo.core.exam.QuestionKind
import com.arkhins.nihonjo.core.exam.StudyPool
import com.arkhins.nihonjo.core.exam.pickAlike
import com.arkhins.nihonjo.core.exam.shortMeaning
import com.arkhins.nihonjo.core.japanese.JapaneseNumbers
import com.arkhins.nihonjo.core.japanese.JapaneseNumbers.Counter
import com.arkhins.nihonjo.core.speech.speakTextOfMarkup
import kotlin.math.abs
import kotlin.random.Random

/**
 * Builds listening questions: something is heard, never read, and the answer is picked or typed.
 * Word, sentence and passage drills come from the JLPT lists and the course; the sound drills
 * come from a bundled list and from a number reader. The same questions serve the Exam's
 * Listening part.
 */
class ListeningBuilder(
    private val pools: ExamPools,
    private val content: CourseContentRepository,
    private val random: Random = Random.Default,
    /** Whether the device has a Japanese voice, which can say anything. */
    private val voice: () -> Boolean = { true }
) {

    suspend fun build(config: ListeningConfig): List<ExamQuestion> = withContext(Dispatchers.IO) {
        val level = config.level
        val count = config.questionCount
        // One chosen item (the day's dialogue): any of the level's, worked examples included.
        val single = config.itemId?.let { id ->
            if (!voice()) emptyList() else content.listeningItems(level).filter { it.id == id }.flatMap { it.toQuestions() }
        }
        val questions = single ?: when (config.drill) {
            ListeningDrill.WhichWord -> pool(config).let { pool -> words(pool, count) { whichWord(it, pool.allWords) } }
            ListeningDrill.WordMeaning -> pool(config).let { pool -> words(pool, count) { wordMeaning(it, pool.allWords) } }
            ListeningDrill.Dictation -> pool(config).let { pool -> words(pool, count, ::dictation) }
            ListeningDrill.SentenceMeaning -> pool(config).let { sentences(it, count) }
            ListeningDrill.Passage -> passages(pool(config).passages, count)
            ListeningDrill.Numbers -> List(count) { number(level, NumberKind.entries[it % NumberKind.entries.size]) }.shuffled(random)
            ListeningDrill.LongShort -> longShort(content.listeningSounds().pairs, level, count)
            ListeningDrill.CasualSpeech -> casual(content.listeningSounds().casual, level, count)
            ListeningDrill.JlptMix -> playable(level).let { items ->
                if (config.skill == null) mix(items, level, count)
                else items.filter { it.skill == config.skill }.shuffled(random).take(count).flatMap { it.toQuestions() }
            }

            ListeningDrill.Pictures -> playable(level).filter { it.hasPictures }
                .shuffled(random).take(count)
                // In the paper's order: tasks, then scenes.
                .sortedBy { ListeningType.of(it.type)?.ordinal ?: 0 }
                .flatMap { it.toQuestions() }

            ListeningDrill.Task, ListeningDrill.Point, ListeningDrill.Gist, ListeningDrill.Utterance, ListeningDrill.Reply,
            ListeningDrill.Integrated -> playable(level)
                .filter { it.type == config.drill.type?.key }
                .shuffled(random).take(count)
                .flatMap { it.toQuestions() }
        }
        questions.mapIndexed { index, question -> question.copy(id = "l$index") }
    }

    /** The JLPT-style items that can be heard here: all of them where the device has a voice, none otherwise. */
    private suspend fun playable(level: JlptLevel): List<ListeningItem> =
        if (voice()) content.listeningItems(level).askable() else emptyList()

    private suspend fun pool(config: ListeningConfig): StudyPool =
        pools.load(config.level, config.pool, withKanji = false)

    /** One worked example for each 聴解 question type the level has items for. */
    suspend fun examples(level: JlptLevel): Map<ListeningType, List<ExamQuestion>> = withContext(Dispatchers.IO) {
        content.listeningItems(level).examples()
    }

    /**
     * The Exam's Listening part. Where the level has JLPT-style items it is made of them, in the
     * real paper's order, with the picture tasks and scenes of N5 to N3 picked first where the
     * paper has pictures ([ListeningType.prefersPictures]). Without items it falls back to
     * [coursePart]. A device without a voice gets no Listening part.
     */
    suspend fun examPart(
        level: JlptLevel,
        pool: StudyPool,
        count: Int,
        mock: Boolean,
        read: Set<String> = emptySet(),
        full: Boolean = false
    ): List<ExamQuestion> {
        if (!voice()) return emptyList()
        val items = playable(level)
        if (items.isEmpty()) return coursePart(pool, count, mock, read)
        // Exam day: the real paper's question types in its numbers.
        if (full) {
            val shape = ListeningType.fullShape(level)
            return mix(items, level, shape.sumOf { it.second }, shape, pictures = true)
        }
        if (!mock) return mix(items, level, count).take(count)
        return mix(items, level, ListeningType.mockShape(level).sumOf { it.second }, pictures = true)
    }

    /**
     * About [count] questions in the proportions and order of the level's real paper: tasks,
     * key points, gist, quick replies, integrated talks. With [pictures], a type the paper asks
     * with pictures takes its picture items first, and text ones only when those run out.
     */
    private fun mix(
        items: List<ListeningItem>,
        level: JlptLevel,
        count: Int,
        shape: List<Pair<ListeningType, Int>> = ListeningType.mockShape(level),
        pictures: Boolean = false
    ): List<ExamQuestion> {
        val total = shape.sumOf { it.second }
        val byType = items.groupBy { it.type }
        return shape.flatMap { (type, share) ->
            val wanted = ((share * count + total / 2) / total).coerceAtLeast(1)
            val shuffled = byType[type.key].orEmpty().shuffled(random)
            val ordered = if (pictures && ListeningType.prefersPictures(type, level)) {
                shuffled.sortedByDescending { it.hasPictures }
            } else shuffled
            ordered.take(wanted)
        }.flatMap { it.toQuestions() }
    }

    /**
     * A Listening part from the course alone: words, then sentences, then one passage with its
     * questions. A mock exam asks only for the word itself, as its other parts already ask for
     * meanings. A passage the test already shows in its Reading part ([read]) is never the one
     * read aloud.
     */
    private fun coursePart(pool: StudyPool, count: Int, mock: Boolean, read: Set<String>): List<ExamQuestion> {
        val passage = pool.passages.filter { it.kind in SpokenKinds && it.id !in read }.shuffled(random).firstOrNull()
            ?.let(::passageQuestions).orEmpty().take(count / 4)
        val rest = count - passage.size
        var asked = 0
        val heardWords = words(pool, (rest + 1) / 2) { word ->
            if (mock || asked++ % 2 == 0) whichWord(word, pool.allWords) else wordMeaning(word, pool.allWords)
        }
        return heardWords + sentences(pool, rest - heardWords.size) + passage
    }

    // region Words

    private fun words(pool: StudyPool, count: Int, make: (ImportDeckWord) -> ExamQuestion?): List<ExamQuestion> =
        pool.words.shuffled(random).asSequence().mapNotNull(make).take(count).toList()

    private fun ImportDeckWord.written(): String = kanji?.takeIf { it.isNotBlank() } ?: kana

    private fun ImportDeckWord.script(): String = kanji?.takeIf { it.isNotBlank() }?.let { "$it（$kana）" } ?: kana

    private fun wordAudio(word: ImportDeckWord) = ListeningAudio(
        lines = listOf(word.kana),
        script = word.script(),
        translation = shortMeaning(word.meaning)
    )

    /** Hear a word, pick how it is written from four whose readings are alike. */
    fun whichWord(word: ImportDeckWord, all: List<ImportDeckWord>): ExamQuestion? {
        val right = word.written()
        val kana = word.kana.takeIf { it.isNotBlank() } ?: return null
        // A word read the same way would be a second right answer, so it is never offered.
        val byWritten = all.filter { it.kana.isNotBlank() && it.kana != kana }.associateBy { it.written() }
        val wrong = pickAlike(
            candidates = byWritten.keys.toList(),
            right = right,
            alike = { byWritten.getValue(it).kana.let { other -> other.length == kana.length && other.first() == kana.first() } },
            close = { byWritten.getValue(it).kana.let { other -> abs(other.length - kana.length) <= 1 } }
        ) ?: return null
        val choices = (wrong + right).shuffled(random)
        return ExamQuestion(
            id = "", section = ExamSection.Listening, kind = QuestionKind.ListenWord, prompt = "",
            choices = choices, answer = choices.indexOf(right),
            audio = wordAudio(word),
            explanation = wrong.joinToString("　") { byWritten.getValue(it).script() },
            source = ExamSource.Word(word.id)
        )
    }

    /** Hear a word, pick its meaning. */
    fun wordMeaning(word: ImportDeckWord, all: List<ImportDeckWord>): ExamQuestion? {
        val right = shortMeaning(word.meaning) ?: return null
        val wrong = pickAlike(
            // Not the meaning of a word that sounds the same: はし is both "bridge" and "chopsticks".
            candidates = all.filter { it.kana != word.kana }.mapNotNull { shortMeaning(it.meaning) },
            right = right,
            alike = { false },
            close = { true }
        ) ?: return null
        val choices = (wrong + right).shuffled(random)
        return ExamQuestion(
            id = "", section = ExamSection.Listening, kind = QuestionKind.ListenMeaning, prompt = "",
            choices = choices, choicesAreJapanese = false, answer = choices.indexOf(right),
            audio = wordAudio(word),
            source = ExamSource.Word(word.id)
        )
    }

    /** Hear a word, type its reading. Long words are left out: one hearing should be enough to hold it. */
    private fun dictation(word: ImportDeckWord): ExamQuestion? {
        if (word.kana.length !in 2..7) return null
        // Only what the kana pad can type.
        if (!word.kana.all { it in 'ぁ'..'ん' || it in 'ァ'..'ン' || it == 'ー' }) return null
        return ExamQuestion(
            id = "", section = ExamSection.Listening, kind = QuestionKind.ListenDictation, prompt = "",
            typed = word.kana,
            audio = wordAudio(word),
            source = ExamSource.Word(word.id)
        )
    }

    // endregion

    // region Sentences and passages

    private fun sentences(pool: StudyPool, count: Int): List<ExamQuestion> {
        val translations = pool.allGrammar.flatMap { point -> point.examples.map { it.en } }
        val examples = pool.grammar.flatMap { point -> point.examples.map { point to it } }.shuffled(random)
        // One sentence per grammar point first, so a session covers more of the level.
        val seen = mutableSetOf<String>()
        val spread = examples.filter { seen.add(it.first.id) } + examples
        return spread.distinct().asSequence()
            .mapNotNull { (point, example) -> sentenceMeaning(point, example, translations) }
            .take(count).toList()
    }

    /** Hear a course sentence, pick its translation from four of about the same length. */
    fun sentenceMeaning(point: GrammarPoint, example: GrammarExample, translations: List<String>): ExamQuestion? {
        val right = example.en.trim().takeIf { it.isNotBlank() } ?: return null
        val wrong = pickAlike(
            candidates = translations.map { it.trim() },
            right = right,
            alike = { abs(it.length - right.length) <= 6 },
            close = { abs(it.length - right.length) <= 15 }
        ) ?: return null
        val choices = (wrong + right).shuffled(random)
        return ExamQuestion(
            id = "", section = ExamSection.Listening, kind = QuestionKind.ListenSentence, prompt = "",
            choices = choices, choicesAreJapanese = false, answer = choices.indexOf(right),
            audio = ListeningAudio(
                lines = listOf(speakTextOfMarkup(example.ja).kana),
                script = example.ja,
                translation = right
            ),
            explanation = "${stripFuriganaMarkup(point.pattern)}: ${point.meaning}",
            source = ExamSource.Grammar(point.id)
        )
    }

    private fun passages(passages: List<ReadingPassage>, count: Int): List<ExamQuestion> {
        val questions = mutableListOf<ExamQuestion>()
        for (passage in passages.filter { it.kind in SpokenKinds }.shuffled(random)) {
            if (questions.size >= count) break
            questions += passageQuestions(passage).take(count - questions.size)
        }
        return questions
    }

    /** A passage read aloud with its text hidden; its questions and choices are shown as written. */
    fun passageQuestions(passage: ReadingPassage): List<ExamQuestion> {
        val audio = ListeningAudio(
            lines = passage.text.split("\n").filter { it.isNotBlank() }.map { speakTextOfMarkup(it).kana },
            script = passage.text,
            translation = passage.translation
        )
        return passage.questions.map { question ->
            ExamQuestion(
                id = "", section = ExamSection.Listening, kind = QuestionKind.ListenPassage,
                prompt = question.question, choices = question.choices, answer = question.answer,
                audio = audio, explanation = question.explanation
            )
        }
    }

    // endregion

    // region Sound drills

    private fun longShort(sets: List<SoundSet>, level: JlptLevel, count: Int): List<ExamQuestion> {
        // A set can be asked once for each of its words before any repeats.
        val targets = sets.filter { it.level >= level.number }
            .flatMap { set -> set.words.indices.map { set to it } }
            .shuffled(random)
        return targets.take(count).map { (set, index) -> longShort(set, index) }
    }

    private fun longShort(set: SoundSet, target: Int): ExamQuestion {
        val word = set.words[target]
        val sentence = set.frame.replace(SoundBlank, word.text)
        val choices = set.words.map { speakTextOfMarkup(it.text).reading }
        return ExamQuestion(
            id = "", section = ExamSection.Listening, kind = QuestionKind.ListenLongShort, prompt = "",
            choices = choices, answer = target,
            audio = ListeningAudio(
                lines = listOf(speakTextOfMarkup(sentence).kana),
                script = sentence,
                translation = set.en.replace(SoundBlank, word.en)
            ),
            explanation = set.words.joinToString("\n") { "${speakTextOfMarkup(it.text).reading}: ${it.en}" }
        )
    }

    private fun casual(items: List<CasualItem>, level: JlptLevel, count: Int): List<ExamQuestion> =
        items.filter { it.level >= level.number }.shuffled(random).take(count).map { item ->
            val choices = (item.wrong + item.full).shuffled(random)
            ExamQuestion(
                id = "", section = ExamSection.Listening, kind = QuestionKind.ListenCasual, prompt = "",
                choices = choices, answer = choices.indexOf(item.full),
                audio = ListeningAudio(
                    lines = listOf(speakTextOfMarkup(item.sentence).kana),
                    script = item.sentence,
                    translation = item.en
                ),
                explanation = item.rule
            )
        }

    // endregion

    // region Numbers and times

    private enum class NumberKind { Price, Time, Date, Count }

    private class Spoken(val written: String, val kana: String, val en: String)

    private fun number(level: JlptLevel, kind: NumberKind): ExamQuestion {
        val beginner = level == JlptLevel.N5
        val (right, others) = when (kind) {
            NumberKind.Price -> price(beginner)
            NumberKind.Time -> time(beginner)
            NumberKind.Date -> date()
            NumberKind.Count -> count(beginner)
        }
        // The answers that sound most like the right one come first: three of the first five are offered.
        val wrong = others.filter { it.kana != right.kana }.distinctBy { it.written }.take(5).shuffled(random).take(3)
        val choices = (wrong + right).shuffled(random)
        return ExamQuestion(
            id = "", section = ExamSection.Listening, kind = QuestionKind.ListenNumber, prompt = "",
            choices = choices.map { it.written }, answer = choices.indexOf(right),
            audio = ListeningAudio(lines = listOf(right.kana), script = "${right.written}（${right.kana}）", translation = right.en),
            explanation = wrong.joinToString("\n") { "${it.written}（${it.kana}）" }
        )
    }

    private fun price(beginner: Boolean): Pair<Spoken, List<Spoken>> {
        fun spoken(amount: Int) = Spoken("${grouped(amount)}円", JapaneseNumbers.yen(amount), "${grouped(amount)} yen")
        val amount = if (beginner) random.nextInt(1, 1000) * 10 else random.nextInt(1, 1000) * 100
        val step = if (beginner) 10 else 100
        // Close amounts: one digit changed, two digits swapped, or ten times more or less.
        val digits = (amount / step).toString()
        val near = mutableSetOf<Int>()
        digits.indices.forEach { i ->
            ConfusableDigits[digits[i]]?.forEach { other ->
                near += digits.replaceRange(i, i + 1, other.toString()).toInt() * step
            }
            if (i + 1 < digits.length && digits[i] != digits[i + 1] && digits[i + 1] != '0') {
                near += (digits.substring(0, i) + digits[i + 1] + digits[i] + digits.substring(i + 2)).toInt() * step
            }
        }
        near += amount * 10
        if (amount % (step * 10) == 0) near += amount / 10
        while (near.size < 4) near += random.nextInt(1, 1000) * step
        return spoken(amount) to near.filter { it != amount && it > 0 }.map(::spoken)
    }

    private fun time(beginner: Boolean): Pair<Spoken, List<Spoken>> {
        fun spoken(hour: Int, minute: Int) = Spoken(
            written = when (minute) {
                0 -> "${hour}時"
                30 -> "${hour}時半"
                else -> "${hour}時${minute}分"
            },
            kana = JapaneseNumbers.time(hour, minute),
            en = "$hour:${minute.toString().padStart(2, '0')}"
        )
        val hour = random.nextInt(1, 13)
        val minute = when {
            beginner -> listOf(0, 30, 5, 10, 15, 20, 40, 45, 50).random(random)
            else -> listOf(0, 30).random(random).takeIf { random.nextInt(4) == 0 } ?: random.nextInt(1, 60)
        }
        val near = mutableListOf<Spoken>()
        // Hours that sound alike (いちじ / しちじ, よじ / くじ), and the hours either side.
        (ConfusableHours[hour].orEmpty() + listOf(hour % 12 + 1, (hour + 10) % 12 + 1)).forEach { near += spoken(it, minute) }
        // The same hour with minutes that sound alike (じゅうごふん / ごじゅっぷん), or with and without 半.
        listOf(if (minute == 30) 0 else 30, (minute % 10) * 10 + minute / 10, (minute + 10) % 60).forEach {
            if (it in 0..59) near += spoken(hour, it)
        }
        return spoken(hour, minute) to near
    }

    private fun date(): Pair<Spoken, List<Spoken>> {
        fun spoken(month: Int, day: Int) =
            Spoken("${month}月${day}日", JapaneseNumbers.date(month, day), "$day ${MonthNames[month - 1]}")
        val month = random.nextInt(1, 13)
        val day = random.nextInt(1, 29)
        val near = mutableListOf<Spoken>()
        // Days that sound alike: よっか / ようか, ふつか / はつか, むいか / いつか, なのか / ここのか.
        (ConfusableDays[day].orEmpty() + listOf(day % 28 + 1, (day + 9) % 28 + 1)).forEach { near += spoken(month, it) }
        (ConfusableMonths[month].orEmpty() + listOf(month % 12 + 1)).forEach { near += spoken(it, day) }
        return spoken(month, day) to near
    }

    private fun count(beginner: Boolean): Pair<Spoken, List<Spoken>> {
        val counters = if (beginner) BeginnerCounters else Counter.entries.filter { it != Counter.Minutes }
        val counter = counters.random(random)
        val highest = if (beginner || counter == Counter.Things) 10 else 20
        fun spoken(number: Int) = Spoken(
            written = JapaneseNumbers.written(number, counter),
            kana = JapaneseNumbers.count(number, counter),
            en = "$number (${counter.counts})"
        )
        val number = random.nextInt(1, highest + 1)
        // Numbers that sound alike with a counter (いっぽん / はっぽん / ろっぽん, よっつ / やっつ), then neighbours.
        val near = (ConfusableCounts[number].orEmpty() + listOf(number + 1, number - 1, number + 2, number - 2, number + 3, number - 3))
            .filter { it in 1..highest }
        return spoken(number) to near.map(::spoken)
    }

    /** 3600 as 3,600. */
    private fun grouped(number: Int): String =
        number.toString().reversed().chunked(3).joinToString(",").reversed()

    // endregion

    private companion object {
        /** Passages that make sense read aloud: a notice or a timetable doesn't. */
        val SpokenKinds = setOf("short", "medium")

        val BeginnerCounters = listOf(
            Counter.Things, Counter.People, Counter.Long, Counter.Flat, Counter.Small, Counter.Books, Counter.Machines
        )

        // Digits whose readings are mixed up by ear: いち / しち / はち, し / しち, ろく / きゅう.
        val ConfusableDigits = mapOf(
            '1' to "78", '2' to "5", '3' to "1", '4' to "7", '5' to "2", '6' to "8", '7' to "14", '8' to "16", '9' to "6"
        )
        val ConfusableHours = mapOf(1 to listOf(7, 8), 7 to listOf(1, 8), 8 to listOf(1, 7), 4 to listOf(9), 9 to listOf(4, 6), 2 to listOf(5), 5 to listOf(2), 6 to listOf(9))
        val ConfusableDays = mapOf(
            4 to listOf(8), 8 to listOf(4), 2 to listOf(20), 20 to listOf(2), 5 to listOf(6), 6 to listOf(5),
            7 to listOf(9), 9 to listOf(7), 14 to listOf(24, 4), 24 to listOf(14, 4), 1 to listOf(11), 17 to listOf(11, 27), 19 to listOf(9, 29)
        )
        val ConfusableMonths = mapOf(1 to listOf(7), 7 to listOf(1, 4), 4 to listOf(7), 9 to listOf(6), 6 to listOf(9), 2 to listOf(5), 5 to listOf(2))
        val ConfusableCounts = mapOf(
            1 to listOf(8, 7), 8 to listOf(1, 6, 4), 6 to listOf(8, 3), 4 to listOf(8, 7), 3 to listOf(6, 4), 7 to listOf(1, 4), 2 to listOf(5), 5 to listOf(2), 10 to listOf(9, 4)
        )
        val MonthNames = listOf(
            "January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"
        )
    }

}
