package io.github.arthurkun.generic.datastore.batch

import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.mutableStateOf
import androidx.datastore.core.CorruptionException
import io.github.arthurkun.generic.datastore.preferences.GenericPreferencesDatastore
import io.github.arthurkun.generic.datastore.preferences.Preference
import io.github.arthurkun.generic.datastore.preferences.PreferencesDatastore
import io.github.arthurkun.generic.datastore.preferences.batch.BatchPref
import io.github.arthurkun.generic.datastore.preferences.batch.BatchValues
import io.github.arthurkun.generic.datastore.preferences.batch.BatchWriteScope
import io.github.arthurkun.generic.datastore.preferences.batch.prefBatch
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

abstract class AbstractBatchPrefsComposeStateTest {

    abstract val preferenceDatastore: GenericPreferencesDatastore
    abstract val testDispatcher: TestDispatcher

    private fun <T> handleFor(preference: Preference<T>): BatchPref<T> {
        var handle: BatchPref<T>? = null
        prefBatch { handle = add(preference) }
        return requireNotNull(handle)
    }

    private suspend fun <T> currentSnapshot(preference: Preference<T>): BatchValues =
        preferenceDatastore.batchReadValues { add(preference) }

    @Test
    fun value_returnsDefaultWhenBatchSnapshotIsUnavailable() = runTest(testDispatcher) {
        val preference = preferenceDatastore.string("compose_batch_state_default", "fallback")
        val batchState = mutableStateOf<BatchValues?>(null)

        val state = BatchPrefsComposeState(
            handle = handleFor(preference),
            batchState = batchState,
            datastore = preferenceDatastore,
            scope = this,
        )

        assertEquals("fallback", state.value)
    }

    @Test
    fun value_readsLatestSnapshotWhenBatchSnapshotIsAvailable() = runTest(testDispatcher) {
        val preference = preferenceDatastore.string("compose_batch_state_snapshot", "fallback")
        preference.set("stored")

        val batchState = mutableStateOf<BatchValues?>(currentSnapshot(preference))
        val state = BatchPrefsComposeState(
            handle = handleFor(preference),
            batchState = batchState,
            datastore = preferenceDatastore,
            scope = this,
        )

        assertEquals("stored", state.value)
    }

    @Test
    fun laterSnapshotSupersedesLocalWriteEvenWhenNoReadObservedTheMatch() = runTest(testDispatcher) {
        val pref = preferenceDatastore.string("unobserved_write", "start")
        val batchState = mutableStateOf<BatchValues?>(currentSnapshot(pref))
        val state = BatchPrefsComposeState(handleFor(pref), batchState, preferenceDatastore, this)
        state.value = "local"
        runCurrent()
        batchState.value = currentSnapshot(pref)
        pref.set("remote")
        batchState.value = currentSnapshot(pref)
        assertEquals("remote", state.value)
    }

    @Test
    fun set_appliesOptimisticOverrideUntilUpstreamMatches() = runTest(testDispatcher) {
        val preference = preferenceDatastore.string("compose_batch_state_override", "fallback")
        preference.set("upstream")

        val batchState = mutableStateOf<BatchValues?>(currentSnapshot(preference))
        val state = BatchPrefsComposeState(
            handle = handleFor(preference),
            batchState = batchState,
            datastore = preferenceDatastore,
            scope = this,
        )

        assertEquals("upstream", state.value)

        state.value = "local"
        assertEquals("local", state.value)

        runCurrent()
        assertEquals("local", preference.get())
        assertEquals("local", state.value, "The batch collector is still delivering the write")

        batchState.value = currentSnapshot(preference)
        assertEquals("local", state.value)

        preference.set("remote")
        batchState.value = currentSnapshot(preference)
        assertEquals("remote", state.value)
    }

    @Test
    fun set_doesNotWriteWhenValueIsEquivalent() = runTest(testDispatcher) {
        val countingDatastore = CountingPreferencesDatastore(preferenceDatastore)
        val preference = countingDatastore.string("compose_batch_state_equivalent", "same")
        val batchState = mutableStateOf<BatchValues?>(null)
        val state = BatchPrefsComposeState(
            handle = handleFor(preference),
            batchState = batchState,
            datastore = countingDatastore,
            scope = this,
        )

        state.value = "same"
        runCurrent()

        assertEquals(0, countingDatastore.batchWriteCalls)
    }

