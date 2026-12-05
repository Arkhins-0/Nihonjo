import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.exam.ExamAttempt
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.core.exam.PassChance
import com.arkhins.nihonjo.core.exam.PassPredictor
import com.arkhins.nihonjo.core.exam.SectionScore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The pass predictor puts mock exams on the JLPT's 180-point scale and checks every part's minimum. */
class PassPredictorTest {

    private fun mock(level: JlptLevel, vararg scores: Pair<ExamSection, Pair<Int, Int>>, finishedAt: Long = 0) = ExamAttempt(
        finishedAt = finishedAt,
        title = "mock",
        levelNumber = level.number,
        mock = true,
        correct = scores.sumOf { it.second.first },
        total = scores.sumOf { it.second.second },
        passed = false,
        sections = scores.map { (section, score) -> SectionScore(section, score.first, score.second) },
        seconds = 0
    )

    @Test
    fun noMockExamNoPrediction() {
        assertNull(PassPredictor.predict(JlptLevel.N3, emptyList()))
    }

    @Test
    fun strongWrittenPartsAreLikelyAndListeningIsUntested() {
        val attempt = mock(
            JlptLevel.N3,
            ExamSection.Vocabulary to (16 to 18), ExamSection.Grammar to (10 to 12), ExamSection.Reading to (5 to 6)
        )
        val prediction = PassPredictor.predict(JlptLevel.N3, listOf(attempt))!!
        assertEquals(listOf(52, 50, null), prediction.parts.map { it.points })
        assertEquals(1, prediction.untested.size)
        assertEquals(PassChance.Likely, prediction.chance)
    }

    @Test
    fun aPartUnderItsMinimumIsNotYetEvenWithAGoodTotal() {
        val attempt = mock(
            JlptLevel.N2,
            ExamSection.Vocabulary to (18 to 18), ExamSection.Grammar to (12 to 12), ExamSection.Reading to (1 to 6)
        )
        val prediction = PassPredictor.predict(JlptLevel.N2, listOf(attempt))!!
        assertTrue(prediction.parts[1].underMinimum)
        assertEquals(PassChance.NotYet, prediction.chance)
    }

    @Test
    fun theNewestMockWeighsMost() {
        val newest = mock(JlptLevel.N5, ExamSection.Vocabulary to (18 to 18), ExamSection.Grammar to (12 to 12), ExamSection.Reading to (6 to 6))
        val older = mock(JlptLevel.N5, ExamSection.Vocabulary to (0 to 18), ExamSection.Grammar to (0 to 12), ExamSection.Reading to (0 to 6))
        // Weights 3 and 2: 3/5 of 120.
        assertEquals(72, PassPredictor.predict(JlptLevel.N5, listOf(newest, older))!!.parts[0].points)
    }
}
