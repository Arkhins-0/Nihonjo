import com.arkhins.nihonjo.core.stroke_evaluator.DefaultKanjiStrokeEvaluator
import com.arkhins.nihonjo.presentation.common.ui.kanji.parseKanjiStrokes
import com.arkhins.nihonjo.core.logger.LoggerConfiguration
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.dsl.module
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Short strokes, like the 丶 in 国, written the way a finger writes them. Runs on the desktop's Skia. */
class StrokeEvaluatorTest {

    private val evaluator = DefaultKanjiStrokeEvaluator()

    // The 丶 of 国 (KanjiVG 056fd, stroke 7).
    private val dot = "M61.25,66.25c1.75,1.03,4.52,4.23,4.96,5.83"

    @BeforeTest
    fun startLogger() {
        // The evaluator logs its error parts; Logger reads its setting from Koin.
        if (GlobalContext.getOrNull() == null) {
            startKoin { modules(module { single { LoggerConfiguration(isEnabled = false) } }) }
        }
    }

    // The path parser reads M, C and S only, so straight lines are written as flat curves.
    private fun check(drawn: String, reference: String = dot): Boolean {
        val (user, ref) = parseKanjiStrokes(listOf(drawn, reference))
        return evaluator.areStrokesSimilar(user, ref)
    }

    @Test
    fun dotDrawnAsItIsPasses() {
        assertTrue(check(dot))
    }

    @Test
    fun dotDrawnBiggerPasses() {
        assertTrue(check("M60.5,65c2.5,1.6,6,5.6,6.6,8.2"))
    }

    @Test
    fun dotDrawnAsAStraightDownTickPasses() {
        assertTrue(check("M63,66c0,2,0,4,0,6"))
    }

    @Test
    fun dotDrawnAsAStraightSideTickPasses() {
        assertTrue(check("M61,68c2,0.33,4,0.67,6,1"))
    }

    @Test
    fun longStrokeInPlaceOfTheDotFails() {
        assertFalse(check("M30,40c16,0,33,0,50,0"))
    }

    @Test
    fun dotFarFromItsPlaceFails() {
        assertFalse(check("M20,20c1.75,1.03,4.52,4.23,4.96,5.83"))
    }

    @Test
    fun horizontalStrokeStillNeedsItsShape() {
        // 一 against a stroke of the same length going up and down.
        assertFalse(check("M20,30c10,13,25,27,35,40c10,-13,25,-27,35,-40", reference = "M20,50c10,-1 60,-2 70,-1"))
    }
}
