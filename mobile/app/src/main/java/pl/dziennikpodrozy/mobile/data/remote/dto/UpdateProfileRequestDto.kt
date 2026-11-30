package pl.dziennikpodrozy.mobile.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class UpdateProfileRequestDto(
    val name: String? = null,
    val email: String? = null,
    val first_name: JsonElement? = null,
    val last_name: JsonElement? = null,
    val city: JsonElement? = null,
    val birth_date: JsonElement? = null,
    val profile_visibility: String? = null,
    val avatar_path: String? = null,
    val privacy_settings: Map<String, Boolean>? = null
)
