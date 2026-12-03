package pl.dziennikpodrozy.mobile.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class TripDto(
    val id: Int,
    val name: String,
    val start_date: String,
    val end_date: String? = null,
    val description: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
    @SerialName("is_guest") val isGuest: Boolean = false
)

@Serializable
data class CreateTripRequestDto(
    val name: String,
    val start_date: String,
    val end_date: String? = null,
    val description: String? = null
)

@Serializable
data class UpdateTripRequestDto(
    val name: String? = null,
    val start_date: String? = null,
    val end_date: JsonPrimitive? = null,
    val description: JsonPrimitive? = null
)

@Serializable
data class TripResponseDto(
    val data: TripDto
)

@Serializable
data class TripsListResponseDto(
    val data: List<TripDto>,
    val meta: TripsPageMeta
)

@Serializable
data class TripsPageMeta(
    @SerialName("current_page") val currentPage: Int,
    @SerialName("last_page") val lastPage: Int
)
