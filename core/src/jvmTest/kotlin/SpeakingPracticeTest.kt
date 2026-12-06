import com.arkhins.nihonjo.core.course.parseFuriganaMarkup
import com.arkhins.nihonjo.core.speech.pitchContour
import com.arkhins.nihonjo.core.speech.pitchTrack
import com.arkhins.nihonjo.core.speech.speakingScore
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The speaking check's score and the shadowing pitch line. */
class SpeakingPracticeTest {

    private val sentence = parseFuriganaMarkup("私[わたし]は学生[がくせい]です。")

    @Test
    fun sameSentenceInKanjiIsAllHeard() {
        val score = speakingScore(sentence, listOf("私は学生です"))!!
        assertEquals(100, score.percent)
        assertTrue(score.heardParts.all { it })
    }

    @Test
    fun kanaOrKatakanaCountsLikeTheKanji() {
        assertEquals(100, speakingScore(sentence, listOf("わたしはガクセイです"))!!.percent)
    }

    @Test
    fun aMissingWordIsMarkedAndLowersTheScore() {
        val score = speakingScore(sentence, listOf("私はです"))!!
        assertTrue(score.percent in 40..80, "score ${score.percent}")
        // 私 は 学生 です (the 。 isn't a part): only 学生 is missing.
        assertEquals(listOf(true, true, false, true), score.heardParts)
    }

    @Test
    fun theBestGuessCounts() {
        assertEquals(100, speakingScore(sentence, listOf("わたしは", "私は学生です"))!!.percent)
    }

    @Test
    fun pitchOfAToneIsFound() {
        val rate = 16_000
        val tone = ShortArray(rate) { (8000 * sin(2 * PI * 200 * it / rate)).toInt().toShort() }
        val track = pitchTrack(tone, rate)
        val voiced = track.filter { it > 0f }
        assertTrue(voiced.size > track.size / 2)
        assertTrue(voiced.all { abs(it - 200f) < 10f }, "pitch ${voiced.take(5)}")
        // A steady tone sits at its own middle: 0 semitones throughout.
        assertTrue(pitchContour(track).filterNotNull().all { abs(it) < 0.5f })
    }
}
