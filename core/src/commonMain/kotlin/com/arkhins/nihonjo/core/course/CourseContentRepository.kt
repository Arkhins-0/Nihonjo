package com.arkhins.nihonjo.core.course

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.listening.ListeningItem
import com.arkhins.nihonjo.core.listening.ListeningItemsFile
import com.arkhins.nihonjo.core.listening.ListeningSounds
import com.arkhins.nihonjo.core.logger.Logger

/** The grammar points and reading passages bundled with the app, read once and kept. */
class CourseContentRepository {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val grammarCache = mutableMapOf<JlptLevel, List<GrammarPoint>>()
    private val readingCache = mutableMapOf<JlptLevel, List<ReadingPassage>>()

    suspend fun grammar(level: JlptLevel): List<GrammarPoint> = mutex.withLock {
        if (grammarCache.isEmpty()) {
            // Lists disagree on where some patterns belong; teach each one once, at its easiest level.
            val seen = mutableSetOf<String>()
            JlptLevel.entries.forEach { jlpt ->
                val points = loadFile<GrammarFile>("grammar_${jlpt.fileSuffix}.json")?.points ?: emptyList()
                val scenes = loadFile<GrammarScenesFile>("grammar_scenes_${jlpt.fileSuffix}.json")
                    ?.scenes?.associateBy { it.id } ?: emptyMap()
                val lessons = loadFile<GrammarLessonsFile>("lessons_${jlpt.fileSuffix}.json")
                    ?.lessons?.associate { it.id to it.pages } ?: emptyMap()
                grammarCache[jlpt] = points.filter { seen.add(patternKey(it.pattern)) }.map { point ->
                    point.copy(scene = scenes[point.id] ?: point.scene, lesson = lessons[point.id] ?: point.lesson)
                }
            }
        }
        grammarCache[level] ?: emptyList()
    }

    suspend fun reading(level: JlptLevel): List<ReadingPassage> = mutex.withLock {
        readingCache.getOrPut(level) {
            loadFile<ReadingFile>("reading_${level.fileSuffix}.json")?.passages ?: emptyList()
        }
    }

    private var lookalikesCache: List<LookalikeGroup>? = null

    /** Grammar look-alikes: patterns that get mixed up, each group with a which-one drill. */
    suspend fun lookalikes(): List<LookalikeGroup> = mutex.withLock {
        lookalikesCache ?: (loadFile<LookalikesFile>("lookalikes.json")?.groups ?: emptyList()).also { lookalikesCache = it }
    }

    private var soundsCache: ListeningSounds? = null

    private val listeningCache = mutableMapOf<JlptLevel, List<ListeningItem>>()

    /** The JLPT-style listening items of [level]; empty when none are bundled for it. */
    suspend fun listeningItems(level: JlptLevel): List<ListeningItem> = mutex.withLock {
        listeningCache.getOrPut(level) {
            loadFile<ListeningItemsFile>("listening_${level.fileSuffix}.json")?.items ?: emptyList()
        }
    }

    /** The long/short word sets and casual-speech sentences of the listening sound drills. */
    suspend fun listeningSounds(): ListeningSounds = mutex.withLock {
        soundsCache ?: (loadFile<ListeningSounds>("listening_sounds.json") ?: ListeningSounds()).also { soundsCache = it }
    }

    suspend fun findGrammar(id: String): Pair<JlptLevel, GrammarPoint>? {
        val level = levelOfId(id) ?: return null
        return grammar(level).find { it.id == id }?.let { level to it }
    }

    suspend fun findReading(id: String): Pair<JlptLevel, ReadingPassage>? {
        val level = levelOfId(id) ?: return null
        return reading(level).find { it.id == id }?.let { level to it }
    }

    /** Content ids start with the level: n3-… */
    fun levelOfId(id: String): JlptLevel? =
        id.getOrNull(1)?.digitToIntOrNull()?.let { n -> JlptLevel.entries.find { it.number == n } }

    @OptIn(ExperimentalResourceApi::class)
    private suspend inline fun <reified T> loadFile(name: String): T? = runCatching {
        val bytes = Res.readBytes("files/course/$name")
        json.decodeFromString<T>(bytes.decodeToString())
    }.onFailure { Logger.d("course file $name not loaded: ${it.message}") }.getOrNull()

    private fun patternKey(pattern: String): String = stripFuriganaMarkup(pattern)
        .filterNot { it == '〜' || it == '~' || it.isWhitespace() }

}
