package io.github.arthurkun.generic.datastore

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.datastore.core.CorruptionException
import io.github.arthurkun.generic.datastore.core.DelegatedPreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException

/** Shows the latest input while writes are pending, then follows the collected state. */
internal open class PrefsComposeState<T>(
    private val state: State<T>,
    private val scope: CoroutineScope,
    private val policy: SnapshotMutationPolicy<in T>,
    private val write: suspend (T) -> Unit,
) : MutableState<T> {

    constructor(
        prefs: DelegatedPreference<T>,
        state: State<T>,
        scope: CoroutineScope,
        policy: SnapshotMutationPolicy<T> = structuralEqualityPolicy(),
    ) : this(state, scope, policy, prefs::set)

    // Compare observations by identity: a later emission can have the same value as an earlier one.
    private class Observation<T>(val value: T)

    private class Pending<T>(val value: T, val waitingOn: Observation<T>? = null)

    private val observed = derivedStateOf { Observation(state.value) }
    private var pending by mutableStateOf<Pending<T>?>(null)
    private val writes = Mutex()

    override var value: T
        get() {
            val current = pending ?: return state.value
            val stale = current.waitingOn ?: return current.value
            val latest = observed.value
            return if (latest === stale) current.value else latest.value
        }
        set(value) {
            if (policy.equivalent(Snapshot.withoutReadObservation { this.value }, value)) return
            val input = Pending(value)
            pending = input
            scope.launch {
                try {
                    writes.withLock {
                        val before = observed.value
                        write(value)
                        // Persistence may finish before collection. Bridge only that old snapshot;
                        // subsequent changes must win even when nobody reads the matching emission.
                        if (pending === input && observed.value === before && !policy.equivalent(before.value, value)) {
                            pending = Pending(value, waitingOn = before)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: CorruptionException) {
                    throw e
                } catch (_: Exception) {
                    // Ordinary write failures roll back to the collected value.
                }
            }.invokeOnCompletion {
                if (pending === input) pending = null
            }
        }

    override fun component1(): T = value

    override fun component2(): (T) -> Unit = { value = it }
}
