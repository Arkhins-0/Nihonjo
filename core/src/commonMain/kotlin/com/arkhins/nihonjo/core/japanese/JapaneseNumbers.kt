package com.arkhins.nihonjo.core.japanese

/**
 * How numbers are said in Japanese, in kana: plain numbers, prices, clock times, dates and
 * counts with the common counters, with their sound changes (いっぽん, さんびゃく, ようか, はつか).
 * Used by the listening drill for numbers and times.
 */
object JapaneseNumbers {

    private val ones = listOf("", "いち", "に", "さん", "よん", "ご", "ろく", "なな", "はち", "きゅう")

    private fun belowTenThousand(number: Int): String {
        var n = number
        val out = StringBuilder()
        val thousands = n / 1000
        n %= 1000
        if (thousands > 0) out.append(
            when (thousands) {
                1 -> "せん"
                3 -> "さんぜん"
                8 -> "はっせん"
                else -> ones[thousands] + "せん"
            }
        )
        val hundreds = n / 100
        n %= 100
        if (hundreds > 0) out.append(
            when (hundreds) {
                1 -> "ひゃく"
                3 -> "さんびゃく"
                6 -> "ろっぴゃく"
                8 -> "はっぴゃく"
                else -> ones[hundreds] + "ひゃく"
            }
        )
        val tens = n / 10
        n %= 10
        if (tens > 0) out.append(if (tens == 1) "じゅう" else ones[tens] + "じゅう")
        return out.append(ones[n]).toString()
    }

    /** 0 to 99,999,999 as it is said: 3,600 さんぜんろっぴゃく, 10,000 いちまん. */
    fun read(number: Int): String {
        require(number in 0..99_999_999) { "Out of range: $number" }
        if (number == 0) return "ゼロ"
        val tenThousands = number / 10_000
        val rest = number % 10_000
        return (if (tenThousands > 0) belowTenThousand(tenThousands) + "まん" else "") + belowTenThousand(rest)
    }

    /** いち→いっ, ろく→ろっ, はち→はっ, じゅう→じゅっ, ひゃく→ひゃっ, for the endings named in [which]. */
    private fun doubled(reading: String, which: Set<Int>): String {
        val changes = listOf(
            Triple("いち", "いっ", 1), Triple("ろく", "ろっ", 6), Triple("はち", "はっ", 8),
            Triple("じゅう", "じゅっ", 10), Triple("ひゃく", "ひゃっ", 100)
        )
        for ((full, short, key) in changes) {
            if (key in which && reading.endsWith(full)) return reading.dropLast(full.length) + short
        }
        return reading
    }

    /** A number whose last digit is 4, 7 or 9 said the way a counter wants it (よ, しち, く). */
    private fun withLast(number: Int, four: String? = null, seven: String? = null, nine: String? = null): String {
        val reading = read(number)
        return when (number % 10) {
            4 -> if (four != null) reading.dropLast(2) + four else reading
            7 -> if (seven != null) reading.dropLast(2) + seven else reading
            9 -> if (nine != null) reading.dropLast(3) + nine else reading
            else -> reading
        }
    }

    /** A price: 4円 よえん, 3,600円 さんぜんろっぴゃくえん. */
    fun yen(amount: Int): String = withLast(amount, four = "よ") + "えん"

    /** An hour on the clock: 4時 よじ, 7時 しちじ, 9時 くじ. */
    fun hour(hour: Int): String = withLast(hour, four = "よ", seven = "しち", nine = "く") + "じ"

    /** Minutes: 1分 いっぷん, 3分 さんぷん, 10分 じゅっぷん, 15分 じゅうごふん. */
    fun minutes(minutes: Int): String = count(minutes, Counter.Minutes)

    /** A clock time: 4:30 よじはん, 9:05 くじごふん, 7:00 しちじ. */
    fun time(hour: Int, minute: Int): String = hour(hour) + when (minute) {
        0 -> ""
        30 -> "はん"
        else -> minutes(minute)
    }

    /** A month: 4月 しがつ, 7月 しちがつ, 9月 くがつ. */
    fun month(month: Int): String = when (month) {
        4 -> "し"
        7 -> "しち"
        9 -> "く"
        else -> read(month)
    } + "がつ"

    private val specialDays = mapOf(
        1 to "ついたち", 2 to "ふつか", 3 to "みっか", 4 to "よっか", 5 to "いつか", 6 to "むいか", 7 to "なのか",
        8 to "ようか", 9 to "ここのか", 10 to "とおか", 14 to "じゅうよっか", 20 to "はつか", 24 to "にじゅうよっか"
    )

