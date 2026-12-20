package com.arkhins.nihonjo.core.data

import android.database.sqlite.SQLiteDatabase
import com.arkhins.nihonjo.core.kanji.BookPictureEntry
import com.arkhins.nihonjo.core.kanji.BookPicturesIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The kanji pictures of a data release (data/pictures.sql, table kanji_picture), read in the shape of
 * KanjiBookPictures' pack: "index.json" lists each kanji's pictures in order, "db/<rowid>" is one image.
 */
object DownloadedPictures {

    private val json = Json { encodeDefaults = false }
    private val mutex = Mutex()
    private var database: SQLiteDatabase? = null

    /** A reader for KanjiBookPictures, or null when no pictures were downloaded. */
    fun reader(filesDir: File): (suspend (String) -> ByteArray?)? {
        val file = File(File(filesDir, "data"), "pictures.sql")
        if (!file.isFile) return null
        return { name -> withContext(Dispatchers.IO) { runCatching { read(file, name) }.getOrNull() } }
    }

    private suspend fun read(file: File, name: String): ByteArray? = mutex.withLock {
        val db = database ?: SQLiteDatabase.openDatabase(
            file.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        ).also { database = it }
        if (name == "index.json") {
            val kanji = linkedMapOf<String, MutableList<BookPictureEntry>>()
            db.rawQuery("SELECT rowid, kanji, source, story FROM kanji_picture ORDER BY kanji, position", null).use { cursor ->
                while (cursor.moveToNext()) {
                    kanji.getOrPut(cursor.getString(1)) { mutableListOf() } +=
                        BookPictureEntry(cursor.getString(2), "db/${cursor.getLong(0)}", cursor.getString(3))
                }
            }
            return@withLock json.encodeToString(BookPicturesIndex.serializer(), BookPicturesIndex(kanji)).encodeToByteArray()
        }
        val rowId = name.removePrefix("db/").toLongOrNull() ?: return@withLock null
        db.rawQuery("SELECT image FROM kanji_picture WHERE rowid = ?", arrayOf(rowId.toString())).use { cursor ->
            if (cursor.moveToFirst()) cursor.getBlob(0) else null
        }
    }
}
