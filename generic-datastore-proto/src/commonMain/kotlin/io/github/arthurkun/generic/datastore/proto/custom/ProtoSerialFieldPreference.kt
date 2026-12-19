package io.github.arthurkun.generic.datastore.proto.custom

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import io.github.arthurkun.generic.datastore.proto.ProtoPreference
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.reflect.KProperty

/** Reads and updates a field, or the entire message when the getter and updater are identities. */
internal class ProtoSerialFieldPreference<P, T>(
    private val datastore: DataStore<P>,
    private val key: String,
    override val defaultValue: T,
    private val getter: (P) -> T,
    private val updater: (P, T) -> P,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ProtoPreference<T> {

    init {
        require(key.isNotBlank()) {
            "Proto key cannot be blank."
        }
    }

    override fun key(): String = key

    override suspend fun get(): T = withContext(ioDispatcher) {
        asFlow().first()
    }

    override suspend fun set(value: T) {
        withContext(ioDispatcher) {
            datastore.updateData { current -> updater(current, value) }
        }
    }

    override suspend fun update(transform: (T) -> T) {
        withContext(ioDispatcher) {
            datastore.updateData { current ->
                val currentField = getter(current)
                updater(current, transform(currentField))
            }
        }
    }

    override suspend fun delete(): Unit = resetToDefault()

    override suspend fun resetToDefault(): Unit = set(defaultValue)

    override fun asFlow(): Flow<T> = datastore.data
        .catch { e ->
            when (e) {
                is CorruptionException -> throw e

                is IOException -> throw CorruptionException(
                    message = e.message ?: "Proto datastore read failed",
                    cause = e,
                )

                else -> throw e
            }
        }
        .map { getter(it) }
        .distinctUntilChanged()

    override fun stateIn(scope: CoroutineScope, started: SharingStarted): StateFlow<T> =
        asFlow().stateIn(scope, started, defaultValue)

    override fun getBlocking(): T = runBlocking { get() }

    override fun setBlocking(value: T): Unit = runBlocking { set(value) }

    override fun resetToDefaultBlocking(): Unit = setBlocking(defaultValue)

    override fun getValue(thisRef: Any?, property: KProperty<*>): T = getBlocking()

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: T): Unit = setBlocking(value)
}
