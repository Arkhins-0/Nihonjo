import com.arkhins.nihonjo.core.course.GrammarFile
import com.arkhins.nihonjo.core.course.GrammarScene
import com.arkhins.nihonjo.core.course.GrammarSceneNames
import com.arkhins.nihonjo.core.course.GrammarScenesFile
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes.BuildScene
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes.sceneSpec
import java.io.File
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every grammar point has exactly one scene, a known one, acting out an example it has. */
class GrammarScenesTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val folder = File("src/commonMain/composeResources/files/course")

    @Test
    fun everyGrammarPointHasAKnownScene() {
        listOf("n5", "n4", "n3", "n2", "n1").forEach { level ->
            val points = json.decodeFromString<GrammarFile>(File(folder, "grammar_$level.json").readText()).points
            val scenes = json.decodeFromString<GrammarScenesFile>(File(folder, "grammar_scenes_$level.json").readText()).scenes
            assertEquals(points.map { it.id }, scenes.map { it.id }, "$level: scenes in the same order as the points")
            val byId = points.associateBy { it.id }
            scenes.forEach { scene ->
                assertTrue(scene.scene in GrammarSceneNames, "${scene.id}: unknown scene ${scene.scene}")
                val examples = byId.getValue(scene.id).examples.size
                assertTrue(scene.example in 0 until examples, "${scene.id}: example ${scene.example} of $examples")
            }
        }
    }

    @Test
    fun everySceneInTheDataIsDrawn() {
        GrammarSceneNames.filter { it != "build" }.forEach { name ->
            assertTrue(sceneSpec(GrammarScene(id = "test", scene = name)) !== BuildScene, "$name falls back to build")
        }
        listOf("n5", "n4", "n3", "n2", "n1").forEach { level ->
            val scenes = json.decodeFromString<GrammarScenesFile>(File(folder, "grammar_scenes_$level.json").readText()).scenes
            scenes.filter { it.scene != "build" }.forEach { scene ->
                assertTrue(sceneSpec(scene) !== BuildScene, "${scene.id}: ${scene.scene} has no drawing")
            }
        }
    }
}
