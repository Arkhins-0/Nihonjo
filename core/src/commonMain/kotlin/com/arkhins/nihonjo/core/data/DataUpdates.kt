package com.arkhins.nihonjo.core.data

import com.arkhins.nihonjo.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/**
 * Study data comes in `data-vN` releases of the Nihonjo repository (scripts/data/build_data.py): a
 * `data.json` and one zip per category, each zip holding `<category>.sql` (one SQLite file) and a
 * `manifest.json`. The app is built with the latest release's data; when a newer one is out, the app
 * asks to download it before going on (it can go on with what it has while offline).
 */
object DataCategories {
    const val Dictionary = "dictionary"
    const val Course = "course"
    const val Audio = "audio"
    const val Pictures = "pictures"

    val all = listOf(Dictionary, Course, Audio, Pictures)

    /** The table layout of each category this app reads. A release with another one is not used. */
    val schemas: Map<String, Int> = mapOf(
        Dictionary to BuildConfig.appDataSchemaVersion,
        Course to 1,
        Audio to 1,
        Pictures to 1
    )

    /** The version of each category built into this app (0: none built in). */
    val bundled: Map<String, Int> = mapOf(
        Dictionary to BuildConfig.appDataDatabaseVersion,
        Course to BuildConfig.bundledCourseDataVersion,
        Audio to BuildConfig.bundledAudioDataVersion,
        Pictures to BuildConfig.bundledPicturesDataVersion
    )

    /** How a category is called on screen. */
    fun label(category: String): String = when (category) {
        Dictionary -> "dictionary"
        Course -> "lessons"
        Audio -> "voice"
        Pictures -> "kanji pictures"
        else -> category
    }
}

/** data.json of a `data-vN` release. */
@Serializable
data class DataRelease(
    /** The N of `data-vN`. */
    val version: Int = 0,
    val notes: String = "",
    val categories: Map<String, DataReleaseCategory> = emptyMap()
)

@Serializable
data class DataReleaseCategory(
    val version: Int = 0,
    val schema: Int = 0,
    /** The zip's file name, such as dictionary.zip. */
    val file: String = "",
    /** The release holding this version of the zip (an unchanged category stays in an older one). */
    val tag: String = "",
    val size: Long = 0,
    val sha256: String = "",
    val minAppVersionCode: Long = 0
)

/** manifest.json inside a category's zip. */
@Serializable
data class DataCategoryManifest(
    val category: String = "",
    val version: Int = 0,
    val schema: Int = 0,
    val minAppVersionCode: Long = 0,
    val sqlSha256: String = "",
    val sqlSize: Long = 0,
    val notes: String = "",
    /** Items gone since the last release, by kind ("kanji", "word", "grammar"…). */
    val removed: Map<String, List<String>> = emptyMap(),
    /** Items with a new id, by kind: old id to new id. */
    val renames: Map<String, Map<String, String>> = emptyMap()
)

/**
 * What a learner's own data needs after new study data is in: progress follows renamed items, and
 * decks drop removed ones (their progress is kept, unseen, in case they come back).
 */
@Serializable
data class DataFix(
    val removed: Map<String, List<String>> = emptyMap(),
    val renames: Map<String, Map<String, String>> = emptyMap()
)

sealed interface DataUpdateState {

    /** Nothing to do, or not checked yet. */
    data object Idle : DataUpdateState

    /** New study data is out: it has to be downloaded before going on. */
    data class Required(val release: Int, val bytes: Long, val categories: List<String>, val notes: String) :
        DataUpdateState

    data class Downloading(val release: Int, val progress: Float, val category: String) : DataUpdateState

    /** Downloaded and checked: a restart puts it in use. */
    data class Ready(val release: Int) : DataUpdateState

    /** The download failed (often no connection): try again, or go on with the data in the app. */
    data class Failed(val release: Int, val message: String) : DataUpdateState

    /** The new data needs a newer Nihonjo. */
    data class NeedsNewerApp(val release: Int) : DataUpdateState
}

interface DataUpdater {

    val state: StateFlow<DataUpdateState>

    /** Looks for a newer `data-vN` release; quiet when offline. */
    suspend fun check()

    /** Downloads and checks every category that changed, then waits for [restart]. */
    suspend fun download()

    /** Go on with the data the app has, until the next start. */
    fun continueOffline()

    /** Starts the app again so the new data is read from the beginning. */
    fun restart()

    /** Changes to the learner's data that new study data asked for, taken once. */
    suspend fun takePendingFixes(): List<DataFix>
}

/** Platforms that don't download study data (iOS and desktop for now): the built-in data only. */
object NoDataUpdater : DataUpdater {
    override val state: StateFlow<DataUpdateState> = MutableStateFlow(DataUpdateState.Idle)
    override suspend fun check() = Unit
    override suspend fun download() = Unit
    override fun continueOffline() = Unit
    override fun restart() = Unit
    override suspend fun takePendingFixes(): List<DataFix> = emptyList()
}
