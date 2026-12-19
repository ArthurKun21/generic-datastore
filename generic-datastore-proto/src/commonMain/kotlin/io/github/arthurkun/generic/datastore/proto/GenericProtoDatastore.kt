@file:Suppress("unused")

package io.github.arthurkun.generic.datastore.proto

import androidx.datastore.core.DataStore
import androidx.datastore.core.okio.OkioSerializer
import io.github.arthurkun.generic.datastore.core.InternalGenericDatastoreApi
import io.github.arthurkun.generic.datastore.core.PreferenceDefaults
import io.github.arthurkun.generic.datastore.proto.backup.ProtoBackupCreator
import io.github.arthurkun.generic.datastore.proto.backup.ProtoBackupRestorer
import io.github.arthurkun.generic.datastore.proto.custom.ProtoSerialFieldPreference
import io.github.arthurkun.generic.datastore.proto.custom.core.decodeSerializedList
import io.github.arthurkun.generic.datastore.proto.custom.core.enumFieldInternal
import io.github.arthurkun.generic.datastore.proto.custom.core.kserializedFieldInternal
import io.github.arthurkun.generic.datastore.proto.custom.core.serializedFieldInternal
import io.github.arthurkun.generic.datastore.proto.custom.optional.nullableEnumFieldInternal
import io.github.arthurkun.generic.datastore.proto.custom.optional.nullableKserializedFieldInternal
import io.github.arthurkun.generic.datastore.proto.custom.optional.nullableSerializedFieldInternal
import io.github.arthurkun.generic.datastore.proto.custom.set.enumSetFieldInternal
import io.github.arthurkun.generic.datastore.proto.custom.set.serializedSetFieldInternal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okio.Path

/**
 * A DataStore implementation for Proto DataStore.
 *
 * This class wraps a [DataStore<T>] instance for typed proto messages.
 *
 * Direct construction is a low-level wiring API. Prefer [createProtoDatastore] unless you already
 * own the underlying [DataStore<T>].
 *
 * @param T The proto message type.
 * @param datastore The underlying [DataStore<T>] instance.
 * @param defaultValue The default value for the proto message.
 * @param ownedScope The scope owned by this wrapper when it creates the underlying [DataStore].
 * @param serializer The serializer used by byte-array restore for factory-created datastores.
 * @param path The resolved datastore file path used by byte-array backup for factory-created datastores.
 */
