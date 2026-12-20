package com.arkhins.nihonjo.core.user_data.database.sqldelight

import com.arkhins.nihonjo.core.srs.LetterPracticeType
import com.arkhins.nihonjo.core.user_data.database.LetterDeck
import com.arkhins.nihonjo.core.user_data.database.LetterPracticeRepository
import com.arkhins.nihonjo.core.user_data.database.ObservableUserDataRepository
import com.arkhins.nihonjo.core.user_data.database.UserDataDatabaseContract

class SqlDelightLetterPracticeRepository(
    databaseManager: UserDataDatabaseContract.Manager,
) : ObservableUserDataRepository(databaseManager), LetterPracticeRepository {

    override suspend fun createDeck(
        title: String,
        characters: List<String>,
    ) = writeTransaction {
        insertLetterDeck(name = title)

        val practiceId = getLastInsertRowId().executeAsOne()
        characters.forEach { insertOrIgnoreLetterDeckEntry(it.clean(), practiceId) }
    }

    override suspend fun createDeckAndMerge(
        title: String,
        deckIdToMerge: List<Long>,
    ) = writeTransaction {
        insertLetterDeck(name = title)
        val deckId = getLastInsertRowId().executeAsOne()

        migrateLetterDeckEntries(deckId, deckIdToMerge)
        migrateDeckForReviewHistory(
            deckId = deckId,
            deckIdToMigrate = deckIdToMerge,
            practiceTypes = LetterPracticeType.srsPracticeTypeValues
        )

        deleteLetterDecks(deckIdToMerge)
    }

    override suspend fun updateDeckPositions(
        deckIdToPositionMap: Map<Long, Int>,
    ) = writeTransaction {
        deckIdToPositionMap.forEach { (practiceId, position) ->
            updateLetterDeckPosition(position.toLong(), practiceId)
        }
    }

    override suspend fun deleteDeck(id: Long) = writeTransaction { deleteLetterDeck(id) }

    override suspend fun updateDeck(
        id: Long,
        title: String,
        charactersToAdd: List<String>,
        charactersToRemove: List<String>,
    ) = writeTransaction {
        updateLetterDeckTitle(title, id)
        charactersToAdd.forEach { insertOrIgnoreLetterDeckEntry(it.clean(), id) }
        charactersToRemove.forEach { deleteLetterDeckEntry(id, it) }
    }

    /** Whether decks saved with stray line breaks ("日\r") were cleaned since the app started. */
    private var repaired = false

    private suspend fun repairOnce() {
        if (repaired) return
        repaired = true
        writeTransaction { repairLetterDeckEntries() }
    }

    private fun String.clean() = trimEnd('\r', '\n')

    override suspend fun getDecks(): List<LetterDeck> = repairOnce().let { getDeckList() }

    private suspend fun getDeckList(): List<LetterDeck> = readTransaction {
        getAllLetterDecks().executeAsList().map {
            LetterDeck(it.id, it.name, it.position.toInt())
        }
    }

    override suspend fun getDeck(
        id: Long,
    ): LetterDeck = readTransaction {
        getLetterDeck(id).executeAsOne().run { LetterDeck(id, name, position.toInt()) }
    }

    override suspend fun getDeckCharacters(
        id: Long,
    ): List<String> = repairOnce().let {
        readTransaction { getEntriesForLetterDeck(id).executeAsList().map { it.character } }
    }

}

