import com.arkhins.nihonjo.core.app_data.ImportDeckWord
import com.arkhins.nihonjo.core.exam.KanjiLookalikes
import com.arkhins.nihonjo.core.exam.writingChoices
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The 表記 question's wrong spellings: a kanji swapped for one that looks like it. */
class KanjiLookalikeTest {

    private fun word(id: Long, kanji: String, kana: String) = ImportDeckWord(id, kanji, kana, null)

    @Test
    fun restGetsBody() {
        assertEquals("体", KanjiLookalikes.of('休').take(1))
        assertEquals("体む", KanjiLookalikes.misspellings("休む", shufflePositions = false).first())
    }

    @Test
    fun timeGetsQuestion() {
        assertTrue("時問" in KanjiLookalikes.misspellings("時間"))
    }

    @Test
    fun aMisspellingChangesOneKanjiOnly() {
        for (wrong in KanjiLookalikes.misspellings("時間")) {
            assertEquals(2, wrong.length)
            assertEquals(1, wrong.indices.count { wrong[it] != "時間"[it] }, wrong)
        }
    }

    @Test
    fun theWordItselfIsNeverWrong() {
        val all = listOf(word(1, "休む", "やすむ"), word(2, "時間", "じかん"), word(3, "時計", "とけい"))
        repeat(20) {
            val wrong = assertNotNull(writingChoices(all[1], all))
            assertEquals(3, wrong.size)
            assertEquals(3, wrong.distinct().size)
            assertFalse("時間" in wrong)
        }
    }

    @Test
    fun aSpellingReadTheSameWayIsLeftOut() {
        // Like 会う and 合う: a swap that spells another word with the same reading is right too.
        val all = listOf(word(1, "時間", "じかん"), word(2, "時問", "じかん"))
        repeat(20) {
            val wrong = KanjiLookalikes.misspellings("時間")
            assertTrue("時問" in wrong)
            assertFalse("時問" in assertNotNull(writingChoices(all[0], all)))
        }
    }

}
