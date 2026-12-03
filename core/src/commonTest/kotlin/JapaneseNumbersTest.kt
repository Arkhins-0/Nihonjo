import com.arkhins.nihonjo.core.japanese.JapaneseNumbers
import com.arkhins.nihonjo.core.japanese.JapaneseNumbers.Counter
import kotlin.test.Test
import kotlin.test.assertEquals

class JapaneseNumbersTest {

    @Test
    fun plainNumbers() {
        assertEquals("さんぜんろっぴゃく", JapaneseNumbers.read(3600))
        assertEquals("はっせんはっぴゃくはちじゅうはち", JapaneseNumbers.read(8888))
        assertEquals("いちまん", JapaneseNumbers.read(10_000))
        assertEquals("じゅうごまんさんびゃく", JapaneseNumbers.read(150_300))
        assertEquals("せんひゃくじゅういち", JapaneseNumbers.read(1111))
    }

    @Test
    fun prices() {
        assertEquals("よえん", JapaneseNumbers.yen(4))
        assertEquals("さんぜんろっぴゃくえん", JapaneseNumbers.yen(3600))
        assertEquals("にせんきゅうひゃくはちじゅうえん", JapaneseNumbers.yen(2980))
        assertEquals("いちまんよんせんえん", JapaneseNumbers.yen(14_000))
    }

    @Test
    fun clockTimes() {
        assertEquals("よじはん", JapaneseNumbers.time(4, 30))
        assertEquals("しちじ", JapaneseNumbers.time(7, 0))
        assertEquals("くじごふん", JapaneseNumbers.time(9, 5))
        assertEquals("じゅういちじじゅっぷん", JapaneseNumbers.time(11, 10))
        assertEquals("いちじよんじゅうごふん", JapaneseNumbers.time(1, 45))
        assertEquals(
            listOf("いっぷん", "にふん", "さんぷん", "よんぷん", "ごふん", "ろっぷん", "ななふん", "はっぷん", "きゅうふん", "じゅっぷん"),
            (1..10).map { JapaneseNumbers.minutes(it) }
        )
    }

    @Test
    fun dates() {
        assertEquals("くがつはつか", JapaneseNumbers.date(9, 20))
        assertEquals("しがつついたち", JapaneseNumbers.date(4, 1))
        assertEquals("しちがつじゅうよっか", JapaneseNumbers.date(7, 14))
        assertEquals("じゅうにがつにじゅうくにち", JapaneseNumbers.date(12, 29))
        assertEquals("じゅうしちにち", JapaneseNumbers.dayOfMonth(17))
        assertEquals("ようか", JapaneseNumbers.dayOfMonth(8))
        assertEquals("さんじゅういちにち", JapaneseNumbers.dayOfMonth(31))
    }

    @Test
    fun counters() {
        assertEquals(
            listOf("いっぽん", "にほん", "さんぼん", "よんほん", "ごほん", "ろっぽん", "ななほん", "はっぽん", "きゅうほん", "じゅっぽん"),
            (1..10).map { JapaneseNumbers.count(it, Counter.Long) }
        )
        assertEquals("ひゃっぽん", JapaneseNumbers.count(100, Counter.Long))
        assertEquals("さんびき", JapaneseNumbers.count(3, Counter.Animals))
        assertEquals("ろっぱい", JapaneseNumbers.count(6, Counter.Cups))
        assertEquals(listOf("ひとり", "ふたり", "さんにん", "よにん"), (1..4).map { JapaneseNumbers.count(it, Counter.People) })
        assertEquals("じゅうよにん", JapaneseNumbers.count(14, Counter.People))
        assertEquals("さんがい", JapaneseNumbers.count(3, Counter.Floors))
        assertEquals("じゅっかい", JapaneseNumbers.count(10, Counter.Times))
        assertEquals("はっこ", JapaneseNumbers.count(8, Counter.Small))
        assertEquals("いっさつ", JapaneseNumbers.count(1, Counter.Books))
        assertEquals("はたち", JapaneseNumbers.count(20, Counter.Age))
        assertEquals("はっさい", JapaneseNumbers.count(8, Counter.Age))
        assertEquals("よんまい", JapaneseNumbers.count(4, Counter.Flat))
        assertEquals("よっつ", JapaneseNumbers.count(4, Counter.Things))
        assertEquals("とお", JapaneseNumbers.count(10, Counter.Things))
    }

}
