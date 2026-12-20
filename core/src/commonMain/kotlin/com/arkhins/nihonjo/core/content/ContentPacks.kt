package com.arkhins.nihonjo.core.content

import kotlinx.serialization.Serializable

/**
 * Lessons, grammar, reading and listening content can be updated without a new app: each
 * `content-vN` pre-release on GitHub carries a [ContentManifest] (`manifest.json`) and the
 * course files that changed. The app downloads the files newer than its own and reads them
 * instead of the built-in ones. scripts/content/release_content.py makes the releases.
 */

/** Where downloaded course files are kept on the device. */
interface ContentFileStore {
    suspend fun read(name: String): String?
    suspend fun write(name: String, text: String)
}

/** For platforms that don't download course files (iOS for now): the built-in ones only. */
object NoContentFileStore : ContentFileStore {
    override suspend fun read(name: String): String? = null
    override suspend fun write(name: String, text: String) {}
}

/** A content release, or (files/course/manifest.json) the content built into the app. */
@Serializable
data class ContentManifest(
    /** The N of `content-vN`. */
    val version: Int = 0,
    /** Older apps can't read these files: they keep their own until updated. */
    val minAppVersionCode: Long = 0,
    /** A line about what changed, shown when the lessons update. */
    val notes: String = "",
    val files: List<ContentFileEntry> = emptyList()
)

@Serializable
data class ContentFileEntry(
    /** The file's name in files/course, such as lessons_n5.json. */
    val name: String,
    /** Goes up by one each time the file changes. */
    val version: Int,
    /** The release that holds this version of the file (a file unchanged since content-v2 stays there). */
    val tag: String = "",
    /** Ids of items (grammar points, passages…) added in this version. */
    val new: List<String> = emptyList(),
    /** Ids of items changed in this version. */
    val updated: List<String> = emptyList()
)

/** What has been downloaded, kept as state.json beside the files. */
@Serializable
data class ContentState(
    val packVersion: Int = 0,
    /** Version of each downloaded file. */
    val installed: Map<String, Int> = emptyMap(),
    /** Items shown with a New or Updated tag until opened. */
    val newIds: Set<String> = emptySet(),
    val updatedIds: Set<String> = emptySet(),
    val lastCheckMillis: Long = 0,
    /**
     * The course data (`course` of a data-vN release) downloaded into data/, read instead of the
     * built-in files when newer than them (0: none).
     */
    val dataCourseVersion: Int = 0
)

enum class ContentBadge(val label: String) { New("New"), Updated("Updated") }

sealed interface ContentUpdateResult {
    data object UpToDate : ContentUpdateResult

    /** Checked a short while ago; not checked again. */
    data object Skipped : ContentUpdateResult

    data class Updated(val files: Int, val newItems: Int, val updatedItems: Int, val notes: String) : ContentUpdateResult

    /** A content release needs a newer app. */
    data object NeedsNewerApp : ContentUpdateResult

    data object Failed : ContentUpdateResult
}

/** Only plain course file names, never a path or the app's own bookkeeping, are read from a manifest. */
internal fun isContentFileName(name: String): Boolean =
    Regex("^[a-z0-9_]+\\.json$").matches(name) && name != "state.json" && name != "manifest.json"

/** "New lessons: 3 new, 5 updated." with the release's own line after it. */
fun ContentUpdateResult.Updated.message(): String {
    val parts = buildList {
        if (newItems > 0) add("$newItems new")
        if (updatedItems > 0) add("$updatedItems updated")
    }
    val head = if (parts.isEmpty()) "Lessons updated." else "New lessons: ${parts.joinToString(", ")}."
    return if (notes.isBlank()) head else "$head $notes"
}
