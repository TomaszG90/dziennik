package pl.dziennikpodrozy.mobile.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class UpdateProfileRequestDto(
    val name: String? = null,
    val first_name: String? = null,
    val last_name: String? = null,
    val city: String? = null,
    val birth_date: String? = null,
    val avatar_path: String? = null,
    val profile_visibility: String? = null,
    val privacy_settings: Map<String, Boolean>? = null
)
