package io.github.arthurkun.generic.datastore.preferences.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.arthurkun.generic.datastore.core.BasePreference
import kotlinx.serialization.json.Json

/**
 * Internal importer that restores [PreferencesBackup] snapshots into a Preferences DataStore.
 *
 * It decodes the library's typed backup model and writes supported primitive and string-set values
 * back to their matching preference keys.
 *
 * @property datastore The [DataStore] instance where the restored data will be written.
 */
internal class PreferenceBackupRestorer(private val datastore: DataStore<Preferences>) {

    companion object {
        private const val MAX_BACKUP_STRING_LENGTH = 10 * 1024 * 1024 // 10 MB
    }

    suspend fun importData(
        backup: PreferencesBackup,
        importPrivate: Boolean,
        importAppState: Boolean,
    ) {
        datastore.updateData { currentPreferences ->
            val mutablePreferences = currentPreferences.toMutablePreferences()

            for ((key, value) in backup.preferences) {
                if (!importPrivate && BasePreference.isPrivate(key)) continue
                if (!importAppState && BasePreference.isAppState(key)) continue

                when (value) {
                    is IntPreferenceValue -> mutablePreferences[intPreferencesKey(key)] = value.value
                    is LongPreferenceValue -> mutablePreferences[longPreferencesKey(key)] = value.value
                    is FloatPreferenceValue -> mutablePreferences[floatPreferencesKey(key)] = value.value
                    is DoublePreferenceValue -> mutablePreferences[doublePreferencesKey(key)] = value.value
                    is StringPreferenceValue -> mutablePreferences[stringPreferencesKey(key)] = value.value
                    is BooleanPreferenceValue -> mutablePreferences[booleanPreferencesKey(key)] = value.value
                    is StringSetPreferenceValue -> mutablePreferences[stringSetPreferencesKey(key)] = value.value
                }
            }

            mutablePreferences.toPreferences()
        }
    }

    suspend fun importDataAsString(
        backupString: String,
        importPrivate: Boolean,
        importAppState: Boolean,
        json: Json,
    ) {
        if (backupString.length > MAX_BACKUP_STRING_LENGTH) {
            throw BackupParsingException(
                "Backup string exceeds maximum allowed size of $MAX_BACKUP_STRING_LENGTH characters",
            )
        }

        val backup = try {
            json.decodeFromString<PreferencesBackup>(backupString)
        } catch (e: IllegalArgumentException) {
            throw BackupParsingException("Failed to parse backup string", e)
        }
        importData(
            backup = backup,
            importPrivate = importPrivate,
            importAppState = importAppState,
        )
    }
}
