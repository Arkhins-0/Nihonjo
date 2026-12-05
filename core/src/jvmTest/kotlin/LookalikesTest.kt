import com.arkhins.nihonjo.core.course.GrammarFile
import com.arkhins.nihonjo.core.course.LookalikesFile
import java.io.File
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every look-alike set names real grammar points, and every question has one right choice with its reasons. */
class LookalikesTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val folder = File("src/commonMain/composeResources/files/course")

    @Test
    fun lookalikesAreWellFormed() {
        val ids = listOf("n5", "n4", "n3", "n2", "n1").flatMap { level ->
            json.decodeFromString<GrammarFile>(File(folder, "grammar_$level.json").readText()).points.map { it.id }
        }.toSet()
        val groups = json.decodeFromString<LookalikesFile>(File(folder, "lookalikes.json").readText()).groups
        assertTrue(groups.size >= 20, "only ${groups.size} groups")
        assertEquals(groups.size, groups.map { it.id }.toSet().size, "group ids are unique")
        groups.forEach { group ->
            assertTrue(group.members.size >= 2, "${group.id}: fewer than 2 members")
            group.members.forEach { assertTrue(it.point in ids, "${group.id}: no point ${it.point}") }
            val labels = group.members.map { it.label }
            group.pairs.forEach { assertTrue(it.member in labels.indices, "${group.id}: pair member ${it.member}") }
            group.drill.forEachIndexed { i, item ->
                assertEquals(labels, item.choices, "${group.id} drill $i: choices are the members")
                assertTrue(item.answer in item.choices.indices, "${group.id} drill $i: answer")
                assertEquals(item.choices.size, item.reasons.size, "${group.id} drill $i: a reason per choice")
                assertEquals(1, item.ja.split("＿＿").size - 1, "${group.id} drill $i: one blank")
            }
        }
    }
}
