package pl.dziennikpodrozy.mobile.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class StatsDto(
    @SerialName("trips_count") val tripsCount: Int,
    val countries: List<String>,
    @SerialName("total_distance") val totalDistance: Double,
    @SerialName("distance_by_transport") val distanceByTransport: Map<String, Double>,
    @SerialName("places_count") val placesCount: Int
)

@Serializable
internal data class StatsResponseDto(val data: StatsDto)
