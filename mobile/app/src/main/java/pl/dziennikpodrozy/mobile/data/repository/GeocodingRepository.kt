package pl.dziennikpodrozy.mobile.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.remote.ApiError
import pl.dziennikpodrozy.mobile.data.remote.ApiExceptionMapper
import pl.dziennikpodrozy.mobile.data.remote.dto.GeocodeResultDto

class GeocodingRepository(
    private val client: HttpClient,
    private val apiConfig: ApiConfig
) {
    suspend fun searchPlaces(query: String): List<GeocodeResultDto> {
        val response = client.get("${apiConfig.baseUrl}/geocode") {
            parameter("q", query)
        }
        return response.requireSuccess().body<GeocodeListResponseDto>().data
    }

    private suspend fun HttpResponse.requireSuccess(): HttpResponse {
        if (status.isSuccess()) return this

        val error = try {
            Json.decodeFromString<ApiError>(bodyAsText())
        } catch (_: SerializationException) {
            null
        }
        throw ApiExceptionMapper.map(status.value, error)
    }
}

@Serializable
private data class GeocodeListResponseDto(val data: List<GeocodeResultDto>)
