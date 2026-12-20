import com.arkhins.nihonjo.core.kanji.KanjiPartNamesFile
import com.arkhins.nihonjo.core.kanji.KanjiPictures
import com.arkhins.nihonjo.core.kanji.KanjiPicturesFile
import com.arkhins.nihonjo.core.kanji.SceneColors
import java.io.File
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every bundled kanji picture can be read and drawn: its colours are known and its shapes have paths. */
class KanjiPicturesTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val folder = File("src/commonMain/composeResources/files/kanji")

    @Test
    fun picturesAreWellFormed() {
        val files = KanjiPictures.levelFiles.map { File(folder, it) }.filter { it.exists() }
        assertTrue(files.isNotEmpty(), "at least one level of pictures")
        files.forEach { file ->
            val pictures = json.decodeFromString<KanjiPicturesFile>(file.readText()).kanji
            pictures.forEach { (kanji, picture) ->
                assertTrue(picture.hint.isNotBlank() || picture.scene.isNotEmpty(), "${file.name} $kanji: a hint or a picture")
                picture.scene.forEach { shape ->
                    assertTrue(shape.c == SceneColors.Tint || shape.c in SceneColors.colors, "${file.name} $kanji: colour ${shape.c}")
                    assertTrue(shape.d.startsWith("M"), "${file.name} $kanji: a path that starts with M")
                    assertTrue(shape.w >= 0f, "${file.name} $kanji: a width")
                }
            }
        }
    }

    @Test
    fun partNamesAreRead() {
        val names = json.decodeFromString<KanjiPartNamesFile>(File(folder, KanjiPictures.PartsFile).readText()).parts
        assertTrue(names["亻"] == "person", "亻 is a person")
        assertTrue(names.values.none { it.isBlank() }, "no blank names")
    }
}
