package io.github.arthurkun.generic.datastore.preferences.utils

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlin.coroutines.cancellation.CancellationException

/**
 * Returns [fallback] for a missing stored value or decode failure. A successful decode may
 * itself return null. Cancellation always propagates.
 *
 * [value] and [deserializer] are generic over the stored type [S] (`String`, `Int`, `Long`, …),
 * so the same policy applies to every custom-serialization storage strategy.
 */
internal fun <S, T> deserializeOrDefault(
    value: S?,
    fallback: T,
    deserializer: (S) -> T,
): T {
    if (value == null) return fallback
    return try {
        deserializer(value)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        fallback
    }
}

/**
 * Deserializes [value] with [deserializer], rethrowing [CancellationException] and mapping every
 * other failure to `null`.
 *
 * [value] and [deserializer] are generic over the stored type [S] (`String`, `Int`, `Long`, …),
 * so the same policy applies to every custom-serialization storage strategy.
 */
internal fun <S, T> deserializeOrNull(value: S, deserializer: (S) -> T): T? =
    deserializeOrDefault(value, null, deserializer)

/**
 * Deserializes each element of a stored string set with [deserializer], rethrowing
 * [CancellationException] and skipping only elements that fail to deserialize.
 */
internal fun <T> deserializeSet(values: Set<String>, deserializer: (String) -> T): Set<T> {
    val elements = mutableSetOf<T>()
    values.forEach { value ->
        try {
            elements.add(deserializer(value))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Skip only elements that failed to deserialize.
        }
    }
    return elements
}

/**
 * Encodes [list] as a JSON array string where every element is individually converted to a
 * [String] with [elementSerializer] and wrapped as a JSON string literal.
 */
internal fun <T> serializeList(list: List<T>, elementSerializer: (T) -> String): String =
    JsonArray(list.map { JsonPrimitive(elementSerializer(it)) }).toString()

/**
 * Decodes a JSON array string produced by [serializeList], rethrowing [CancellationException].
 *
 * The outer value must be a valid JSON array of JSON strings; a malformed outer payload throws
 * (callers apply their own fallback — [deserializeOrDefault] maps it to the default value,
 * [deserializeOrNull] maps it to `null`). Elements that are not JSON strings or that fail to
 * deserialize with [elementDeserializer] are skipped. [CancellationException] from either the
 * outer parse or an element is always rethrown.
 */
internal fun <T> deserializeList(value: String, elementDeserializer: (String) -> T): List<T> {
    val array = Json.parseToJsonElement(value).jsonArray
    val elements = mutableListOf<T>()
    for (element in array) {
        if (element !is JsonPrimitive || !element.isString) continue
        try {
            elements.add(elementDeserializer(element.content))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Skip only elements that failed to deserialize.
        }
    }
    return elements
}
