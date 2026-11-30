package pl.dziennikpodrozy.mobile.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.remote.ApiError
import pl.dziennikpodrozy.mobile.data.remote.ApiExceptionMapper
import pl.dziennikpodrozy.mobile.data.remote.dto.UpdateProfileRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.UserDto
import pl.dziennikpodrozy.mobile.data.session.SessionStore

@Serializable
data class ProfileResponseDto(
    val data: UserDto
)

class ProfileRepository(
    private val client: HttpClient,
    private val apiConfig: ApiConfig,
    private val sessionStore: SessionStore
) {
    private fun getAuthTokenHeader(): String {
        val token = sessionStore.getToken()
        return if (!token.isNullOrBlank()) "Bearer $token" else ""
    }

    suspend fun getProfile(): UserDto {
        val response = client.get("${apiConfig.baseUrl}/me") {
            header(HttpHeaders.Authorization, getAuthTokenHeader())
        }

        if (response.status.isSuccess()) {
            return response.body<ProfileResponseDto>().data
        }

        handleErrorResponse(response)
    }

    suspend fun updateProfile(request: UpdateProfileRequestDto): UserDto {
        val response = client.patch("${apiConfig.baseUrl}/me") {
            header(HttpHeaders.Authorization, getAuthTokenHeader())
            contentType(ContentType.Application.Json)
            setBody(request)
        }

        if (response.status.isSuccess()) {
            return response.body<ProfileResponseDto>().data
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
