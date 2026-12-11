package com.moneole.hub.utils

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Instance JSON tolérante : les réponses EcoleDirecte / Pronote ne sont pas toujours homogènes. */
val AppJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
}

fun JsonElement?.asObj(): JsonObject? = this as? JsonObject
fun JsonElement?.asArr(): JsonArray? = this as? JsonArray

fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
fun JsonObject.arr(key: String): JsonArray = (this[key] as? JsonArray) ?: JsonArray(emptyList())

fun JsonObject.str(key: String): String? {
    val p = this[key] as? JsonPrimitive ?: return null
    if (p is JsonNull) return null
    return p.content
}

fun JsonObject.text(key: String): String = str(key)?.trim().orEmpty()

fun JsonObject.bool(key: String): Boolean = when (str(key)?.trim()?.lowercase()) {
    "true", "1", "oui" -> true
    else -> false
}

fun JsonObject.int(key: String): Int? = str(key)?.trim()?.toIntOrNull()
fun JsonObject.long(key: String): Long? = str(key)?.trim()?.toLongOrNull()
fun JsonObject.num(key: String): Double? = parseFrenchNumber(str(key))

/** "15,5" -> 15.5 ; "Abs", "Disp", "" -> null */
fun parseFrenchNumber(s: String?): Double? =
    s?.trim()?.replace(',', '.')?.replace(" ", "")?.toDoubleOrNull()

fun formatNumber(d: Double?, decimals: Int = 2): String {
    if (d == null) return "–"
    val rounded = String.format(java.util.Locale.FRENCH, "%.${decimals}f", d)
    return rounded.trimEnd('0').trimEnd(',')
}
