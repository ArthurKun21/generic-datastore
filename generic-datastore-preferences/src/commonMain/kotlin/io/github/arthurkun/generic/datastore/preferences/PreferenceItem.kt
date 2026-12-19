package io.github.arthurkun.generic.datastore.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import io.github.arthurkun.generic.datastore.core.BasePreference
import io.github.arthurkun.generic.datastore.preferences.batch.PreferencesAccessor
import io.github.arthurkun.generic.datastore.preferences.utils.dataOrEmpty
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/** Single-key operations use the same snapshot conversions as batch reads and writes. */
internal abstract class PreferenceItem<T>(
    private val datastore: DataStore<Preferences>,
    private val key: String,
    override val defaultValue: T,
    private val ioDispatcher: CoroutineDispatcher,
) : BasePreference<T>, PreferencesAccessor<T> {

    init {
        require(key.isNotBlank()) { "Preference key cannot be blank." }
    }

    override fun key(): String = key

    override suspend fun get(): T = withContext(ioDispatcher) {
        readFrom(datastore.dataOrEmpty.first())
    }

    override suspend fun set(value: T) {
        withContext(ioDispatcher) {
            datastore.edit { writeInto(it, value) }
        }
    }

    override suspend fun update(transform: (T) -> T) {
        withContext(ioDispatcher) {
            datastore.edit { current -> writeInto(current, transform(readFrom(current))) }
        }
    }

    override suspend fun delete() {
        withContext(ioDispatcher) {
            datastore.edit { removeFrom(it) }
        }
    }

    // Nullable accessors remove the key when given their null default.
    override suspend fun resetToDefault(): Unit = set(defaultValue)

    override fun asFlow(): Flow<T> = datastore.dataOrEmpty.map { readFrom(it) }

    override fun stateIn(scope: CoroutineScope, started: SharingStarted): StateFlow<T> =
        asFlow().stateIn(scope, started, defaultValue)

    override fun getBlocking(): T = runBlocking { get() }

    override fun setBlocking(value: T): Unit = runBlocking { set(value) }
}
