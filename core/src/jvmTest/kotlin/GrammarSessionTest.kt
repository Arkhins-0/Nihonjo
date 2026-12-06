import com.arkhins.nihonjo.core.course.GrammarPoint
import com.arkhins.nihonjo.core.course.GrammarQuizItem
import com.arkhins.nihonjo.core.course.GrammarSessionItem
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study.GrammarSession
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_study.GrammarStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** A new point is taught once: practising it straight after its lesson page doesn't teach it again. */
class GrammarSessionTest {

    private val point = GrammarPoint(
        id = "n5-test",
        pattern = "〜は〜です",
        meaning = "X is Y",
        formation = emptyList(),
        explanation = "",
        examples = emptyList(),
        quiz = listOf(GrammarQuizItem(type = "choice"), GrammarQuizItem(type = "choice"))
    )
    private val newItem = GrammarSessionItem(JlptLevel.N5, point, isNew = true)

    @Test
    fun newPointStartsWithItsLesson() {
        val session = GrammarSession(listOf(newItem))
        assertIs<GrammarStep.Lesson>(session.steps.first())
        assertEquals(1, session.steps.count { it is GrammarStep.Lesson })
    }

    @Test
    fun lessonJustReadStartsAtTheQuiz() {
        val session = GrammarSession(listOf(newItem), skipLessons = true)
        assertIs<GrammarStep.Quiz>(session.steps.first())
        assertEquals(0, session.steps.count { it is GrammarStep.Lesson })
    }

}
