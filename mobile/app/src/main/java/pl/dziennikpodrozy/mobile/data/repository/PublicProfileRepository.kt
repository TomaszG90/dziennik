package pl.dziennikpodrozy.mobile.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.remote.ApiError
import pl.dziennikpodrozy.mobile.data.remote.ApiExceptionMapper
import pl.dziennikpodrozy.mobile.data.remote.dto.PublicProfileDto
import kotlinx.serialization.Serializable
import io.ktor.client.request.parameter
import pl.dziennikpodrozy.mobile.data.remote.dto.StatsDto
import pl.dziennikpodrozy.mobile.data.remote.dto.StatsResponseDto
import pl.dziennikpodrozy.mobile.data.remote.dto.TripsListResponseDto

@Serializable
private data class PublicProfileResponseDto(
    val data: PublicProfileDto
)

class PublicProfileRepository(
    private val client: HttpClient,
    private val apiConfig: ApiConfig
) {

    suspend fun getPublicProfile(userId: Int): PublicProfileDto {
        val response = client.get("${apiConfig.baseUrl}/public/users/$userId")

        if (response.status.isSuccess()) {
            return response.body<PublicProfileResponseDto>().data
        }

        handleErrorResponse(response)
    }
    suspend fun getPublicTrips(
        userId: Int,
        page: Int = 1,
        year: Int? = null
    ): TripsListResponseDto {
        val response = client.get("${apiConfig.baseUrl}/public/users/$userId/trips") {
            parameter("page", page)
            year?.let { parameter("year", it) }
        }

        if (response.status.isSuccess()) {
            return response.body<TripsListResponseDto>()
        }

        handleErrorResponse(response)
    }

    suspend fun getPublicStats(
        userId: Int,
        year: Int? = null
    ): StatsDto {
        val response = client.get("${apiConfig.baseUrl}/public/users/$userId/stats") {
            year?.let { parameter("year", it) }
        }

        if (response.status.isSuccess()) {
            return response.body<StatsResponseDto>().data
        }

        handleErrorResponse(response)
    }

    private suspend fun handleErrorResponse(response: HttpResponse): Nothing {
        val error = try {
            Json.decodeFromString<ApiError>(response.bodyAsText())
        } catch (_: SerializationException) {
            null
        }

        throw ApiExceptionMapper.map(
            statusCode = response.status.value,
            error = error
        )
    }
}