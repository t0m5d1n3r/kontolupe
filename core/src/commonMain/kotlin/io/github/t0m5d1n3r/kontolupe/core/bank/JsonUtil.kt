package io.github.t0m5d1n3r.kontolupe.core.bank

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }

internal fun parseJsonOrNull(text: String): JsonElement? =
    if (text.isBlank()) null else try { lenientJson.parseToJsonElement(text) } catch (_: Exception) { null }

internal operator fun JsonElement?.get(key: String): JsonElement? = (this as? JsonObject)?.get(key)

internal val JsonElement?.string: String?
    get() = (this as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content

internal val JsonElement?.array: List<JsonElement>
    get() = (this as? JsonArray)?.toList() ?: emptyList()

/** Liste aus `{ "values": [...] }` oder direkt aus einem Array. */
internal val JsonElement?.values: List<JsonElement>
    get() = (this as? JsonArray)?.toList() ?: this["values"].array
