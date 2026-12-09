package com.arkhins.nihonjo.core.app_data

import com.arkhins.nihonjo.BuildConfig
import kotlinx.serialization.Serializable

/**
 * The dictionary (kanji, words, sentences, strokes) can be updated without a new app: each
 * `dict-vN` pre-release on GitHub carries the built database, gzipped, and a [DictionaryManifest]
 * (`manifest.json`). `python dictionary/dictionary.py publish` makes them.
 *
 * The app downloads a newer one in the background, checks it and switches to it at the next start;
 * the database in use is never replaced while open. Only the read-only dictionary changes: decks,
 * reviews and notes live in the user database.
 */

/** The table layout the app's queries expect (AppAssets.kt). A download with another one is not used. */
const val AppDataSchemaVersion: Int = BuildConfig.appDataSchemaVersion

/** manifest.json of a `dict-vN` release. */
@Serializable
data class DictionaryManifest(
    /** The dictionary's version: the N of `dict-vN` and the database's user_version. */
    val version: Int,
    /** Its table layout; only an app with the same [AppDataSchemaVersion] uses it. */
    val schema: Int,
    val minAppVersionCode: Long = 0,
    /** The gzipped database in the same release. */
    val file: String,
    /** sha256 (hex) and size in bytes of [file]. */
    val sha256: String,
    val size: Long,
    /** sha256 and size of the database once unpacked; checked when present. */
    val databaseSha256: String = "",
    val databaseSize: Long = 0,
    /** A line about what changed. */
    val notes: String = ""
)

/** A downloaded dictionary this device switched to, for the Changes sheet. */
@Serializable
data class DictionaryUpdateRecord(
    val version: Int,
    val notes: String,
    /** When the app started using it, in epoch milliseconds. */
    val appliedAt: Long
)

interface DictionaryUpdater {

    /** False where the built-in dictionary is always used: the setting is hidden there. */
    val canUpdate: Boolean get() = true

    /** Downloads also on mobile data; off by default, so only Wi-Fi is used. */
    suspend fun allowsMobileData(): Boolean
    suspend fun setAllowMobileData(allowed: Boolean)

    /** The downloaded dictionaries used so far, newest first. */
    suspend fun history(): List<DictionaryUpdateRecord>

    /** With [force] false, at most once a day, and only on Wi-Fi unless the user allowed mobile data. */
    suspend fun check(force: Boolean): DictionaryUpdateResult

    /** The downloaded dictionary this start switched to, once; null when nothing changed. */
    suspend fun takeAppliedUpdate(): DictionaryUpdateResult.Applied?

}

/** For platforms that keep the built-in dictionary (desktop and iOS for now). */
object NoDictionaryUpdater : DictionaryUpdater {
    override val canUpdate: Boolean = false
    override suspend fun allowsMobileData(): Boolean = false
    override suspend fun setAllowMobileData(allowed: Boolean) = Unit
    override suspend fun history(): List<DictionaryUpdateRecord> = emptyList()
    override suspend fun check(force: Boolean): DictionaryUpdateResult = DictionaryUpdateResult.Skipped
    override suspend fun takeAppliedUpdate(): DictionaryUpdateResult.Applied? = null
}

sealed interface DictionaryUpdateResult {

    data object UpToDate : DictionaryUpdateResult

    /** Checked a short while ago, or not on Wi-Fi: not checked now. */
    data object Skipped : DictionaryUpdateResult

    /** Downloaded and checked; used from the next start. */
    data class Downloaded(val version: Int, val notes: String) : DictionaryUpdateResult

    /** This start switched to a downloaded dictionary. */
    data class Applied(val version: Int, val notes: String) : DictionaryUpdateResult

    /** The newest dictionary needs a newer app (another table layout or a higher app version). */
    data object NeedsNewerApp : DictionaryUpdateResult

    data object Failed : DictionaryUpdateResult
}

fun DictionaryUpdateResult.Applied.message(): String =
    if (notes.isBlank()) "Dictionary updated." else "Dictionary updated: $notes"
