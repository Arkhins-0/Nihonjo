package com.arkhins.nihonjo.core.course

import com.arkhins.nihonjo.core.listening.ListeningGuideFile
import com.arkhins.nihonjo.core.listening.ListeningGuide
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.listening.ListeningItem
import com.arkhins.nihonjo.core.listening.ListeningItemsFile
import com.arkhins.nihonjo.core.listening.ListeningSounds
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.content.ContentFileStore
import com.arkhins.nihonjo.core.content.ContentManifest
import com.arkhins.nihonjo.core.content.ContentState
import com.arkhins.nihonjo.core.content.NoContentFileStore
import com.arkhins.nihonjo.core.data.DataCategories
import com.arkhins.nihonjo.core.kanji.KanjiPictures

/**
 * The grammar points, lessons, reading passages and listening items, read once and kept. Each
 * file is the one built into the app, or a newer one downloaded from a content release
 * (core/content) when there is one and it can be read.
 */
class CourseContentRepository(
    private val store: ContentFileStore = NoContentFileStore
) {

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

    private val examVocabCache = mutableMapOf<JlptLevel, com.arkhins.nihonjo.core.exam.ExamVocabFile>()

    /** The exam's written vocabulary questions: words in context, paraphrase and usage. */
    suspend fun examVocab(level: JlptLevel): com.arkhins.nihonjo.core.exam.ExamVocabFile = mutex.withLock {
        examVocabCache.getOrPut(level) {
            loadFile<com.arkhins.nihonjo.core.exam.ExamVocabFile>("exam_vocab_${level.fileSuffix}.json")
                ?: com.arkhins.nihonjo.core.exam.ExamVocabFile()
        }
    }

    private val textGrammarCache = mutableMapOf<JlptLevel, List<ReadingPassage>>()

    /** 文章の文法: short texts with numbered blanks, in the reading passages' shape. */
    suspend fun textGrammar(level: JlptLevel): List<ReadingPassage> = mutex.withLock {
        textGrammarCache.getOrPut(level) {
            loadFile<ReadingFile>("text_grammar_${level.fileSuffix}.json")?.passages ?: emptyList()
        }
    }

    private var lookalikesCache: List<LookalikeGroup>? = null

    /** Grammar look-alikes: patterns that get mixed up, each group with a which-one drill. */
    suspend fun lookalikes(): List<LookalikeGroup> = mutex.withLock {
        lookalikesCache ?: (loadFile<LookalikesFile>("lookalikes.json")?.groups ?: emptyList()).also { lookalikesCache = it }
    }

    private var numbersCache: List<NumberSet>? = null

    /** The counters, dates and times of the numbers drill. */
    suspend fun numberSets(): List<NumberSet> = mutex.withLock {
        numbersCache ?: (loadFile<NumbersFile>("numbers.json")?.sets ?: emptyList()).also { numbersCache = it }
    }

    private var pitchCache: Map<String, List<Int>>? = null

    /** Pitch accents of the deck words, "kanji|kana" to the accents ([PitchAccent]). */
    suspend fun pitchAccents(): Map<String, List<Int>> = mutex.withLock {
        pitchCache ?: (loadFile<PitchAccentsFile>("pitch_accents.json")?.words ?: emptyMap()).also { pitchCache = it }
    }

    private var soundsCache: ListeningSounds? = null

    private val listeningCache = mutableMapOf<JlptLevel, List<ListeningItem>>()

    /** The JLPT-style listening items of [level]; empty when none are bundled for it. */
    suspend fun listeningItems(level: JlptLevel): List<ListeningItem> = mutex.withLock {
        loadListeningGuide()
        listeningCache.getOrPut(level) {
            loadFile<ListeningItemsFile>("listening_${level.fileSuffix}.json")?.items ?: emptyList()
        }
    }

    private var kanjiOrderLoaded = false

    /** The kanji teaching order, read once and put in [CourseKanjiOrder.current] for everything that sorts kanji. */
    suspend fun kanjiOrder(): KanjiOrder = mutex.withLock {
        if (!kanjiOrderLoaded) {
            loadFile<KanjiOrderFile>("kanji_order.json")?.let { CourseKanjiOrder.current = KanjiOrder.of(it) }
            kanjiOrderLoaded = true
        }
        CourseKanjiOrder.current
    }

    private var guideLoaded = false

    /** How each listening type goes and the skills' names: set into [ListeningGuide] for the screens. */
    private suspend fun loadListeningGuide() {
        if (guideLoaded) return
        loadFile<ListeningGuideFile>("listening_guide.json")?.let { ListeningGuide.file = it }
        guideLoaded = true
    }

    /** The long/short word sets and casual-speech sentences of the listening sound drills. */
    suspend fun listeningSounds(): ListeningSounds = mutex.withLock {
        loadListeningGuide()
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

    private suspend inline fun <reified T> loadFile(name: String): T? {
        val downloaded = downloadedText(name)
        if (downloaded != null) {
            try {
                return json.decodeFromString<T>(downloaded)
            } catch (e: Exception) {
                Logger.d("downloaded $name can't be read, using the built-in one: ${e.message}")
            }
        }
        return runCatching { json.decodeFromString<T>(bundledText(name)) }
            .onFailure { Logger.d("course file $name not loaded: ${it.message}") }
            .getOrNull()
    }

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun bundledText(name: String): String = Res.readBytes("files/course/$name").decodeToString()

    init {
        // The kanji pictures' own files (files/kanji) come with the course data too.
        KanjiPictures.downloaded = { name -> dataText("kanji/$name") }
    }

    /** A file of the downloaded course data (data-vN), when it is newer than the built-in files. */
    private suspend fun dataText(path: String): String? {
        if (contentState().dataCourseVersion <= DataCategories.bundled.getValue(DataCategories.Course)) return null
        return store.read("$DataFolder/$path")
    }

    /** Puts the course data of a data-vN release in place of the built-in files ([files]: path to text). */
    suspend fun installCourseData(version: Int, files: Map<String, String>) {
        files.forEach { (path, text) -> store.write("$DataFolder/$path", text) }
        saveContentState(contentState().copy(dataCourseVersion = version))
        clearCaches()
    }

    /** The downloaded copy of [name] when it is newer than the built-in one. */
    private suspend fun downloadedText(name: String): String? {
        dataText("course/$name")?.let { return it }
        val installed = contentState().installed[name] ?: return null
        val bundled = bundledManifest().files.find { it.name == name }?.version ?: 0
        if (installed <= bundled) return null
        return store.read(name)
    }

    private val stateMutex = Mutex()
    private var stateCache: ContentState? = null
    private var bundledManifestCache: ContentManifest? = null

    /** What has been downloaded from content releases. */
    suspend fun contentState(): ContentState = stateMutex.withLock {
        stateCache ?: (store.read(ContentStateFile)
            ?.let { runCatching { json.decodeFromString<ContentState>(it) }.getOrNull() }
            ?: ContentState()).also { stateCache = it }
    }

    suspend fun saveContentState(state: ContentState) = stateMutex.withLock {
        store.write(ContentStateFile, json.encodeToString(ContentState.serializer(), state))
        stateCache = state
    }

    /** The versions of the course files built into this app (files/course/manifest.json). */
    suspend fun bundledManifest(): ContentManifest = stateMutex.withLock {
        bundledManifestCache ?: (runCatching { json.decodeFromString<ContentManifest>(bundledText("manifest.json")) }
            .getOrNull() ?: ContentManifest()).also { bundledManifestCache = it }
    }

    /** New files were downloaded: read everything again on next use. */
    suspend fun clearCaches() = mutex.withLock {
        grammarCache.clear()
        readingCache.clear()
        examVocabCache.clear()
        textGrammarCache.clear()
        listeningCache.clear()
        lookalikesCache = null
        soundsCache = null
        numbersCache = null
        pitchCache = null
        guideLoaded = false
        kanjiOrderLoaded = false
    }

    private companion object {
        const val ContentStateFile = "state.json"
        const val DataFolder = "data"
    }

    private fun patternKey(pattern: String): String = stripFuriganaMarkup(pattern)
        .filterNot { it == '〜' || it == '~' || it.isWhitespace() }

}
