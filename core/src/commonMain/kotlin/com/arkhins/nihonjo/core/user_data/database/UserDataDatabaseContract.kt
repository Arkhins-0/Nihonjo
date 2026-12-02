package com.arkhins.nihonjo.core.user_data.database

import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.db.SqlDriver
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import com.arkhins.nihonjo.core.file.PlatformFile
import com.arkhins.nihonjo.core.userdata.db.UserDataQueries

interface UserDataDatabaseContract {

    interface TransactionScope {
        suspend fun <T> readTransaction(block: UserDataQueries.() -> T): T
        suspend fun <T> writeTransaction(block: UserDataQueries.() -> T): T
    }

    interface Manager : TransactionScope {
        val databaseChangeEvents: SharedFlow<Unit>
        suspend fun withDisconnectedDatabase(scope: suspend (info: UserDatabaseInfo) -> Unit)
        suspend fun replaceDatabase(byteReadChannel: ByteReadChannel)
        /** Deletes every deck, card and review on this device; an empty database replaces it. */
        suspend fun clearDatabase()
    }

    interface PlatformHandler {
        suspend fun newConnection(): DatabaseConnection
        fun getDatabaseAsFile(): PlatformFile
        suspend fun replaceDatabaseFile(content: ByteReadChannel)
        /** Removes the database file, so the next connection starts an empty one. */
        suspend fun deleteDatabaseFile()
    }

    interface Migration {
        val version: Long
        suspend fun execute(driver: SqlDriver)
    }

    interface MigrationProvider {
        operator fun invoke(): Array<AfterVersion>
    }

    interface MigrationObservable {
        val state: StateFlow<DatabaseMigrationState>
        fun updateState(updatedState: DatabaseMigrationState)
    }

}