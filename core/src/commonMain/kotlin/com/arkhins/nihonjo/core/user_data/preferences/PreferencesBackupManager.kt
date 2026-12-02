package com.arkhins.nihonjo.core.user_data.preferences

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import com.arkhins.nihonjo.core.suspended_property.InstantSuspendedPropertyType
import com.arkhins.nihonjo.core.suspended_property.StringSuspendedPropertyType
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.time.TimeUtils
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

interface PreferencesBackupManager {
    suspend fun exportPreferences(): JsonObject
    suspend fun importPreferences(jsonObject: JsonObject)
}

class DefaultPreferencesBackupManager(
    private val preferencesManager: PreferencesManager,
    private val backupPropertiesHolder: BackupPropertiesHolder,
    private val timeUtils: TimeUtils
) : PreferencesBackupManager {

    override suspend fun exportPreferences(): JsonObject {
        return backupPropertiesHolder.backupProperties
            .filter { it.isModified() }
            .mapNotNull { it.key to (it.backup() ?: return@mapNotNull null) }
            .toMap()
            .let { JsonObject(it) }
    }

    @OptIn(ExperimentalUuidApi::class)
    override suspend fun importPreferences(jsonObject: JsonObject) {
        val importedPropertiesMap = jsonObject.entries
            .associate { it.key to it.value }
            .toMutableMap()

        val dataId = importedPropertiesMap[LOCAL_DATA_ID_KEY]
            ?: StringSuspendedPropertyType.backup(Uuid.random().toHexDashString())


        val dataTimeStamp = importedPropertiesMap[LOCAL_DATA_TIMESTAMP_KEY]
            ?: InstantSuspendedPropertyType.backup(timeUtils.now())

        importedPropertiesMap.remove(LOCAL_DATA_ID_KEY)
        importedPropertiesMap.remove(LOCAL_DATA_TIMESTAMP_KEY)

        val keyToPropertyMap = backupPropertiesHolder.backupProperties.associateBy { it.key }

        keyToPropertyMap.forEach { (key, property) ->
            if (key == LOCAL_DATA_ID_KEY || key == LOCAL_DATA_TIMESTAMP_KEY) return@forEach
            val value = importedPropertiesMap[key]
            // A setting the backup doesn't have was at its default there: reset it here too.
            // Keeping this device's value meant, say, a course from this device stayed after
            // restoring a backup that never had one, pointing at decks that no longer exist.
            // Each setting restores on its own: one value this version can't read (a backup from
            // a newer app) falls back to its default instead of stopping the rest halfway.
            runCatching {
                if (value != null) property.restore(value.jsonPrimitive) else property.reset()
            }.onFailure {
                Logger.d("Couldn't restore setting [$key], using its default: $it")
                runCatching { property.reset() }
            }
        }
        preferencesManager.migrate()

        // Restoring data related values manually in the end to avoid overwriting them while
        // importing other properties
        keyToPropertyMap.getValue(LOCAL_DATA_ID_KEY).restore(dataId.jsonPrimitive)
        keyToPropertyMap.getValue(LOCAL_DATA_TIMESTAMP_KEY).restore(dataTimeStamp.jsonPrimitive)
    }

    companion object {
        private const val LOCAL_DATA_ID_KEY = "local_data_id"
        private const val LOCAL_DATA_TIMESTAMP_KEY = "local_data_timestamp"
    }

}