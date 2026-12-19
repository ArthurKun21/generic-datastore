package io.github.arthurkun.generic.datastore.preferences.core

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import io.github.arthurkun.generic.datastore.preferences.PreferenceItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

internal sealed class GenericPreferenceItem<T>(
    datastore: DataStore<Preferences>,
    key: String,
    defaultValue: T,
    private val preferences: Preferences.Key<T>,
) : PreferenceItem<T>(datastore, key, defaultValue, Dispatchers.IO) {

    override fun readFrom(preferences: Preferences): T = preferences[this.preferences] ?: defaultValue

    override fun writeInto(mutablePreferences: MutablePreferences, value: T) {
        mutablePreferences[preferences] = value
    }

    override fun removeFrom(mutablePreferences: MutablePreferences) {
        mutablePreferences.remove(preferences)
    }
}
