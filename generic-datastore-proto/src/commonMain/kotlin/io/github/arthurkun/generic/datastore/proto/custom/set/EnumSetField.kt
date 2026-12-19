package io.github.arthurkun.generic.datastore.proto.custom.set

import androidx.datastore.core.DataStore
import io.github.arthurkun.generic.datastore.proto.custom.ProtoSerialFieldPreference

internal fun <T, F : Enum<F>> enumSetFieldInternal(
    datastore: DataStore<T>,
    key: String,
    defaultValue: Set<F>,
    enumValues: Array<F>,
    getter: (T) -> Set<String>,
    updater: (T, Set<String>) -> T,
): ProtoSerialFieldPreference<T, Set<F>> = ProtoSerialFieldPreference(
    datastore = datastore,
    key = key,
    defaultValue = defaultValue,
    getter = { proto ->
        getter(proto).mapNotNullTo(mutableSetOf()) { raw ->
            enumValues.firstOrNull { it.name == raw }
        }
    },
    updater = { proto, value ->
        updater(proto, value.mapTo(mutableSetOf()) { it.name })
    },
)
