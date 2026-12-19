package io.github.arthurkun.generic.datastore.batch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import io.github.arthurkun.generic.datastore.preferences.PreferencesDatastore
import io.github.arthurkun.generic.datastore.preferences.batch.BatchValues
import io.github.arthurkun.generic.datastore.preferences.batch.PrefBuilder
import kotlin.coroutines.CoroutineContext

@Composable
public actual fun PreferencesDatastore.rememberBatchRead(
    context: CoroutineContext,
    declare: PrefBuilder.() -> Unit,
): State<BatchValues?> = collectBatchValues(context, declare)

@Composable
public actual fun <R> PreferencesDatastore.rememberBatchRead(
    context: CoroutineContext,
    declare: PrefBuilder.() -> Unit,
    block: BatchValues.() -> R,
): State<R?> = collectBatchProjection(context, declare, block)
