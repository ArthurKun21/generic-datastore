package io.github.arthurkun.generic.datastore.preferences.optional.customSet

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.arthurkun.generic.datastore.preferences.PreferenceItem
import io.github.arthurkun.generic.datastore.preferences.utils.deserializeSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

internal sealed class NullableSetGenericPreferenceItem<T>(
    datastore: DataStore<Preferences>,
    key: String,
    private val serializer: (T) -> String,
    private val deserializer: (String) -> T,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PreferenceItem<Set<T>?>(datastore, key, null, ioDispatcher) {

    private val stringSetPrefKey = stringSetPreferencesKey(key)

    override fun readFrom(preferences: Preferences): Set<T>? =
        preferences[stringSetPrefKey]?.let { deserializeSet(it, deserializer) }

    override fun writeInto(mutablePreferences: MutablePreferences, value: Set<T>?) {
        if (value == null) {
            removeFrom(mutablePreferences)
        } else {
            mutablePreferences[stringSetPrefKey] = value.mapTo(mutableSetOf(), serializer)
        }
    }

    override fun removeFrom(mutablePreferences: MutablePreferences) {
        mutablePreferences.remove(stringSetPrefKey)
    }
}
