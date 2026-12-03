package pl.dziennikpodrozy.mobile.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.remote.ApiError
import pl.dziennikpodrozy.mobile.data.remote.ApiExceptionMapper
import pl.dziennikpodrozy.mobile.data.remote.dto.StatsDto
import pl.dziennikpodrozy.mobile.data.remote.dto.StatsResponseDto
import pl.dziennikpodrozy.mobile.data.session.SessionStore

class StatsRepository(
    private val client: HttpClient,
    private val apiConfig: ApiConfig,
    private val sessionStore: SessionStore
) {
    suspend fun getStats(year: Int? = null): StatsDto {
        val response = client.get("${apiConfig.baseUrl}/stats") {
            sessionStore.getToken()?.takeIf { it.isNotBlank() }?.let { bearerAuth(it) }
            parameter("year", year)
        }

        if (response.status.isSuccess()) {
            return response.body<StatsResponseDto>().data
        }

        val error = try {
            Json.decodeFromString<ApiError>(response.bodyAsText())
        } catch (_: SerializationException) {
            null
        }
        throw ApiExceptionMapper.map(response.status.value, error)
    }
}
