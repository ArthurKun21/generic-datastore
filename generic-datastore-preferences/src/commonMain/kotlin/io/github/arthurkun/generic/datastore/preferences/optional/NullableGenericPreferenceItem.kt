package io.github.arthurkun.generic.datastore.preferences.optional

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import io.github.arthurkun.generic.datastore.preferences.PreferenceItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

internal sealed class NullableGenericPreferenceItem<T : Any>(
    datastore: DataStore<Preferences>,
    key: String,
    private val preferences: Preferences.Key<T>,
) : PreferenceItem<T?>(datastore, key, null, Dispatchers.IO) {

    override fun readFrom(preferences: Preferences): T? = preferences[this.preferences]

    override fun writeInto(mutablePreferences: MutablePreferences, value: T?) {
        if (value == null) removeFrom(mutablePreferences) else mutablePreferences[preferences] = value
    }

    override fun removeFrom(mutablePreferences: MutablePreferences) {
        mutablePreferences.remove(preferences)
    }
}
