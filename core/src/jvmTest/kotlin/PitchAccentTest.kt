import com.arkhins.nihonjo.core.course.PitchAccent
import kotlin.test.Test
import kotlin.test.assertEquals

/** Morae and which of them are high. */
class PitchAccentTest {

    @Test
    fun smallKanaJoinTheMoraBefore() {
        assertEquals(listOf("きょ", "う"), PitchAccent.morae("きょう"))
        assertEquals(listOf("が", "っ", "こ", "う"), PitchAccent.morae("がっこう"))
    }

    @Test
    fun patterns() {
        // はし 箸 (1): high-low. はし 橋 (2): low-high, the particle low. がくせい (0): low then high.
        assertEquals(listOf(true, false), PitchAccent.highs(2, 1))
        assertEquals(listOf(false, true), PitchAccent.highs(2, 2))
        assertEquals(listOf(false, true, true, true), PitchAccent.highs(4, 0))
        // おとうと (4): low, high, high, high, then the particle falls.
        assertEquals(listOf(false, true, true, true), PitchAccent.highs(4, 4))
        // あなた (2): low, high, low.
        assertEquals(listOf(false, true, false), PitchAccent.highs(3, 2))
    }

    @Test
    fun theFileReads() {
        val file = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .decodeFromString<com.arkhins.nihonjo.core.course.PitchAccentsFile>(
                java.io.File("src/commonMain/composeResources/files/course/pitch_accents.json").readText()
            )
        assertEquals(listOf(0), PitchAccent.of(file.words, "学生", "がくせい"))
        assertEquals(true, file.words.size > 7000)
    }
}
