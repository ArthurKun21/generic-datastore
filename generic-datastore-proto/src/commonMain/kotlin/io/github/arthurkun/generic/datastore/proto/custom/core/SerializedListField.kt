package io.github.arthurkun.generic.datastore.proto.custom.core

import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException

/** A malformed outer list triggers the field fallback. Only element failures are skipped. */
internal fun <F> decodeSerializedList(
    json: Json,
    raw: String,
    elementDeserializer: (String) -> F,
): List<F> {
    val elements = mutableListOf<F>()
    for (element in json.decodeFromString<List<String>>(raw)) {
        try {
            elements.add(elementDeserializer(element))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep the other elements, including successfully decoded nulls.
        }
    }
    return elements
}
