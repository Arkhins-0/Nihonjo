import com.arkhins.nihonjo.core.course.GrammarFile
import com.arkhins.nihonjo.core.course.GrammarLessonsFile
import java.io.File
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Each paged lesson belongs to a known point, in course order, and has pages a learner can use. */
class GrammarLessonsTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val folder = File("src/commonMain/composeResources/files/course")
    private val kinds = setOf("hook", "idea", "build", "example", "contrast", "mistake", "usage", "check", "recap")

    @Test
    fun lessonsAreWellFormed() {
        listOf("n5", "n4", "n3", "n2", "n1").forEach { level ->
            val file = File(folder, "lessons_$level.json")
            if (!file.exists()) return@forEach
            val ids = json.decodeFromString<GrammarFile>(File(folder, "grammar_$level.json").readText()).points.map { it.id }
            val lessons = json.decodeFromString<GrammarLessonsFile>(file.readText()).lessons
            assertEquals(ids.filter { id -> lessons.any { it.id == id } }, lessons.map { it.id }, "$level: lessons in course order")
            lessons.forEach { lesson ->
                val pages = lesson.pages
                val id = lesson.id
                assertTrue(pages.size in 4..10, "$id: ${pages.size} pages")
                assertEquals(listOf("hook", "idea"), pages.take(2).map { it.kind }, "$id: starts with a hook and the idea")
                assertEquals(listOf("check", "recap"), pages.takeLast(2).map { it.kind }, "$id: ends with a check and a recap")
                pages.forEachIndexed { i, page ->
                    assertTrue(page.kind in kinds, "$id page $i: unknown kind ${page.kind}")
                    when (page.kind) {
                        "check" -> {
                            assertTrue(page.answer in page.choices.indices, "$id page $i: answer out of range")
                            assertEquals(page.choices.size, page.reasons.size, "$id page $i: a reason per choice")
                            assertTrue(page.ja?.contains("＿＿") == true, "$id page $i: no blank")
                        }
                        "hook", "example" -> assertTrue(!page.ja.isNullOrBlank(), "$id page $i: no sentence")
                        "build" -> assertTrue(page.steps.size >= 2, "$id page $i: fewer than 2 steps")
                        "contrast" -> assertEquals(2, page.pairs.size, "$id page $i: pairs")
                        "recap" -> assertTrue(page.points.isNotEmpty(), "$id page $i: empty recap")
                    }
                    listOfNotNull(page.ja, page.wrong, page.right).forEach { text ->
                        assertEquals(text.count { it == '[' }, text.count { it == ']' }, "$id page $i: furigana brackets in $text")
                    }
                }
            }
        }
    }
}
