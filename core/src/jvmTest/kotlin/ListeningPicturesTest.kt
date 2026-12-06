import com.arkhins.nihonjo.core.listening.ListeningItemsFile
import com.arkhins.nihonjo.core.listening.ListeningType
import com.arkhins.nihonjo.core.listening.PictureKinds
import com.arkhins.nihonjo.core.listening.hasPictures
import com.arkhins.nihonjo.core.listening.toQuestions
import java.io.File
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Every picture item of the bundled listening files can be drawn and asked: a task has one known
 * picture per choice, a scene has its arrow on a person, and the answer is one of the choices.
 */
class ListeningPicturesTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val folder = File("src/commonMain/composeResources/files/course")

    private fun items(level: String) =
        json.decodeFromString<ListeningItemsFile>(File(folder, "listening_$level.json").readText()).items

    @Test
    fun everyPictureItemIsWellFormed() {
        listOf("n5", "n4", "n3", "n2", "n1").forEach { level ->
            val items = items(level)
            assertEquals(items.size, items.map { it.id }.toSet().size, "$level: item ids are unique")
            items.filter { it.hasPictures }.forEach { item ->
                val where = "$level ${item.id}"
                val type = ListeningType.of(item.type)
                assertTrue(type == ListeningType.Task || type == ListeningType.Utterance, "$where: pictures on a ${item.type}")
                assertEquals(1, item.asks.size, "$where: one question")
                val ask = item.asks.single()
                assertTrue(ask.answer in ask.choices.indices, "$where: answer ${ask.answer} of ${ask.choices.size}")
                assertEquals(ask.choices.size, ask.choicesEn.size, "$where: an English line per choice")
                assertEquals(ask.choices.size, ask.why.size, "$where: a reason per choice")
                if (type == ListeningType.Task) {
                    assertEquals(4, ask.choices.size, "$where: four choices")
                    assertEquals(ask.choices.size, ask.pictures.size, "$where: a picture per choice")
                    ask.pictures.forEachIndexed { index, picture ->
                        assertEquals(emptyList(), picture.problems(), "$where picture ${index + 1}")
                        assertEquals(null, picture.arrow, "$where picture ${index + 1}: an arrow belongs on a scene")
                    }
                } else {
                    assertEquals(3, ask.choices.size, "$where: three spoken choices")
                    assertTrue(ask.pictures.isEmpty(), "$where: a scene's choices are heard, not pictured")
                    assertTrue(item.voice == "M" || item.voice == "F", "$where: who says the choices")
                    val scene = assertNotNull(item.scene, "$where: a scene")
                    assertEquals(emptyList(), scene.problems(), "$where scene")
                    val arrow = assertNotNull(scene.arrow, "$where: an arrow at the speaker")
                    assertTrue(scene.parts[arrow].kind in PictureKinds.people, "$where: the arrow points at a person")
                }
                // Asked as a question, the pictures come along.
                val question = item.toQuestions().single()
                if (type == ListeningType.Task) assertEquals(ask.pictures, question.choicePictures, "$where: choice pictures")
                else assertEquals(item.scene, question.scene, "$where: scene")
            }
        }
    }

    @Test
    fun theN5ToN3PapersHavePictureQuestions() {
        listOf("n5", "n4", "n3").forEach { level ->
            val pictured = items(level).filter { it.hasPictures }
            assertTrue(pictured.count { it.type == ListeningType.Task.key } >= 8, "$level: picture tasks")
            assertTrue(pictured.count { it.type == ListeningType.Utterance.key } >= 6, "$level: scenes")
        }
    }
}
