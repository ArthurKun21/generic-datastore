package io.github.arthurkun.generic.datastore.preferences.core.custom

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import io.github.arthurkun.generic.datastore.preferences.PreferenceItem
import io.github.arthurkun.generic.datastore.preferences.utils.deserializeOrDefault
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

/** Exposes [T] while keeping the native DataStore key and serialized value typed as [S]. */
internal sealed class CustomGenericPreferenceItem<T, S>(
    datastore: DataStore<Preferences>,
    key: String,
    defaultValue: T,
    private val preferences: Preferences.Key<S>,
    private val serializer: (T) -> S,
    private val deserializer: (S) -> T,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PreferenceItem<T>(datastore, key, defaultValue, ioDispatcher) {

    override fun readFrom(preferences: Preferences): T =
        deserializeOrDefault(preferences[this.preferences], defaultValue, deserializer)

    override fun writeInto(mutablePreferences: MutablePreferences, value: T) {
        mutablePreferences[preferences] = serializer(value)
    }

    override fun removeFrom(mutablePreferences: MutablePreferences) {
        mutablePreferences.remove(preferences)
    }
}
