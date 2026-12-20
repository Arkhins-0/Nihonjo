package com.arkhins.nihonjo.core.kanji

import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.logger.Logger
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi

/**
 * One shape of a kanji's picture, on the same 109 x 109 grid as the kanji's stroke data, so the
 * picture sits exactly under the strokes. [c] names a colour of [SceneColors]; [w] is the line
 * width for a drawn line, or 0 for a filled shape.
 */
@Serializable
data class SceneShape(val c: String, val d: String, val w: Float = 0f)

/** How a kanji is pictured when it's taught: a one-line hint, and a drawing for kanji that began as pictures. */
@Serializable
data class KanjiPicture(val hint: String = "", val scene: List<SceneShape> = emptyList())

@Serializable
data class KanjiPicturesFile(val kanji: Map<String, KanjiPicture> = emptyMap())

@Serializable
data class KanjiPartNamesFile(val parts: Map<String, String> = emptyMap())

/** The colours pictures are drawn in, as ARGB. "tint" is the lesson's own colour, filled in when drawn. */
object SceneColors {
    const val Tint = "tint"
    val colors: Map<String, Long> = mapOf(
        "sun" to 0xFFFFB020, "moon" to 0xFFB8A6F0, "leaf" to 0xFF3FAF6A, "leafDark" to 0xFF2B8A52,
        "brown" to 0xFF9A6A42, "wood" to 0xFFB07A4A, "woodDark" to 0xFF7A5232, "water" to 0xFF3C9EE8,
        "fire" to 0xFFFF6A2F, "flame" to 0xFFFFC24A, "cloud" to 0xFF9FB2C6, "rock" to 0xFF7F95B5,
        "rockDark" to 0xFF5F7596, "snow" to 0xFFE9F0F8, "ground" to 0xFF8A6A4A, "skin" to 0xFFE8A27C,
        "violet" to 0xFF8A5CF6, "rose" to 0xFFE8304F, "blue" to 0xFF1A8FE0, "dark" to 0xFF2A2230,
        "pale" to 0xFFF1E9EE, "paleDark" to 0xFFD8CCD3, "outline" to 0xFF8F7F88, "gold" to 0xFFF2B705,
        "goldDark" to 0xFFC98F00, "sky" to 0xFF6FB7FF, "blanket" to 0xFF4FC3F7, "steam" to 0xFFB4C2D0,
        "tongue" to 0xFFFF8FA3, "bird" to 0xFF5C9FD6, "hair" to 0xFF5A4636, "grain" to 0xFFC9A23A,
        "shell" to 0xFFF0C9A8, "fruit" to 0xFFFF8A3D, "stone" to 0xFF9A8F96
    )
}

/** The bundled kanji pictures and part names, read once. */
object KanjiPictures {

    val levelFiles = listOf("n5", "n4", "n3", "n2", "n1").map { "pictures_$it.json" }
    const val PartsFile = "parts.json"

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private var pictures: Map<String, KanjiPicture>? = null
    private var partNames: Map<String, String>? = null

    suspend fun picture(kanji: String): KanjiPicture? = loaded().first[kanji]

    /** A part's plain English name, such as "person" for 亻, or null where it has none. */
    suspend fun partNames(): Map<String, String> = loaded().second

    private suspend fun loaded(): Pair<Map<String, KanjiPicture>, Map<String, String>> = mutex.withLock {
        val p = pictures ?: buildMap {
            levelFiles.forEach { name ->
                read(name)?.let { text ->
                    runCatching { putAll(json.decodeFromString<KanjiPicturesFile>(text).kanji) }
                        .onFailure { Logger.d("kanji pictures $name not loaded: ${it.message}") }
                }
            }
        }.also { pictures = it }
        val n = partNames ?: (read(PartsFile)?.let { text ->
            runCatching { json.decodeFromString<KanjiPartNamesFile>(text).parts }.getOrNull()
        } ?: emptyMap()).also { partNames = it }
        p to n
    }

    /** Reads a file of the downloaded course data (data-vN) instead, when there is a newer one. */
    var downloaded: (suspend (String) -> String?)? = null

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun read(name: String): String? =
        downloaded?.invoke(name)
            ?: runCatching { Res.readBytes("files/kanji/$name").decodeToString() }.getOrNull()
}
