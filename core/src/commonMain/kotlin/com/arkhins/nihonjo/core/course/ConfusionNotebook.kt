package com.arkhins.nihonjo.core.course

import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable

/**
 * One mix-up: [picked] was chosen where [answer] belonged, in a question on grammar point
 * [pointId]. The same mix-up again adds to [count] and keeps the newest sentence and reasons.
 */
@Serializable
data class Confusion(
    val pointId: String,
    val levelNumber: Int,
    val picked: String,
    val answer: String,
    val sentence: String,
    /** Why [picked] doesn't fit there. */
    val reason: String? = null,
    /** Why [answer] does. */
    val why: String? = null,
    val count: Int = 1,
    val lastAt: Long = 0
) {
    val key: String get() = "$pointId|$picked|$answer"
}

@Serializable
data class ConfusionNotes(val entries: List<Confusion> = emptyList())

/**
 * The confusion notebook: the wrong choices the learner picks in grammar questions, with their
 * reasons. Mix-ups that keep coming back rise to the top and can be drilled.
 */
class ConfusionNotebook(
    private val appPreferences: PreferencesContract.AppPreferences
) {

    private val changes = MutableStateFlow(0)
    val changesFlow: Flow<Int> = changes

    /** Most repeated first, then the latest. */
    suspend fun entries(): List<Confusion> =
        appPreferences.confusionNotes.get().entries
            .sortedWith(compareByDescending<Confusion> { it.count }.thenByDescending { it.lastAt })

    suspend fun record(
        pointId: String,
        level: JlptLevel,
        picked: String,
        answer: String,
        sentence: String,
        reason: String?,
        why: String?
    ) {
        if (picked == answer || picked.isBlank()) return
        val now = Clock.System.now().toEpochMilliseconds()
        val fresh = Confusion(pointId, level.number, picked, answer, sentence, reason, why, 1, now)
        val old = appPreferences.confusionNotes.get().entries
        val existing = old.firstOrNull { it.key == fresh.key }
        val updated = if (existing == null) fresh else fresh.copy(count = existing.count + 1)
        val kept = (listOf(updated) + old.filter { it.key != fresh.key })
            .sortedByDescending { it.lastAt }
            .take(MaxEntries)
        appPreferences.confusionNotes.set(ConfusionNotes(kept))
        changes.value++
    }

    /** Forgets a mix-up the learner has sorted out. */
    suspend fun remove(key: String) {
        val old = appPreferences.confusionNotes.get().entries
        appPreferences.confusionNotes.set(ConfusionNotes(old.filter { it.key != key }))
        changes.value++
    }

    private companion object {
        const val MaxEntries = 150
    }
}
