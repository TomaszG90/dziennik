package pl.dziennikpodrozy.mobile.data.remote.dto

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

// Kotlin null omits an unchanged field. JsonNull clears a field on the server.
internal fun nullableTextPatch(value: String, original: String?): JsonPrimitive? {
    val edited = value.trim().ifEmpty { null }
    val previous = original?.trim()?.ifEmpty { null }
    if (edited == previous) return null
    return edited?.let { JsonPrimitive(it) } ?: JsonNull
}
