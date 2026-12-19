package io.github.arthurkun.generic.datastore.preferences.optional.custom

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import io.github.arthurkun.generic.datastore.preferences.PreferenceItem
import io.github.arthurkun.generic.datastore.preferences.utils.deserializeOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

internal sealed class NullableCustomGenericPreferenceItem<T : Any, S>(
    datastore: DataStore<Preferences>,
    key: String,
    private val preferences: Preferences.Key<S>,
    private val serializer: (T) -> S,
    private val deserializer: (S) -> T,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PreferenceItem<T?>(datastore, key, null, ioDispatcher) {

    override fun readFrom(preferences: Preferences): T? =
        preferences[this.preferences]?.let { deserializeOrNull(it, deserializer) }

    override fun writeInto(mutablePreferences: MutablePreferences, value: T?) {
        if (value == null) {
            removeFrom(mutablePreferences)
        } else {
            mutablePreferences[preferences] = serializer(value)
        }
    }

    override fun removeFrom(mutablePreferences: MutablePreferences) {
        mutablePreferences.remove(preferences)
    }
}
