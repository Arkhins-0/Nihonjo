package com.arkhins.nihonjo.core.reader

/**
 * Dictionary forms a conjugated word may come from: 食べました → 食べる, 書いて → 書く,
 * 高かった → 高い, 来ない → 来る. Only candidates; the dictionary says which are words.
 * Two steps are followed (書かせられた → 書かせられる → 書く), which covers most of what a
 * learner meets in a text.
 */
object Deinflection {

    /** [whole] rules hold the whole verb (します → する), so they may match the word itself. */
    private class Rule(val from: String, val to: String, val whole: Boolean = false)

    private val rules: List<Rule> = buildList {
        // Polite and plain endings on a stem that ends in る (ichidan): 食べ + ます → 食べる.
        val ichidan = listOf(
            "ます", "ました", "ません", "ませんでした", "ましょう", "た", "て", "ない", "なかった",
            "なくて", "られる", "させる", "よう", "れば", "ろ", "たい", "たかった", "たくない", "ず", "ずに",
            "ている", "ていた", "てる", "てた", "ちゃう", "ちゃった", "られた", "させた", "られない", "させない"
        )
        ichidan.forEach { add(Rule(it, "る")) }

        // Godan: each ending row and the forms built on it.
        class Row(val u: String, val i: String, val a: String, val e: String, val o: String, val ta: String, val te: String)
        val rows = listOf(
            Row("う", "い", "わ", "え", "お", "った", "って"),
            Row("く", "き", "か", "け", "こ", "いた", "いて"),
            Row("ぐ", "ぎ", "が", "げ", "ご", "いだ", "いで"),
            Row("す", "し", "さ", "せ", "そ", "した", "して"),
            Row("つ", "ち", "た", "て", "と", "った", "って"),
            Row("ぬ", "に", "な", "ね", "の", "んだ", "んで"),
            Row("ぶ", "び", "ば", "べ", "ぼ", "んだ", "んで"),
            Row("む", "み", "ま", "め", "も", "んだ", "んで"),
            Row("る", "り", "ら", "れ", "ろ", "った", "って"),
        )
        rows.forEach { r ->
            listOf("ます", "ました", "ません", "ませんでした", "ましょう", "たい", "たかった", "たくない", "ながら", "に")
                .forEach { add(Rule(r.i + it, r.u)) }
            listOf("ない", "なかった", "なくて", "れる", "せる", "れた", "せた", "ず", "ずに")
                .forEach { add(Rule(r.a + it, r.u)) }
            listOf("ば", "る", "た", "ない", "ます").forEach { add(Rule(r.e + it, r.u)) } // potential, conditional
            add(Rule(r.e, r.u)) // command
            add(Rule(r.o + "う", r.u)) // volitional
            add(Rule(r.ta, r.u))
            add(Rule(r.te, r.u))
            add(Rule(r.te + "いる", r.u))
            add(Rule(r.te + "いた", r.u))
            add(Rule(r.te + "る", r.u))
        }
        // 行く is the one く verb with って and った.
        add(Rule("った", "く")); add(Rule("って", "く"))

        // する and 来る, with or without a noun before する (勉強します → 勉強する).
        listOf("します", "しました", "しません", "しませんでした", "しましょう", "した", "して", "しない", "しなかった",
            "される", "させる", "しよう", "すれば", "しろ", "したい", "している", "していた", "してる", "せず")
            .forEach { add(Rule(it, "する", whole = true)) }
        listOf("ます", "ました", "ません", "た", "て", "ない", "なかった", "られる", "させる", "よう", "れば", "い", "たい")
            .forEach { add(Rule("来$it", "来る", whole = true)) }
        listOf("きます", "きました", "きません", "きた", "きて", "こない", "こなかった", "こられる", "こよう", "くれば", "こい")
            .forEach { add(Rule(it, "くる", whole = true)) }

        // い-adjectives: 高かった → 高い.
        listOf("かった", "くない", "くなかった", "くて", "く", "ければ", "さ", "そう", "すぎる", "くなる", "くなった")
            .forEach { add(Rule(it, "い")) }
    }.sortedByDescending { it.from.length }

    /** [text] itself first, then every dictionary form it may come from, most likely first. */
    fun candidates(text: String): List<String> {
        val found = LinkedHashSet<String>()
        found += text
        var frontier = listOf(text)
        repeat(2) {
            val next = mutableListOf<String>()
            frontier.forEach { word ->
                rules.forEach { rule ->
                    if (word.endsWith(rule.from) && (word.length > rule.from.length || rule.whole)) {
                        val base = word.dropLast(rule.from.length) + rule.to
                        if (found.add(base)) next += base
                    }
                }
            }
            frontier = next
        }
        return found.toList()
    }
}
