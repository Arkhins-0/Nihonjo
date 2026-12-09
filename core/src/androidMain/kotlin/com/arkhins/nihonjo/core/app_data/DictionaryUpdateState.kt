package com.arkhins.nihonjo.core.app_data

import android.content.Context
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File

/**
 * What the dictionary updater knows between starts, shared by [AndroidDictionaryUpdater] (which
 * downloads and stages a new dictionary) and [AndroidAppDataDatabaseProvider] (which switches to it
 * at the next start). Writes are committed at once: a start may follow right after.
 */
internal class DictionaryUpdateState(context: Context) {

    private val prefs = context.getSharedPreferences("dictionary_update", Context.MODE_PRIVATE)

    /** Downloads in progress and the staged dictionary, in the app's private files. */
    val directory: File = File(context.filesDir, "dictionary")

    /** A downloaded and checked dictionary waiting for the next start. */
    val pendingFile: File get() = File(directory, "pending.sql")

    val lastCheckMillis: Long get() = prefs.getLong(KeyLastCheck, 0L)

    fun saveLastCheck(millis: Long) {
        prefs.edit().putLong(KeyLastCheck, millis).commit()
    }

    /** Download only on an unmetered network (Wi-Fi). On by default; Settings can allow mobile data. */
    val wifiOnly: Boolean get() = prefs.getBoolean(KeyWifiOnly, true)

    fun setWifiOnly(wifiOnly: Boolean) {
        prefs.edit().putBoolean(KeyWifiOnly, wifiOnly).commit()
    }

    /** Every downloaded dictionary switched to, newest first. */
    val history: List<DictionaryUpdateRecord>
        get() = prefs.getString(KeyHistory, null)
            ?.let { runCatching { historyJson.decodeFromString<List<DictionaryUpdateRecord>>(it) }.getOrNull() }
            ?: emptyList()

    val pendingVersion: Int get() = prefs.getInt(KeyPendingVersion, 0)
    val pendingSchema: Int get() = prefs.getInt(KeyPendingSchema, 0)
    val pendingNotes: String get() = prefs.getString(KeyPendingNotes, null) ?: ""

    fun setPending(version: Int, schema: Int, notes: String) {
        prefs.edit()
            .putInt(KeyPendingVersion, version)
            .putInt(KeyPendingSchema, schema)
            .putString(KeyPendingNotes, notes)
            .commit()
    }

    fun clearPending() {
        prefs.edit().remove(KeyPendingVersion).remove(KeyPendingSchema).remove(KeyPendingNotes).commit()
    }

    /** The downloaded dictionary in use; 0 while the built-in one is. */
    val activeVersion: Int get() = prefs.getInt(KeyActiveVersion, 0)
    val activeSchema: Int get() = prefs.getInt(KeyActiveSchema, 0)

    /** The download in use, when it is still newer than the built-in dictionary and fits this app. */
    val usableActiveVersion: Int?
        get() = activeVersion.takeIf {
            it > AppDataDatabaseVersion && activeSchema == AppDataSchemaVersion
        }

    /** The staged download, when the next start would switch to it. */
    val usablePendingVersion: Int?
        get() = pendingVersion.takeIf {
            it > AppDataDatabaseVersion && pendingSchema == AppDataSchemaVersion && pendingFile.isFile
        }

    /** Switched to a download this start: remembered until the app has told the user. */
    fun setActive(version: Int, schema: Int, notes: String) {
        val record = DictionaryUpdateRecord(version, notes, System.currentTimeMillis())
        val updated = (listOf(record) + history.filter { it.version != version }).take(MaxHistory)
        prefs.edit()
            .putString(KeyHistory, historyJson.encodeToString(updated))
            .putInt(KeyActiveVersion, version)
            .putInt(KeyActiveSchema, schema)
            .putInt(KeyAppliedVersion, version)
            .putString(KeyAppliedNotes, notes)
            .commit()
    }

    fun clearActive() {
        prefs.edit().remove(KeyActiveVersion).remove(KeyActiveSchema).commit()
    }

    /** The download switched to at this start, once. */
    fun takeApplied(): Pair<Int, String>? {
        val version = prefs.getInt(KeyAppliedVersion, 0)
        if (version == 0) return null
        val notes = prefs.getString(KeyAppliedNotes, null) ?: ""
        prefs.edit().remove(KeyAppliedVersion).remove(KeyAppliedNotes).commit()
        return version to notes
    }

    private companion object {
        const val KeyHistory = "history"
        const val MaxHistory = 20
        val historyJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        const val KeyLastCheck = "last_check_millis"
        const val KeyWifiOnly = "wifi_only"
        const val KeyPendingVersion = "pending_version"
        const val KeyPendingSchema = "pending_schema"
        const val KeyPendingNotes = "pending_notes"
        const val KeyActiveVersion = "active_version"
        const val KeyActiveSchema = "active_schema"
        const val KeyAppliedVersion = "applied_version"
        const val KeyAppliedNotes = "applied_notes"
    }

}
