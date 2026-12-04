import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.PlacementCheck
import kotlin.test.Test
import kotlin.test.assertEquals

class PlacementCheckTest {

    @Test
    fun startsAtTheFirstLevelNotPassed() {
        val scores = mapOf(JlptLevel.N5 to 7, JlptLevel.N4 to 5, JlptLevel.N3 to 2)
        assertEquals(JlptLevel.N3, PlacementCheck.startLevel(scores, JlptLevel.N2))
    }

    @Test
    fun failingN5StartsAtN5() {
        assertEquals(JlptLevel.N5, PlacementCheck.startLevel(mapOf(JlptLevel.N5 to 3), JlptLevel.N1))
    }

    @Test
    fun passingEveryLevelStartsAtTheTarget() {
        val scores = mapOf(JlptLevel.N5 to 7, JlptLevel.N4 to 6)
        assertEquals(JlptLevel.N4, PlacementCheck.startLevel(scores, JlptLevel.N4))
    }
}
