package pl.dziennikpodrozy.mobile.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LegDto(
    val id: Int,
    @SerialName("trip_id") val tripId: Int,
    @SerialName("from_place_id") val fromPlaceId: Int,
    @SerialName("to_place_id") val toPlaceId: Int,
    val transport: String,
    val distance: String? = null,
    val geometry: LegGeometryDto? = null,
    val position: Int,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class LegGeometryDto(
    val type: String,
    val coordinates: List<List<Double>>
)

@Serializable
enum class LegTransport {
    @SerialName("walking") Walking,
    @SerialName("car") Car,
    @SerialName("plane") Plane,
    @SerialName("train") Train,
    @SerialName("other") Other
}

@Serializable
data class CreateLegRequestDto(
    @SerialName("from_place_id") val fromPlaceId: Int,
    @SerialName("to_place_id") val toPlaceId: Int,
    val transport: LegTransport
)

@Serializable
data class UpdateLegRequestDto(
    @SerialName("from_place_id") val fromPlaceId: Int? = null,
    @SerialName("to_place_id") val toPlaceId: Int? = null,
    val transport: LegTransport? = null
)

@Serializable
internal data class LegResponseDto(val data: LegDto)

@Serializable
internal data class LegsListResponseDto(val data: List<LegDto>)