public class GenericProtoDatastore<T> @InternalGenericDatastoreApi constructor(
    internal val datastore: DataStore<T>,
    private val defaultValue: T,
    private val key: String = "proto_datastore",
    private val defaultJson: Json = PreferenceDefaults.defaultJson,
    private val ownedScope: CoroutineScope? = null,
    private val serializer: OkioSerializer<T>? = null,
    private val path: Path? = null,
) : ProtoDatastore<T> {

    private val cachedData: ProtoPreference<T> by lazy {
        field(
            defaultValue = defaultValue,
            getter = { it },
            updater = { _, value -> value },
        )
    }

    override fun data(): ProtoPreference<T> = cachedData

    override fun close() {
        runBlocking {
            ownedScope?.coroutineContext?.get(Job)?.cancelAndJoin()
        }
    }

    override suspend fun exportAsByteArray(): ByteArray {
        val resolvedPath = path
            ?: throw UnsupportedOperationException("Byte-array backup requires a resolved datastore path.")
        datastore.data.first()
        return ProtoBackupCreator(resolvedPath).exportAsByteArray()
    }

    override suspend fun importFromByteArray(data: ByteArray) {
        val resolvedSerializer = serializer
            ?: throw UnsupportedOperationException("Byte-array restore requires an OkioSerializer.")
        ProtoBackupRestorer(
            datastore = datastore,
            serializer = resolvedSerializer,
        ).importFromByteArray(data)
    }

    override fun <F> field(
        defaultValue: F,
        getter: (T) -> F,
        updater: (T, F) -> T,
    ): ProtoPreference<F> = ProtoSerialFieldPreference(
        datastore = datastore,
        key = key,
        defaultValue = defaultValue,
        getter = getter,
        updater = updater,
    )

    // --- Enum fields ---

    override fun <F : Enum<F>> enumField(
        defaultValue: F,
        enumValues: Array<F>,
        getter: (T) -> String,
        updater: (T, String) -> T,
    ): ProtoPreference<F> = enumFieldInternal(
        datastore = datastore,
        key = key,
        defaultValue = defaultValue,
        enumValues = enumValues,
        getter = getter,
        updater = updater,
    )

    override fun <F : Enum<F>> nullableEnumField(
        enumValues: Array<F>,
        getter: (T) -> String?,
        updater: (T, String?) -> T,
    ): ProtoPreference<F?> = nullableEnumFieldInternal(
        datastore = datastore,
        key = key,
        enumValues = enumValues,
        getter = getter,
        updater = updater,
    )

    override fun <F : Enum<F>> enumSetField(
        defaultValue: Set<F>,
        enumValues: Array<F>,
        getter: (T) -> Set<String>,
        updater: (T, Set<String>) -> T,
    ): ProtoPreference<Set<F>> = enumSetFieldInternal(
        datastore = datastore,
        key = key,
        defaultValue = defaultValue,
        enumValues = enumValues,
        getter = getter,
        updater = updater,
    )

    // --- KSerialized fields ---

    override fun <F> kserializedField(
        defaultValue: F,
        serializer: KSerializer<F>,
        json: Json?,
        getter: (T) -> String,
        updater: (T, String) -> T,
    ): ProtoPreference<F> = kserializedFieldInternal(
        datastore = datastore,
        key = key,
        defaultValue = defaultValue,
        serializer = serializer,
        json = json ?: defaultJson,
        getter = getter,
        updater = updater,
    )

    override fun <F : Any> nullableKserializedField(
        serializer: KSerializer<F>,
        json: Json?,
        getter: (T) -> String?,
        updater: (T, String?) -> T,
    ): ProtoPreference<F?> = nullableKserializedFieldInternal(
        datastore = datastore,
        key = key,
        serializer = serializer,
        json = json ?: defaultJson,
        getter = getter,
        updater = updater,
    )

    override fun <F> kserializedListField(
        defaultValue: List<F>,
        serializer: KSerializer<F>,
        json: Json?,
        getter: (T) -> String,
        updater: (T, String) -> T,
    ): ProtoPreference<List<F>> = kserializedField(
        defaultValue = defaultValue,
        serializer = ListSerializer(serializer),
        json = json,
        getter = getter,
        updater = updater,
    )

    override fun <F> nullableKserializedListField(
        serializer: KSerializer<F>,
        json: Json?,
        getter: (T) -> String?,
        updater: (T, String?) -> T,
    ): ProtoPreference<List<F>?> = nullableKserializedField(
        serializer = ListSerializer(serializer),
        json = json,
        getter = getter,
        updater = updater,
    )

    override fun <F> kserializedSetField(
        defaultValue: Set<F>,
        serializer: KSerializer<F>,
        json: Json?,
        getter: (T) -> Set<String>,
        updater: (T, Set<String>) -> T,
    ): ProtoPreference<Set<F>> {
        val format = json ?: defaultJson
        return serializedSetField(
            defaultValue = defaultValue,
            serializer = { format.encodeToString(serializer, it) },
            deserializer = { format.decodeFromString(serializer, it) },
            getter = getter,
            updater = updater,
        )
    }

    // --- Serialized fields (caller-provided functions) ---

    override fun <F> serializedField(
        defaultValue: F,
        serializer: (F) -> String,
        deserializer: (String) -> F,
        getter: (T) -> String,
        updater: (T, String) -> T,
    ): ProtoPreference<F> = serializedFieldInternal(
        datastore = datastore,
        key = key,
        defaultValue = defaultValue,
        serializer = serializer,
        deserializer = deserializer,
        getter = getter,
        updater = updater,
    )

    override fun <F : Any> nullableSerializedField(
        serializer: (F) -> String,
        deserializer: (String) -> F,
        getter: (T) -> String?,
        updater: (T, String?) -> T,
    ): ProtoPreference<F?> = nullableSerializedFieldInternal(
        datastore = datastore,
        key = key,
        serializer = serializer,
        deserializer = deserializer,
        getter = getter,
        updater = updater,
    )

    override fun <F> serializedListField(
        defaultValue: List<F>,
        elementSerializer: (F) -> String,
        elementDeserializer: (String) -> F,
        getter: (T) -> String,
        updater: (T, String) -> T,
    ): ProtoPreference<List<F>> = serializedField(
        defaultValue = defaultValue,
        serializer = { defaultJson.encodeToString(it.map(elementSerializer)) },
        deserializer = { decodeSerializedList(defaultJson, it, elementDeserializer) },
        getter = getter,
        updater = updater,
    )

    override fun <F> nullableSerializedListField(
        elementSerializer: (F) -> String,
        elementDeserializer: (String) -> F,
        getter: (T) -> String?,
        updater: (T, String?) -> T,
    ): ProtoPreference<List<F>?> = nullableSerializedField(
        serializer = { defaultJson.encodeToString(it.map(elementSerializer)) },
        deserializer = { decodeSerializedList(defaultJson, it, elementDeserializer) },
        getter = getter,
        updater = updater,
    )

    override fun <F> serializedSetField(
        defaultValue: Set<F>,
        serializer: (F) -> String,
        deserializer: (String) -> F,
        getter: (T) -> Set<String>,
        updater: (T, Set<String>) -> T,
    ): ProtoPreference<Set<F>> = serializedSetFieldInternal(
        datastore = datastore,
        key = key,
        defaultValue = defaultValue,
        serializer = serializer,
        deserializer = deserializer,
        getter = getter,
        updater = updater,
    )
}
