package com.arkhins.nihonjo.core.app_data

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.CustomVersionSqlSchema
import com.arkhins.nihonjo.core.app_data.db.AppDataDatabase
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.readUserVersion
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

private const val AppDataDatabaseName = "kanji_data"

class AndroidAppDataDatabaseProvider(
    private val context: Context
) : AppDataDatabaseProvider {

    private val coroutineScope = CoroutineScope(context = Dispatchers.IO)

    override fun provideAsync(): Deferred<AppDataDatabase> = coroutineScope.async {
        val updates = DictionaryUpdateState(context)
        runCatching { switchToPendingDownload(updates) }
            .onFailure { Logger.d("staged dictionary not used: ${it.message}") }

        // A downloaded dictionary (dict-vN release) newer than the built-in one, made for this app.
        val downloadedVersion = updates.usableActiveVersion
        if (downloadedVersion != null) {
            val database = runCatching { getExistingDatabaseIfUpdated(downloadedVersion.toLong()) }
                .onFailure { Logger.d("downloaded dictionary failed to open: ${it.message}") }
                .getOrNull()
            if (database != null) return@async database
            Logger.d("downloaded dictionary v$downloadedVersion not usable, back to the built-in one")
        }
        // The built-in dictionary: it replaces any older or unusable download below.
        if (updates.activeVersion != 0) updates.clearActive()

        runCatching { getExistingDatabaseIfUpdated(AppDataDatabaseVersion) }
            .onFailure { Logger.d("dictionary failed to open: ${it.message}") }
            .getOrNull()
            ?: createNewDatabaseFromResources()
    }

    /**
     * A dictionary the updater downloaded and checked last time takes the old copy's place now,
     * before anything opens it. One that doesn't fit this app (older than the built-in one, or
     * another table layout) is deleted.
     */
    private fun switchToPendingDownload(updates: DictionaryUpdateState) {
        val pending = updates.pendingFile
        val version = updates.usablePendingVersion
        if (version == null) {
            if (pending.exists()) pending.delete()
            if (updates.pendingVersion != 0) updates.clearPending()
            return
        }
        val schema = updates.pendingSchema
        val notes = updates.pendingNotes
        context.deleteDatabase(AppDataDatabaseName)
        val dbFile = context.getDatabasePath(AppDataDatabaseName)
        dbFile.parentFile?.mkdirs()
        if (!pending.renameTo(dbFile)) {
            Files.copy(pending.toPath(), dbFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            pending.delete()
        }
        updates.clearPending()
        updates.setActive(version, schema, notes)
        Logger.d("switched to downloaded dictionary v$version")
    }

    private suspend fun getExistingDatabaseIfUpdated(expectedVersion: Long): AppDataDatabase? {
        val dbFile = context.getDatabasePath(AppDataDatabaseName)
        if (!dbFile.exists()) return null

        val result = createDriver(dbFile, expectedVersion)

        if (result.wasUpgraded) {
            Logger.d("Database is outdated")
            result.driver.close()
            return null
        }

        return AppDataDatabase(result.driver)
    }

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun createNewDatabaseFromResources(): AppDataDatabase {
        val isDeleted = context.deleteDatabase(AppDataDatabaseName)
        Logger.d("isDeleted[$isDeleted]")

        val databaseResourcePath = Res.getUri("files/$AppDataDatabaseResourceName")
            .removePrefix("file:///android_asset/")
        Logger.d("databaseResourcePath[$databaseResourcePath]")

        val input = context.assets.open(databaseResourcePath)
        val dbFile = context.getDatabasePath(AppDataDatabaseName)
        val path = dbFile.toPath()
        withContext(Dispatchers.IO) { Files.copy(input, path, StandardCopyOption.REPLACE_EXISTING) }

        val result = createDriver(dbFile, AppDataDatabaseVersion)
        return AppDataDatabase(result.driver)
    }

    private data class DriverCreationResult(
        val driver: AndroidSqliteDriver,
        val wasUpgraded: Boolean
    )

    /** Opens [dbFile]; wasUpgraded tells its user_version is not [expectedVersion] (then it is replaced). */
    private suspend fun createDriver(dbFile: File, expectedVersion: Long): DriverCreationResult {
        val schema = CustomVersionSqlSchema(expectedVersion, AppDataDatabase.Schema)
        var wasUpgraded = false
        val onDatabaseOpen = CompletableDeferred<Unit>()
        val driver = AndroidSqliteDriver(
            schema = schema,
            context = context,
            name = dbFile.name,
            callback = object : AndroidSqliteDriver.Callback(schema) {
                override fun onUpgrade(
                    db: SupportSQLiteDatabase,
                    oldVersion: Int,
                    newVersion: Int
                ) {
                    super.onUpgrade(db, oldVersion, newVersion)
                    Logger.d("oldVersion[$oldVersion] newVersion[$newVersion]")
                    wasUpgraded = true
                }

                // The copy on the device carries a higher version than the bundled dictionary
                // (the numbering was reset during development). Android's default is to throw,
                // which crashed the app whenever dictionary data was needed. Any difference
                // means the same thing here: throw the old copy away and take the bundled one.
                override fun onDowngrade(
                    db: SupportSQLiteDatabase,
                    oldVersion: Int,
                    newVersion: Int
                ) {
                    Logger.d("downgrade oldVersion[$oldVersion] newVersion[$newVersion]")
                    wasUpgraded = true
                }

                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    Logger.logMethod()
                    onDatabaseOpen.complete(Unit)
                }
            },
        )
        Logger.d("driver created")
        val version = driver.readUserVersion() // To trigger onOpen callback
        onDatabaseOpen.await()
        Logger.d("driver ready version[$version] wasUpgraded[$wasUpgraded]")
        return DriverCreationResult(driver, wasUpgraded)
    }
}