import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.exam.Exam
import com.arkhins.nihonjo.core.exam.ExamConfig
import com.arkhins.nihonjo.core.exam.ExamQuestion
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.core.exam.QuestionKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExamDayTest {

    @Test
    fun theRealTimingsByLevel() {
        assertEquals(listOf(20, 40, 30), ExamConfig.examDay(JlptLevel.N5, listening = true).periods.map { it.minutes })
        assertEquals(140, ExamConfig.examDay(JlptLevel.N3, listening = true).minutes)
        assertEquals(listOf(105, 50), ExamConfig.examDay(JlptLevel.N2, listening = true).periods.map { it.minutes })
        // Without a voice, Listening's part is left out and its time with it.
        val n1 = ExamConfig.examDay(JlptLevel.N1, listening = false)
        assertEquals(listOf(110), n1.periods.map { it.minutes })
        assertEquals(110, n1.minutes)
        assertTrue(ExamConfig.examDay(JlptLevel.N4).examDay)
    }

    @Test
    fun eachPartReachesOnlyItsOwnQuestions() {
        fun q(section: ExamSection) = ExamQuestion(id = "", section = section, kind = QuestionKind.WordReading, prompt = "")
        val questions = listOf(ExamSection.Vocabulary, ExamSection.Vocabulary, ExamSection.Grammar, ExamSection.Reading)
            .map(::q).mapIndexed { i, it -> it.copy(id = "q$i") }
        val exam = Exam(ExamConfig.examDay(JlptLevel.N5, listening = true), questions)
        // Listening came out empty, so only two parts are sat.
        assertEquals(2, exam.periods.size)
        assertEquals(0..1, exam.periodRange(0))
        assertEquals(2..3, exam.periodRange(1))
        assertTrue(exam.periodRange(2).isEmpty())
    }
}
