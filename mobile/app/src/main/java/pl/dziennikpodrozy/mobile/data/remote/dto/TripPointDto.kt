package pl.dziennikpodrozy.mobile.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class TripPointDto(
    val id: Int,
    val trip_id: Int,
    val name: String,
    val description: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val visited_at: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null
)

@Serializable
data class TripPointsListResponseDto(
    val data: List<TripPointDto>
)

@Serializable
data class TripPointResponseDto(
    val data: TripPointDto
)
