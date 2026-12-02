package com.arkhins.nihonjo.core

import app.cash.sqldelight.driver.native.NativeSqliteDriver
import co.touchlab.sqliter.DatabaseConfiguration
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.asSource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray
import com.arkhins.nihonjo.core.file.PlatformFile
import com.arkhins.nihonjo.core.user_data.database.DatabaseConnection
import com.arkhins.nihonjo.core.user_data.database.UserDataDatabaseContract
import com.arkhins.nihonjo.core.user_data.db.UserDataDatabase

class IosUserDataDatabasePlatformHandler(
    private val migrationProvider: UserDataDatabaseContract.MigrationProvider
) : UserDataDatabaseContract.PlatformHandler {

    companion object {
        private const val DB_NAME = "user_data.sqlite"
    }

    @OptIn(ExperimentalForeignApi::class)
    override suspend fun newConnection(): DatabaseConnection {
        val sqlDriver = NativeSqliteDriver(
            schema = UserDataDatabase.Schema,
            name = DB_NAME,
            onConfiguration = {
                it.copy(
                    extendedConfig = DatabaseConfiguration.Extended(
                        basePath = getPrivateAppDataDirPath()
                    )
                )
            },
            callbacks = migrationProvider()
        )

        return DatabaseConnection(
            sqlDriver = sqlDriver,
            UserDataDatabase(driver = sqlDriver)
        )
    }

    override fun getDatabaseAsFile(): PlatformFile {
        return PlatformFile(getPrivateAppDataDirPath() + "/" + DB_NAME)
    }

    override suspend fun deleteDatabaseFile() {
        listOf("", "-wal", "-shm", "-journal").forEach {
            SystemFileSystem.delete(Path(getPrivateAppDataDirPath() + "/" + DB_NAME + it), mustExist = false)
        }
    }

    override suspend fun replaceDatabaseFile(content: ByteReadChannel) {
        // Into a temporary file first, swapped in only once it is complete and looks like a
        // database, so a cut-off download or a damaged backup can't leave a broken database.
        val target = Path(getPrivateAppDataDirPath() + "/" + DB_NAME)
        val staged = Path(getPrivateAppDataDirPath() + "/" + DB_NAME + ".restore")
        try {
            SystemFileSystem.sink(staged).buffered().apply {
                transferFrom(content.asSource())
                flush()
                close()
            }
            val size = SystemFileSystem.metadataOrNull(staged)?.size ?: 0L
            val header = SystemFileSystem.source(staged).buffered().use { it.readByteArray(16) }
            check(size >= 512 && header.decodeToString() == "SQLite format 3\u0000") {
                "The backup's database is incomplete or damaged"
            }
            listOf("-wal", "-shm", "-journal").forEach {
                SystemFileSystem.delete(Path(target.toString() + it), mustExist = false)
            }
            SystemFileSystem.atomicMove(staged, target)
        } finally {
            SystemFileSystem.delete(staged, mustExist = false)
        }
    }

}
