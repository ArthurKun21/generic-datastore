package io.github.arthurkun.generic.datastore.preferences.core.customSet

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.arthurkun.generic.datastore.preferences.PreferenceItem
import io.github.arthurkun.generic.datastore.preferences.utils.deserializeSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

internal sealed class CustomSetGenericPreferenceItem<T>(
    datastore: DataStore<Preferences>,
    key: String,
    defaultValue: Set<T>,
    private val serializer: (T) -> String,
    private val deserializer: (String) -> T,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PreferenceItem<Set<T>>(datastore, key, defaultValue, ioDispatcher) {

    private val stringSetPrefKey = stringSetPreferencesKey(key)

    override fun readFrom(preferences: Preferences): Set<T> =
        preferences[stringSetPrefKey]?.let { deserializeSet(it, deserializer) } ?: defaultValue

    override fun writeInto(mutablePreferences: MutablePreferences, value: Set<T>) {
        mutablePreferences[stringSetPrefKey] = value.mapTo(mutableSetOf(), serializer)
    }

    override fun removeFrom(mutablePreferences: MutablePreferences) {
        mutablePreferences.remove(stringSetPrefKey)
    }
}
