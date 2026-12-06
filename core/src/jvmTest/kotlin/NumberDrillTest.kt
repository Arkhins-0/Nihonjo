import com.arkhins.nihonjo.core.course.NumberDrill
import com.arkhins.nihonjo.core.course.NumbersFile
import java.io.File
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The counters, dates and times drill: four distinct choices, one right, no right reading among the wrong ones. */
class NumberDrillTest {

    private val sets = Json { ignoreUnknownKeys = true }.decodeFromString<NumbersFile>(
        File("src/commonMain/composeResources/files/course/numbers.json").readText()
    ).sets

    @Test
    fun theFileHasEverySet() {
        assertEquals(12, sets.size)
        assertTrue(sets.all { it.items.size >= 9 })
    }

    @Test
    fun everyQuestionHasOneRightAnswerAndNoOtherRightReading() {
        repeat(20) { seed ->
            NumberDrill.questions(sets, count = 40, random = Random(seed)).forEach { q ->
                assertEquals(4, q.choices.size, "${q.item.written}: ${q.choices}")
                assertEquals(4, q.choices.toSet().size, "${q.item.written}: ${q.choices}")
                if (q.heard) {
                    assertEquals(q.item.written, q.choices[q.answer])
                } else {
                    assertEquals(q.item.reading, q.choices[q.answer])
                    val wrong = q.choices.filterIndexed { i, _ -> i != q.answer }
                    assertTrue(wrong.none { it in q.item.readings }, "${q.item.written}: $wrong")
                }
            }
        }
    }

    @Test
    fun soundChangesAreOfferedAsTraps() {
        val hon = sets.first { it.id == "hon" }
        val three = hon.items[2]
        val wrong = NumberDrill.wrongReadings(hon, three, Random(1)).take(3)
        assertTrue(wrong.any { it == "さんほん" || it == "さんぽん" || it == "さっぽん" }, "$wrong")
    }
}
