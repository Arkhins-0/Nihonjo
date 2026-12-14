import com.arkhins.nihonjo.core.reader.ReaderSentenceBook
import com.arkhins.nihonjo.core.reader.SavedSentence
import kotlin.test.Test
import kotlin.test.assertEquals

class ReaderSentenceBookTest {

    private val lake = ReaderSentenceBook.wordKey("湖", "みずうみ")
    private val book = ReaderSentenceBook.wordKey("本", "ほん")
    private val cat = ReaderSentenceBook.wordKey(null, "ねこ")

    @Test
    fun wordKeyKeepsKanaOnlyWordsApart() {
        assertEquals("|ねこ", cat)
        assertEquals("湖|みずうみ", lake)
    }

    @Test
    fun mergeKeepsBothSidesWords() {
        val account = ReaderSentenceBook(mapOf(lake to SavedSentence("その湖は広い。", 10)))
        val device = ReaderSentenceBook(mapOf(book to SavedSentence("本を読む。", 20)))
        val merged = account.mergedWith(device)
        assertEquals(setOf(lake, book), merged.byWord.keys)
    }

    @Test
    fun aWordSavedOnBothSidesKeepsTheLaterSentence() {
        val account = ReaderSentenceBook(mapOf(lake to SavedSentence("old", 10), cat to SavedSentence("ねこがいる。", 50)))
        val device = ReaderSentenceBook(mapOf(lake to SavedSentence("new", 30), cat to SavedSentence("ねこだ。", 40)))
        val merged = account.mergedWith(device)
        assertEquals("new", merged.byWord.getValue(lake).sentence)
        assertEquals("ねこがいる。", merged.byWord.getValue(cat).sentence)
    }

    @Test
    fun sentencesMovedFromBeforeTheBookLoseToSavedOnes() {
        // Moved sentences have no time (0), so one saved anywhere since wins.
        val moved = ReaderSentenceBook(mapOf(lake to SavedSentence("moved")))
        val saved = ReaderSentenceBook(mapOf(lake to SavedSentence("saved", 1)))
        assertEquals("saved", moved.mergedWith(saved).byWord.getValue(lake).sentence)
        assertEquals("saved", saved.mergedWith(moved).byWord.getValue(lake).sentence)
    }
}
