package com.arkhins.nihonjo.core.course

import kotlinx.serialization.Serializable
import kotlin.random.Random

/**
 * Counters, dates and times: the numbers whose sound changes (いっぽん, さんぼん, ろっぽん; よっか and
 * ようか; よじ, くじ). Much tested at N5 and N4 and easy to get wrong, so a drill of its own, both read
 * (pick the reading) and heard (pick what was said). The sets are course content:
 * files/course/numbers.json, updated with the lessons.
 */

/** files/course/numbers.json. */
@Serializable
data class NumbersFile(val sets: List<NumberSet> = emptyList())

/** One way of counting: 本 for long things, 日 for dates, 分 for minutes and so on. */
@Serializable
data class NumberSet(
    val id: String,
    /** The counter as written after the number, "本"; empty for つ written in kana after the number. */
    val counter: String,
    val title: String,
    /** What it counts, in a few words. */
    val counts: String,
    /** The rule to remember, shown with the readings and after each answer. */
    val rule: String,
    val kind: NumberKind,
    val items: List<NumberItem>
)

@Serializable
enum class NumberKind(val title: String) { Counters("Counters"), Dates("Dates"), Times("Times") }

/** One number with its counter: "3本", read さんぼん. [also] are other readings that are right too. */
@Serializable
data class NumberItem(
    val written: String,
    val reading: String,
    val also: List<String> = emptyList(),
    /** Wrong readings people often give for this one. */
    val traps: List<String> = emptyList()
) {
    val readings: Set<String> get() = (listOf(reading) + also).toSet()
}

/** One question of the drill. */
data class NumberQuestion(
    val set: NumberSet,
    val item: NumberItem,
    /** Heard: the reading is said and the choices are written forms. Read: the written form is shown. */
    val heard: Boolean,
    val choices: List<String>,
    val answer: Int
)

object NumberDrill {

    /**
     * [count] questions from [sets], none twice in a row. About one in three is heard when
     * [withListening]; the rest are read.
     */
    fun questions(
        sets: List<NumberSet>,
        count: Int = 10,
        withListening: Boolean = true,
        random: Random = Random.Default
    ): List<NumberQuestion> {
        val pool = sets.flatMap { set -> set.items.map { set to it } }
        if (pool.isEmpty()) return emptyList()
        val picked = (pool.shuffled(random) + pool.shuffled(random)).take(count)
        return picked.mapIndexed { index, (set, item) ->
            val heard = withListening && set.items.size >= 4 && index % 3 == 2
            if (heard) heardQuestion(set, item, random) else readQuestion(set, item, random)
        }
    }

    internal fun readQuestion(set: NumberSet, item: NumberItem, random: Random): NumberQuestion {
        val wrong = wrongReadings(set, item, random).take(3)
        val choices = (wrong + item.reading).shuffled(random)
        return NumberQuestion(set, item, heard = false, choices = choices, answer = choices.indexOf(item.reading))
    }

    private fun heardQuestion(set: NumberSet, item: NumberItem, random: Random): NumberQuestion {
        val others = set.items.filter { it != item }.shuffled(random).take(3).map { it.written }
        val choices = (others + item.written).shuffled(random)
        return NumberQuestion(set, item, heard = true, choices = choices, answer = choices.indexOf(item.written))
    }

    /**
     * Readings that sound right but aren't: the item's own traps first, then the number said the
     * plain way with the counter's sound changed or not (さんほん, さんぽん for さんぼん), then other
     * numbers of the same set. None is a reading that would be right.
     */
    internal fun wrongReadings(set: NumberSet, item: NumberItem, random: Random): List<String> {
        val right = item.readings
        val number = item.written.takeWhile { it.isDigit() }.toIntOrNull()
        val made = if (number != null && number <= 10 && set.counter.isNotEmpty()) madeUp(set, number) else emptyList()
        val tricky = (item.traps + made.shuffled(random)).distinct().filter { it !in right && it.isNotEmpty() }
        val others = set.items.filter { it != item }.map { it.reading }.filter { it !in right }.shuffled(random)
        return (tricky.take(3) + others).distinct()
    }

    /** The number in each of its spoken forms joined to the counter's base sound and its changes. */
    private fun madeUp(set: NumberSet, number: Int): List<String> {
        val base = set.items.getOrNull(1)?.reading?.removePrefix("に") ?: return emptyList()
        if (set.kind != NumberKind.Counters && set.id != "fun") return emptyList()
        if (set.id == "tsu" || set.id == "nin") return emptyList()
        val prefixes = NumberPrefixes[number].orEmpty()
        val bases = soundsOf(base)
        val smallTsu = SmallTsu[number]
        return buildList {
            prefixes.forEach { prefix -> bases.forEach { add(prefix + it) } }
            if (smallTsu != null && base.first() in DoublingSounds) bases.forEach { add(smallTsu + it) }
        }
    }

    /** ほん, ぼん, ぽん: the counter with its first sound plain, voiced and half-voiced. */
    private fun soundsOf(base: String): List<String> {
        val first = base.first()
        val row = SoundRows.firstOrNull { first in it } ?: return listOf(base)
        return row.map { it + base.drop(1) }
    }

    private val NumberPrefixes = mapOf(
        1 to listOf("いち"), 2 to listOf("に"), 3 to listOf("さん"), 4 to listOf("よん", "し"),
        5 to listOf("ご"), 6 to listOf("ろく"), 7 to listOf("なな", "しち"), 8 to listOf("はち"),
        9 to listOf("きゅう"), 10 to listOf("じゅう")
    )
    private val SmallTsu = mapOf(1 to "いっ", 3 to "さっ", 6 to "ろっ", 8 to "はっ", 10 to "じゅっ")
    private val SoundRows = listOf("はばぱ", "ひびぴ", "ふぶぷ", "へべぺ", "ほぼぽ", "かが", "こご", "さざ")
    private val DoublingSounds = "かきくけこさしすせそたちつてとはひふへほぱぴぷぺぽ".toSet()
}
