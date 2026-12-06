import com.arkhins.nihonjo.core.PointF
import com.arkhins.nihonjo.core.handwriting.HandwritingReference
import com.arkhins.nihonjo.core.handwriting.KanjiHandwriting
import com.arkhins.nihonjo.core.handwriting.StrokeShape
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Draw to search: synthetic strokes in the 109-unit box, matched against made-up references. */
class KanjiHandwritingTest {

    private fun line(x1: Float, y1: Float, x2: Float, y2: Float): StrokeShape =
        KanjiHandwriting.shapeOf(listOf(PointF(x1, y1), PointF(x2, y2)))!!

    private fun ref(character: String, vararg strokes: StrokeShape, frequency: Int? = 100) =
        HandwritingReference(character, strokes.toList(), frequency)

    // Rough shapes of a few simple kanji.
    private val one = ref("一", line(15f, 55f, 95f, 55f))
    private val stick = ref("丨", line(55f, 10f, 55f, 100f))
    private val ten = ref("十", line(15f, 50f, 95f, 50f), line(55f, 10f, 55f, 100f))
    private val two = ref("二", line(30f, 30f, 80f, 30f), line(15f, 85f, 95f, 85f))
    private val person = ref("人", line(55f, 15f, 15f, 95f), line(50f, 45f, 95f, 95f))
    private val eight = ref("八", line(40f, 25f, 15f, 85f), line(65f, 25f, 95f, 85f))
    private val earth = ref(
        "土",
        line(25f, 45f, 85f, 45f), line(55f, 15f, 55f, 90f), line(10f, 92f, 100f, 92f)
    )
    private val king = ref(
        "王",
        line(20f, 20f, 90f, 20f), line(55f, 20f, 55f, 90f), line(25f, 55f, 85f, 55f), line(10f, 92f, 100f, 92f)
    )
    private val all = listOf(one, stick, ten, two, person, eight, earth, king)

    private fun best(vararg drawn: StrokeShape): String = KanjiHandwriting.rank(drawn.toList(), all).first()

    @Test
    fun aHorizontalLineIsOne() {
        assertEquals("一", best(line(20f, 50f, 90f, 52f)))
    }

    @Test
    fun aVerticalLineIsTheStick() {
        assertEquals("丨", best(line(52f, 15f, 54f, 95f)))
    }

    @Test
    fun acrossThenDownIsTen() {
        assertEquals("十", best(line(20f, 52f, 90f, 50f), line(54f, 15f, 56f, 98f)))
    }

    @Test
    fun twoLinesAcrossAreTwo() {
        assertEquals("二", best(line(35f, 32f, 75f, 30f), line(18f, 80f, 92f, 82f)))
    }

    @Test
    fun aSmallTenInTheCornerIsStillTen() {
        // Half size, in the top left: the drawing is scaled to its own box first.
        assertEquals("十", best(line(5f, 25f, 45f, 25f), line(25f, 5f, 25f, 50f)))
    }

    @Test
    fun personAndEightAreTold() {
        assertEquals("人", best(line(55f, 18f, 18f, 92f), line(50f, 48f, 92f, 92f)))
        assertEquals("八", best(line(38f, 28f, 18f, 82f), line(66f, 28f, 92f, 82f)))
    }

    @Test
    fun strokesWrittenTheOtherWayRoundStillFindTen() {
        val drawn = listOf(line(54f, 15f, 56f, 98f), line(20f, 52f, 90f, 50f))
        assertTrue("十" in KanjiHandwriting.rank(drawn, all).take(3))
    }

    @Test
    fun theSameCountComesBeforeAPartialMatch() {
        // Three strokes of 土: 土 itself, not 王 (which starts the same way but has four).
        assertEquals("土", best(line(25f, 45f, 85f, 45f), line(55f, 15f, 55f, 90f), line(10f, 92f, 100f, 92f)))
    }

    @Test
    fun aStrokeDrawnBackwardsCostsMore() {
        val forward = KanjiHandwriting.cost(listOf(line(20f, 50f, 90f, 50f)), one)
        val backward = KanjiHandwriting.cost(listOf(line(90f, 50f, 20f, 50f)), one)
        assertTrue(forward < backward, "forward $forward, backward $backward")
    }

    @Test
    fun theStrokeCountsLookedAtStartWithTheDrawnOne() {
        assertEquals(listOf(1, 2, 3), KanjiHandwriting.strokeCountsToLook(1))
        assertEquals(listOf(5, 6, 4, 7, 3), KanjiHandwriting.strokeCountsToLook(5))
        assertTrue(KanjiHandwriting.strokeCountsToLook(0).isEmpty())
    }

    @Test
    fun moreStrokesThanAnyKanjiNearItFindNothing() {
        val drawn = List(9) { line(10f, 10f + it * 10f, 90f, 10f + it * 10f) }
        assertTrue(KanjiHandwriting.rank(drawn, all).isEmpty())
    }

    @Test
    fun aStrokeFromTheStrokeDataIsRead() {
        // A KanjiVG-style 一: a flat curve, then a smooth S curve.
        val shape = KanjiHandwriting.shapeOfSvg("M20,55c10,0,20,0,30,0s25,0,40,0")!!
        assertEquals(KanjiHandwriting.SamplePoints, shape.size)
        assertTrue(abs(shape.xs.first() - 20f) < 0.01f && abs(shape.ys.first() - 55f) < 0.01f)
        assertTrue(abs(shape.xs.last() - 90f) < 0.01f && abs(shape.ys.last() - 55f) < 0.01f)
        assertEquals("一", KanjiHandwriting.rank(listOf(shape), all).first())
    }

    @Test
    fun pointsAreSpacedEvenly() {
        val shape = KanjiHandwriting.shapeOf(listOf(PointF(0f, 0f), PointF(10f, 0f), PointF(90f, 0f)))!!
        val step = shape.xs[1] - shape.xs[0]
        for (i in 1 until shape.size) assertTrue(abs(shape.xs[i] - shape.xs[i - 1] - step) < 0.01f)
    }

    @Test
    fun aTapIsADot() {
        val shape = KanjiHandwriting.shapeOf(listOf(PointF(40f, 40f)))!!
        assertTrue(shape.xs.all { it == 40f } && shape.ys.all { it == 40f })
    }
}
