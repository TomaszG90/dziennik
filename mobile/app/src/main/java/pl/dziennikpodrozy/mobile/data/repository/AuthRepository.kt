package pl.dziennikpodrozy.mobile.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.remote.ApiError
import pl.dziennikpodrozy.mobile.data.remote.ApiExceptionMapper
import pl.dziennikpodrozy.mobile.data.remote.dto.ForgotPasswordRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.LoginRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.LoginResponseDto
import pl.dziennikpodrozy.mobile.data.remote.dto.PasswordResetResponseDto
import pl.dziennikpodrozy.mobile.data.remote.dto.RegisterRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.RegisterResponseDto
import pl.dziennikpodrozy.mobile.data.remote.dto.ResetPasswordRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.UpdateProfileRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.UserDto
import pl.dziennikpodrozy.mobile.data.remote.dto.UserResponseDto
import pl.dziennikpodrozy.mobile.data.session.SessionStore

class AuthRepository(
    private val client: HttpClient,
    private val apiConfig: ApiConfig,
    private val sessionManager: SessionStore
) {

    val isAuthenticated: StateFlow<Boolean> = sessionManager.isAuthenticated

    suspend fun register(
        request: RegisterRequestDto
    ): RegisterResponseDto {
        val response = client.post("${apiConfig.baseUrl}/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }

        if (response.status.isSuccess()) {
            return response.body<RegisterResponseDto>()
        }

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

    suspend fun sendPasswordResetLink(email: String): PasswordResetResponseDto {
        val response = client.post("${apiConfig.baseUrl}/forgot-password") {
            contentType(ContentType.Application.Json)
            setBody(ForgotPasswordRequestDto(email))
        }

        if (response.status.isSuccess()) {
            return response.body<PasswordResetResponseDto>()
        }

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

    suspend fun resetPassword(request: ResetPasswordRequestDto): PasswordResetResponseDto {
        val response = client.post("${apiConfig.baseUrl}/reset-password") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }

        if (response.status.isSuccess()) {
            return response.body<PasswordResetResponseDto>()
        }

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

    suspend fun login(
        email: String,
        password: String
    ): LoginResponseDto {
        val response = client.post("${apiConfig.baseUrl}/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(
                LoginRequestDto(
                    email = email,
                    password = password
                )
            )
        }

        if (response.status.isSuccess()) {
            val loginResponse = response.body<LoginResponseDto>()
            sessionManager.saveSession(loginResponse.data.token)
            return loginResponse
        }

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

    suspend fun getCurrentUser(): UserDto {
        val token = sessionManager.getToken()
        val response = client.get("${apiConfig.baseUrl}/me") {
            header(
                io.ktor.http.HttpHeaders.Authorization,
                if (!token.isNullOrBlank()) "Bearer $token" else ""
            )
        }

        if (response.status.isSuccess()) {
            return try {
                response.body<UserResponseDto>().data
            } catch (_: Exception) {
                response.body<UserDto>()
            }
        }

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

    suspend fun updateProfile(request: UpdateProfileRequestDto): UserDto {
        val token = sessionManager.getToken()
        val response = client.patch("${apiConfig.baseUrl}/me") {
            header(
                io.ktor.http.HttpHeaders.Authorization,
                if (!token.isNullOrBlank()) "Bearer $token" else ""
            )
            contentType(ContentType.Application.Json)
            setBody(request)
        }

        if (response.status.isSuccess()) {
            return try {
                response.body<UserResponseDto>().data
            } catch (_: Exception) {
                response.body<UserDto>()
            }
        }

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

    fun getSavedToken(): String? {
        return sessionManager.getToken()
    }

    fun hasActiveSession(): Boolean {
        return sessionManager.hasActiveSession()
    }

    suspend fun logout() {
        val token = sessionManager.getToken() ?: return

        val response = try {
            client.post("${apiConfig.baseUrl}/auth/logout") {
                header(
                    io.ktor.http.HttpHeaders.Authorization,
                    "Bearer $token"
                )
            }
        } finally {
            sessionManager.clearSession()
        }

        if (!response.status.isSuccess() && response.status.value != 401) {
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
}
