package pl.dziennikpodrozy.mobile.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class UpdateProfileRequestDto(
    val name: String? = null,
    val first_name: JsonPrimitive? = null,
    val last_name: JsonPrimitive? = null,
    val city: JsonPrimitive? = null,
    val birth_date: JsonPrimitive? = null,
    val avatar_path: String? = null,
    val profile_visibility: String? = null,
    val privacy_settings: Map<String, Boolean>? = null
)
