package com.arkhins.nihonjo.core.data

import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.user_data.database.ObservableUserDataRepository
import com.arkhins.nihonjo.core.user_data.database.UserDataDatabaseContract

/**
 * Keeps a learner's progress right when new study data renames or removes items. Progress is kept by
 * id (a kanji's character, a word's id, a grammar point's id), so a renamed item's cards, reviews and
 * deck places move to the new id, and a removed one leaves the decks (its cards stay, unseen).
 */
class DataFixRepository(
    databaseManager: UserDataDatabaseContract.Manager
) : ObservableUserDataRepository(databaseManager) {

    suspend fun apply(fixes: List<DataFix>) {
        if (fixes.isEmpty()) return
        writeTransaction {
            fixes.forEach { fix ->
                fix.renames.forEach { (kind, renames) ->
                    renames.forEach { (old, new) ->
                        if (old == new || new.isBlank()) return@forEach
                        renameItemKey(newKey = new, oldKey = old)
                        if (kind == KindWord) {
                            val oldId = old.toLongOrNull()
                            val newId = new.toLongOrNull()
                            if (oldId != null && newId != null) renameWordInDecks(newId = newId, oldId = oldId)
                        }
                    }
                }
                fix.removed[KindKanji].orEmpty().forEach { removeLetterFromDecks(it) }
                fix.removed[KindWord].orEmpty().forEach { id -> id.toLongOrNull()?.let { removeWordFromDecks(it) } }
            }
        }
        Logger.d("study data fixes applied: ${fixes.size}")
    }

    private companion object {
        const val KindKanji = "kanji"
        const val KindWord = "word"
    }
}