    @Test
    fun set_respectsCustomMutationPolicy() = runTest(testDispatcher) {
        val countingDatastore = CountingPreferencesDatastore(preferenceDatastore)
        val preference = countingDatastore.string("compose_batch_state_custom_policy", "same")
        val batchState = mutableStateOf<BatchValues?>(null)
        val ignoreCasePolicy = object : SnapshotMutationPolicy<Any?> {
            override fun equivalent(a: Any?, b: Any?): Boolean {
                if (a is String && b is String) {
                    return a.equals(b, ignoreCase = true)
                }
                return a == b
            }
        }
        val state = BatchPrefsComposeState(
            handle = handleFor(preference),
            batchState = batchState,
            datastore = countingDatastore,
            scope = this,
            policy = ignoreCasePolicy,
        )

        state.value = "SAME"
        runCurrent()

        assertEquals(0, countingDatastore.batchWriteCalls)
    }

    @Test
    fun set_clearsOptimisticOverrideWhenBatchWriteFails() = runTest(testDispatcher) {
        val failingDatastore = FailingBatchWritePreferencesDatastore(preferenceDatastore)
        val preference = failingDatastore.string("compose_batch_state_write_failure", "fallback")
        val batchState = mutableStateOf<BatchValues?>(null)
        val state = BatchPrefsComposeState(
            handle = handleFor(preference),
            batchState = batchState,
            datastore = failingDatastore,
            scope = this,
        )

        state.value = "local"
        assertEquals("local", state.value)

        runCurrent()

        assertEquals("fallback", state.value)
        assertEquals("fallback", preference.get())
    }

    @Test
    fun set_rethrowsCorruptionExceptionFromBatchWriteToCallerScope() = runTest(testDispatcher) {
        val corruptingDatastore = CorruptingBatchWritePreferencesDatastore(preferenceDatastore)
        val preference = corruptingDatastore.string("compose_batch_state_corruption", "fallback")
        val batchState = mutableStateOf<BatchValues?>(null)
        val caught = mutableListOf<Throwable>()
        val handler = CoroutineExceptionHandler { _, throwable -> caught.add(throwable) }
        val scope = CoroutineScope(
            SupervisorJob() + StandardTestDispatcher(testDispatcher.scheduler) + handler,
        )

        try {
            val state = BatchPrefsComposeState(
                handle = handleFor(preference),
                batchState = batchState,
                datastore = corruptingDatastore,
                scope = scope,
            )

            state.value = "local"
            assertEquals("local", state.value)

            runCurrent()

            assertEquals(1, caught.size)
            assertIs<CorruptionException>(caught.first())
            assertEquals("fallback", state.value)
            assertEquals("fallback", preference.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun set_olderFailedBatchWriteDoesNotClearNewerOptimisticOverride() = runTest(testDispatcher) {
        val failingDatastore = FailsFirstBatchWritePreferencesDatastore(preferenceDatastore)
        val preference = failingDatastore.string("compose_batch_state_write_race", "fallback")
        val batchState = mutableStateOf<BatchValues?>(null)
        val state = BatchPrefsComposeState(
            handle = handleFor(preference),
            batchState = batchState,
            datastore = failingDatastore,
            scope = this,
        )

        state.value = "first"
        state.value = "second"

        runCurrent()
        batchState.value = currentSnapshot(preference)

        assertEquals("second", state.value)
        assertEquals("second", preference.get())
    }
}

private class CountingPreferencesDatastore(
    private val delegate: PreferencesDatastore,
) : PreferencesDatastore by delegate {
    var batchWriteCalls: Int = 0
        private set

    override suspend fun batchWrite(
        block: BatchWriteScope.() -> Unit,
    ) {
        batchWriteCalls += 1
        delegate.batchWrite(block)
    }
}

private class FailingBatchWritePreferencesDatastore(
    private val delegate: PreferencesDatastore,
) : PreferencesDatastore by delegate {
    override suspend fun batchWrite(
        block: BatchWriteScope.() -> Unit,
    ) {
        throw IllegalStateException("forced batch write failure")
    }
}

private class CorruptingBatchWritePreferencesDatastore(
    private val delegate: PreferencesDatastore,
) : PreferencesDatastore by delegate {
    override suspend fun batchWrite(
        block: BatchWriteScope.() -> Unit,
    ) {
        throw CorruptionException("corrupted datastore file")
    }
}

private class FailsFirstBatchWritePreferencesDatastore(
    private val delegate: PreferencesDatastore,
) : PreferencesDatastore by delegate {
    private var writes = 0

    override suspend fun batchWrite(
        block: BatchWriteScope.() -> Unit,
    ) {
        writes += 1
        if (writes == 1) {
            yield()
            throw IllegalStateException("forced first batch write failure")
        }
        delegate.batchWrite(block)
    }
}
