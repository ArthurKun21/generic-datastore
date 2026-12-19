package io.github.arthurkun.generic.datastore.batch

import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.structuralEqualityPolicy
import io.github.arthurkun.generic.datastore.PrefsComposeState
import io.github.arthurkun.generic.datastore.preferences.PreferencesDatastore
import io.github.arthurkun.generic.datastore.preferences.batch.BatchPref
import io.github.arthurkun.generic.datastore.preferences.batch.BatchValues
import kotlinx.coroutines.CoroutineScope

/** Reads one handle from the shared batch observation and writes it in a single transaction. */
internal class BatchPrefsComposeState<T>(
    handle: BatchPref<T>,
    batchState: State<BatchValues?>,
    datastore: PreferencesDatastore,
    scope: CoroutineScope,
    policy: SnapshotMutationPolicy<Any?> = structuralEqualityPolicy(),
) : PrefsComposeState<T>(
    state = derivedStateOf {
        val snapshot = batchState.value
        if (snapshot == null) handle.defaultValue else snapshot[handle]
    },
    scope = scope,
    policy = policy,
    write = { value -> datastore.batchWrite { this[handle] = value } },
)
