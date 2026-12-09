package pl.dziennikpodrozy.mobile.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserMapTripDto(
    val id: Int,
    val name: String,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("end_date") val endDate: String? = null
)

@Serializable
data class UserMapPlaceDto(
    val id: Int,
    @SerialName("trip_id") val tripId: Int,
    val name: String,
    val latitude: String? = null,
    val longitude: String? = null,
    val position: Int,
    @SerialName("country_code") val countryCode: String? = null,
    @SerialName("trip_name") val tripName: String
)

@Serializable
data class UserMapLegDto(
    val id: Int,
    @SerialName("trip_id") val tripId: Int,
    @SerialName("from_place_id") val fromPlaceId: Int,
    @SerialName("to_place_id") val toPlaceId: Int,
    val transport: String,
    val distance: String? = null,
    val geometry: LegGeometryDto? = null,
    val position: Int,
    @SerialName("trip_name") val tripName: String
)

@Serializable
data class UserMapDataDto(
    val trips: List<UserMapTripDto>,
    val places: List<UserMapPlaceDto>,
    val legs: List<UserMapLegDto>
)

@Serializable
internal data class UserMapResponseDto(
    val data: UserMapDataDto
)