    /** A day of the month: 1日 ついたち, 8日 ようか, 20日 はつか, 17日 じゅうしちにち, 19日 じゅうくにち. */
    fun dayOfMonth(day: Int): String =
        specialDays[day] ?: (withLast(day, seven = "しち", nine = "く") + "にち")

    /** A date: 9月20日 くがつはつか. */
    fun date(month: Int, day: Int): String = month(month) + dayOfMonth(day)

    /** The counters the drill uses, each with what it counts. */
    enum class Counter(val written: String, val reading: String, val counts: String) {
        Things("つ", "つ", "things"),
        People("人", "にん", "people"),
        Long("本", "ほん", "long things: bottles, pens, umbrellas"),
        Flat("枚", "まい", "flat things: tickets, shirts, sheets"),
        Small("個", "こ", "small things: apples, eggs"),
        Books("冊", "さつ", "books and notebooks"),
        Machines("台", "だい", "machines and cars"),
        Cups("杯", "はい", "cups and glasses"),
        Animals("匹", "ひき", "small animals"),
        Age("歳", "さい", "years of age"),
        Floors("階", "かい", "floors"),
        Times("回", "かい", "times"),
        Minutes("分", "ふん", "minutes")
    }

    private val nativeCounts = listOf(
        "", "ひとつ", "ふたつ", "みっつ", "よっつ", "いつつ", "むっつ", "ななつ", "やっつ", "ここのつ", "とお"
    )

    private fun String.voiced(row: String): String = row["はひふへほ".indexOf(first())] + drop(1)

    /** A count: 8本 はっぽん, 3階 さんがい, 2人 ふたり, 20歳 はたち, 4つ よっつ. [number] is 1 to 9,999. */
    fun count(number: Int, counter: Counter): String {
        require(number in 1..9_999) { "Out of range: $number" }
        val last = number % 10
        val reading = read(number)
        return when (counter) {
            Counter.Things -> if (number <= 10) nativeCounts[number] else reading

            Counter.People -> when {
                number == 1 -> "ひとり"
                number == 2 -> "ふたり"
                last == 4 -> reading.dropLast(2) + "よにん"
                else -> reading + "にん"
            }

            // ほん, ひき, はい: いっぽん, さんぼん, ろっぽん, はっぽん, じゅっぽん; ふん: さんぷん, よんぷん.
            Counter.Long, Counter.Animals, Counter.Cups, Counter.Minutes -> {
                val base = counter.reading
                val onlyThreeVoices = counter != Counter.Minutes
                when {
                    last == 1 || last == 6 || last == 8 -> doubled(reading, setOf(1, 6, 8)) + base.voiced("ぱぴぷぺぽ")
                    last == 0 && number % 100 != 0 -> doubled(reading, setOf(10)) + base.voiced("ぱぴぷぺぽ")
                    last == 0 && number % 1000 != 0 -> doubled(reading, setOf(100)) + base.voiced("ぱぴぷぺぽ")
                    last == 0 -> reading + if (onlyThreeVoices) base.voiced("ばびぶべぼ") else base.voiced("ぱぴぷぺぽ")
                    last == 3 -> reading + if (onlyThreeVoices) base.voiced("ばびぶべぼ") else base.voiced("ぱぴぷぺぽ")
                    last == 4 && counter == Counter.Minutes -> reading + base.voiced("ぱぴぷぺぽ")
                    else -> reading + base
                }
            }

            // か-row: いっこ, ろっこ, はっこ, じゅっこ; 三階 さんがい.
            Counter.Small, Counter.Floors, Counter.Times -> when {
                last == 3 && counter == Counter.Floors -> reading + "がい"
                else -> doubled(reading, setOf(1, 6, 8, 10, 100)) + counter.reading
            }

            // さ-row: いっさつ, はっさい, じゅっさつ; 二十歳 はたち.
            Counter.Books, Counter.Age -> when {
                counter == Counter.Age && number == 20 -> "はたち"
                else -> doubled(reading, setOf(1, 8, 10)) + counter.reading
            }

            Counter.Flat, Counter.Machines -> reading + counter.reading
        }
    }

    /** How a count is written: 8本, 2人, 4つ. */
    fun written(number: Int, counter: Counter): String = "$number${counter.written}"

}
